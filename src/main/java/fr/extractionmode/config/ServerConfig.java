package fr.extractionmode.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Config SERVER (world/serverconfig/extractionmode-server.toml). */
public class ServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_CAVE;
    public static final ForgeConfigSpec.IntValue MIN_QUOTA, MAX_QUOTA, MIN_MINUTES, MAX_MINUTES,
            START_COUNTDOWN, EXTRACT_COUNTDOWN, SPAWN_MIN, SPAWN_MAX, START_MAGS,
            LOBBY_X, LOBBY_Y, LOBBY_Z, EQUIP_LIVES,
            V_COAL, V_COPPER, V_IRON, V_GOLD, V_DIAMOND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> STARTER_KIT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("run");
        MIN_QUOTA = b.comment("Quota minimum ($)").defineInRange("minQuota", 1000, 1, 1_000_000);
        MAX_QUOTA = b.comment("Quota maximum ($)").defineInRange("maxQuota", 3000, 1, 1_000_000);
        MIN_MINUTES = b.comment("Temps (min) pour le quota minimum").defineInRange("minMinutes", 10, 1, 600);
        MAX_MINUTES = b.comment("Temps (min) pour le quota maximum").defineInRange("maxMinutes", 20, 1, 600);
        START_COUNTDOWN = b.comment("Compte à rebours avant le départ (s)").defineInRange("startCountdownSeconds", 10, 1, 120);
        EXTRACT_COUNTDOWN = b.comment("Compte à rebours d'extraction (s)").defineInRange("extractionCountdownSeconds", 30, 1, 300);
        SPAWN_MIN = b.comment("Distance min du point d'apparition par rapport à 0,0").defineInRange("spawnMinDistance", 500, 0, 29_000_000);
        SPAWN_MAX = b.comment("Distance max du point d'apparition par rapport à 0,0").defineInRange("spawnMaxDistance", 3000, 1, 29_000_000);
        START_MAGS = b.comment("Nombre de chargeurs de munitions donnés au départ pour l'arme principale").defineInRange("startMagazines", 4, 0, 64);
        EQUIP_LIVES = b.comment("Nombre de morts avant disparition d'un équipement acheté").defineInRange("equipmentLives", 3, 1, 100);
        REQUIRE_CAVE = b.comment("Apparaître obligatoirement près d'une grotte (mettre false dans un monde sans grottes)")
                .define("requireCaveNearby", true);
        STARTER_KIT = b.comment("Kit de départ donné à chaque mission (format modid:item:quantité)")
                .defineListAllowEmpty("starterKit", List.of(
                        "minecraft:iron_pickaxe:1", "minecraft:iron_axe:1",
                        "minecraft:cooked_beef:16", "minecraft:torch:32"), o -> o instanceof String);
        b.pop();
        b.push("lobby");
        LOBBY_X = b.comment("Point d'apparition dans le lobby (overworld)").defineInRange("x", 0, -29_000_000, 29_000_000);
        LOBBY_Y = b.defineInRange("y", 250, -64, 300);
        LOBBY_Z = b.defineInRange("z", 0, -29_000_000, 29_000_000);
        b.pop();
        b.comment("Valeur ($) des minerais").push("ores");
        V_COAL = b.defineInRange("coal", 5, 0, 100000);
        V_COPPER = b.defineInRange("copper", 5, 0, 100000);
        V_IRON = b.defineInRange("iron", 20, 0, 100000);
        V_GOLD = b.defineInRange("gold", 100, 0, 100000);
        V_DIAMOND = b.defineInRange("diamond", 200, 0, 100000);
        b.pop();
        SPEC = b.build();
    }
}
