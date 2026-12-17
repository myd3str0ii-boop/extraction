package fr.extractionmode.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Config CLIENT : position du HUD (config/extractionmode-client.toml). */
public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Anchor> MONEY_ANCHOR, TIMER_ANCHOR;
    public static final ForgeConfigSpec.IntValue MONEY_X, MONEY_Y, TIMER_X, TIMER_Y, GAUGE_WIDTH;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Position de la jauge d'argent (ancrage + décalage en pixels)").push("money_gauge");
        MONEY_ANCHOR = b.defineEnum("anchor", Anchor.TOP_RIGHT);
        MONEY_X = b.defineInRange("offsetX", -8, -4000, 4000);
        MONEY_Y = b.defineInRange("offsetY", 8, -4000, 4000);
        GAUGE_WIDTH = b.defineInRange("width", 160, 60, 600);
        b.pop();
        b.comment("Position du timer").push("timer");
        TIMER_ANCHOR = b.defineEnum("anchor", Anchor.TOP_CENTER);
        TIMER_X = b.defineInRange("offsetX", 0, -4000, 4000);
        TIMER_Y = b.defineInRange("offsetY", 6, -4000, 4000);
        b.pop();
        SPEC = b.build();
    }
}
