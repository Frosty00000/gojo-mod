package dev.gptmobile.gojospatial;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Settings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DESTRUCTION, PVP;
    public static final ModConfigSpec.DoubleValue DAMAGE, REGEN, RADIUS;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("World-specific server settings. Destruction also requires permission level 2.");
        DESTRUCTION = b.define("destroyBlocks", false);
        PVP = b.define("affectPlayers", false);
        DAMAGE = b.defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        REGEN = b.defineInRange("energyPerSecond", 6.0, 0.0, 100.0);
        RADIUS = b.defineInRange("radiusMultiplier", 1.0, 0.25, 2.0);
        SPEC = b.build();
    }
    private Settings() {}
}
