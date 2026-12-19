package dev.gptmobile.gojospatial;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(GojoSpatial.ID)
public final class GojoSpatial {
    public static final String ID = "gojospatial";
    public GojoSpatial(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Settings.SPEC);
        bus.addListener(this::network);
        NeoForge.EVENT_BUS.addListener(Abilities::tick);
        NeoForge.EVENT_BUS.addListener(Abilities::incomingDamage);
        NeoForge.EVENT_BUS.addListener(Abilities::logout);
    }
    private void network(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Cast.TYPE, Cast.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                Abilities.cast(player, payload.ability());
            }
        });
    }
    public record Cast(int ability) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ID, "cast"));
        public static final StreamCodec<FriendlyByteBuf, Cast> CODEC = new StreamCodec<>() {
            @Override public Cast decode(FriendlyByteBuf buf) { return new Cast(buf.readVarInt()); }
            @Override public void encode(FriendlyByteBuf buf, Cast data) { buf.writeVarInt(data.ability()); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
