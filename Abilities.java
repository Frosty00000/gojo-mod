package dev.gptmobile.gojospatial;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

public final class Abilities {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final int[] COST={18,22,55,0,65,25,12,18};
    private static final int[] CD={100,120,360,10,600,200,40,80};
    private static final String[] NAMES={"Синий","Красный","Фиолетовый","Бесконечность","Безграничная пустота","Регенерация","Телепортация","Чёрная вспышка"};
    private static final DustParticleOptions BLUE=dust(.12f,.4f,1), RED=dust(1,.1f,.1f), PURPLE=dust(.65f,.1f,1);
    private static DustParticleOptions dust(float r,float g,float b) { return new DustParticleOptions(new Vector3f(r,g,b),1.3f); }
    private static final class State {
        double energy=100;
        final long[] ready=new long[8];
        long nextPacket=0;
        boolean infinity=false;
        int blue=0, domain=0, purple=0;
        Vec3 bluePoint=Vec3.ZERO, domainPoint=Vec3.ZERO, purplePoint=Vec3.ZERO, direction=Vec3.ZERO;
        ServerLevel dimension;
    }
    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(),id->new State()); }
    private static boolean eligible(ServerPlayer owner, LivingEntity e) {
        return e != owner && e.isAlive() && !(e instanceof ArmorStand) && !owner.isAlliedTo(e)
            && (!(e instanceof Player) || (Settings.PVP.get() && owner.canHarmPlayer((Player)e)));
    }
    private static double radius(double base) { return base*Settings.RADIUS.get(); }
    private static List<LivingEntity> targets(ServerPlayer p, Vec3 pos, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(r),
            e -> eligible(p,e) && e.distanceToSqr(pos) <= r*r).stream().limit(64).toList();
    }
    private static void damage(ServerPlayer p, LivingEntity e, float amount) {
        e.hurt(p.damageSources().playerAttack(p),(float)(amount*Settings.DAMAGE.get()));
    }
    private static void say(ServerPlayer p,String text) { p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.AQUA),true); }
    private static Vec3 aim(ServerPlayer p,double distance) {
        Vec3 start=p.getEyePosition();
        return p.serverLevel().clip(new ClipContext(start,start.add(p.getLookAngle().scale(distance)),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
    }
    private static void ring(ServerLevel level,Vec3 c,double r,DustParticleOptions color) {
        for(int i=0;i<24;i++) {
            double angle=i*Math.PI/12;
            level.sendParticles(color,c.x+Math.cos(angle)*r,c.y,c.z+Math.sin(angle)*r,1,0,0,0,0);
        }
    }
    private static void sound(ServerPlayer p) {
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.8f,1f);
    }
    public static void cast(ServerPlayer p,int id) {
        if(id<0 || id>=8 || !p.isAlive() || p.isSpectator()) return;
        State s=state(p);
        long now=p.serverLevel().getGameTime();
        if(now<s.nextPacket) return;
        s.nextPacket=now+3;
        if(now<s.ready[id]) { say(p,NAMES[id]+": перезарядка "+((s.ready[id]-now+19)/20)+" с"); return; }
        if(s.energy<COST[id]) { say(p,"Недостаточно энергии"); return; }
        // Teleport validation must happen before charging energy/cooldown.
        if(id==6 && !teleport(p)) { say(p,"Нет безопасной точки для телепортации"); return; }
        s.energy-=COST[id]; s.ready[id]=now+CD[id]; s.dimension=p.serverLevel();
        switch(id) {
            case 0 -> { s.blue=60; s.bluePoint=aim(p,12); }
            case 1 -> {
                Vec3 center=p.getEyePosition().add(p.getLookAngle().scale(2));
                for(LivingEntity e:targets(p,center,radius(7))) {
                    Vec3 d=e.position().subtract(p.position()).normalize();
                    e.setDeltaMovement(d.scale(2.2).add(0,.5,0)); e.hurtMarked=true; damage(p,e,12);
                }
                ring(p.serverLevel(),center,3,RED);
            }
            case 2 -> {
                s.purple=24;s.direction=p.getLookAngle();s.purplePoint=p.getEyePosition().add(s.direction.scale(2));
            }
            case 3 -> { s.infinity=!s.infinity; say(p,"Бесконечность: "+(s.infinity?"включена":"выключена")); }
            case 4 -> { s.domain=120;s.domainPoint=p.position(); }
            case 5 -> { p.heal(10); p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,100,1)); }
            case 6 -> p.fallDistance=0;
            case 7 -> {
                LivingEntity best=null; double nearest=6;
                for(LivingEntity e:targets(p,p.position(),6)) {
                    Vec3 d=e.getBoundingBox().getCenter().subtract(p.getEyePosition());
                    if(d.normalize().dot(p.getLookAngle())>.85 && d.length()<nearest && p.hasLineOfSight(e)) {
                        best=e; nearest=d.length();
                    }
                }
                if(best!=null) {
                    damage(p,best,24);
                    p.serverLevel().sendParticles(ParticleTypes.CRIT,best.getX(),best.getY()+1,best.getZ(),35,.4,.5,.4,.2);
                    ring(p.serverLevel(),best.position().add(0,1,0),1.2,RED);
                }
            }
            default -> {}
        }
        sound(p);
    }
    private static boolean teleport(ServerPlayer p) {
        Vec3 end=aim(p,16);
        Vec3 start=p.getEyePosition();
        Vec3 dir=end.subtract(start).normalize();
        double distance=end.distanceTo(start);
        for(double d=Math.max(0,distance-.8); d>=2; d-=.5) {
            Vec3 feet=start.add(dir.scale(d)).add(0,-p.getEyeHeight(),0);
            BlockPos pos=BlockPos.containing(feet);
            if(!p.serverLevel().hasChunkAt(pos) || !p.serverLevel().getWorldBorder().isWithinBounds(pos)) continue;
            if(feet.y<p.serverLevel().getMinBuildHeight() || feet.y+2>=p.serverLevel().getMaxBuildHeight()) continue;
            AABB box=p.getBoundingBox().move(feet.subtract(p.position()));
            if(p.serverLevel().noCollision(p,box)
                && !p.serverLevel().containsAnyLiquid(box)
                && p.serverLevel().getBlockState(pos.below()).isCollisionShapeFullBlock(p.serverLevel(),pos.below())) {
                p.connection.teleport(feet.x,feet.y,feet.z,p.getYRot(),p.getXRot());return true;
            }
        }
        return false;
    }
    public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        State s=state(p);
        if(!p.isAlive()) { s.infinity=false;s.blue=0;s.domain=0;s.purple=0;return; }
        ServerLevel level=p.serverLevel();
        if(s.dimension!=null && s.dimension!=level) {
            s.blue=0;s.domain=0;s.purple=0;s.infinity=false;Arrays.fill(s.ready,0);s.nextPacket=0;
        }
        s.dimension=level;
        if(s.infinity) {
            s.energy=Math.max(0,s.energy-.4);
            if(s.energy<=0) s.infinity=false;
            else {
                for(Projectile e:level.getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(3),
                    e->e.getOwner()!=p).stream().limit(64).toList()) {
                    Vec3 away=e.position().subtract(p.getEyePosition()).normalize();
                    e.setDeltaMovement(away.scale(.35));e.hurtMarked=true;
                }
                if(p.tickCount%8==0) ring(level,p.position().add(0,1,0),1.4,BLUE);
                if(p.tickCount%100==0) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,220,0,false,false));
            }
        } else s.energy=Math.min(100,s.energy+Settings.REGEN.get()/20);
        if(s.blue>0) {
            --s.blue;
            if(p.tickCount%3==0) ring(level,s.bluePoint,1,BLUE);
            for(LivingEntity e:targets(p,s.bluePoint,radius(7))) {
                e.setDeltaMovement(s.bluePoint.subtract(e.position()).normalize().scale(.32));e.hurtMarked=true;
                if(s.blue%20==0) damage(p,e,3);
            }
        }
        if(s.domain>0) {
            --s.domain;
            if(p.tickCount%8==0) ring(level,s.domainPoint.add(0,.2,0),radius(10),PURPLE);
            for(LivingEntity e:targets(p,s.domainPoint,radius(10))) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,9,false,false));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,10,4,false,false));
                e.setDeltaMovement(0,Math.min(0,e.getDeltaMovement().y),0);e.hurtMarked=true;
            }
        }
        if(s.purple>0) {
            --s.purple;
            Set<UUID> hit=new HashSet<>();
            // Three short substeps reduce tunnelling; the bolt advances 2.25 blocks/tick.
            for(int i=0;i<3;i++) {
                Vec3 next=s.purplePoint.add(s.direction.scale(.75));
                if(!level.hasChunkAt(BlockPos.containing(next))) {s.purple=0;break;}
                Vec3 collision=level.clip(new ClipContext(s.purplePoint,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
                boolean blocked=collision.distanceToSqr(next)>.0001;
                s.purplePoint=blocked?collision:next;
                level.sendParticles(PURPLE,s.purplePoint.x,s.purplePoint.y,s.purplePoint.z,8,.3,.3,.3,0);
                for(LivingEntity e:targets(p,s.purplePoint,radius(1.7))) {
                    if(hit.add(e.getUUID())) damage(p,e,30);
                }
                if(blocked) {
                    if(Settings.DESTRUCTION.get() && p.hasPermissions(2)) {
                        BlockPos center=BlockPos.containing(collision.add(s.direction.scale(.2)));
                        for(BlockPos pos:BlockPos.betweenClosed(center.offset(-1,-1,-1),center.offset(1,1,1))) {
                            BlockState block=level.getBlockState(pos);
                            if(level.hasChunkAt(pos) && level.mayInteract(p,pos) && level.getBlockEntity(pos)==null
                                && block.getDestroySpeed(level,pos)>=0) level.destroyBlock(pos,false,p);
                        }
                    } else {s.purple=0;break;}
                }
            }
        }
        if(p.tickCount%10==0) {
            StringBuilder hud=new StringBuilder("Энергия "+(int)s.energy+"/100"+(s.infinity?" | ∞":""));
            String[] keys={"R","G","V","Z","X","C","F","B"};
            long now=level.getGameTime();
            for(int i=0;i<8;i++) if(s.ready[i]>now) hud.append(" | ").append(keys[i]).append(":").append((s.ready[i]-now+19)/20);
            say(p,hud.toString());
        }
    }
    public static void incomingDamage(LivingIncomingDamageEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        State s=STATES.get(p.getUUID());
        if(s==null || !s.infinity || s.energy<2) return;
        Entity source=event.getSource().getDirectEntity();
        // Only entity-caused attacks: void, suffocation, /kill and environmental hazards are not blocked.
        if(source==null) return;
        if(source instanceof Player attacker && !p.canHarmPlayer(attacker)) return;
        s.energy=Math.max(0,s.energy-2);event.setCanceled(true);
    }
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { STATES.remove(event.getEntity().getUUID()); }
    private Abilities() {}
}
