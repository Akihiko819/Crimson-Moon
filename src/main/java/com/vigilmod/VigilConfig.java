package com.vigilmod;

import net.minecraftforge.common.ForgeConfigSpec;

public final class VigilConfig {
    public static final ForgeConfigSpec COMMON;
    public static final ForgeConfigSpec CLIENT;
    public static final ForgeConfigSpec.IntValue OBSERVE_DAYS, MIN_SECONDS, MAX_SECONDS;
    public static final ForgeConfigSpec.BooleanValue HUNTS, SCARE_OVERLAY, BREAK_BLOCKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        OBSERVE_DAYS = b.comment("Minecraft days it only watches before it turns on you").defineInRange("observeDays", 3, 0, 1000);
        MIN_SECONDS = b.comment("Shortest wait between appearances").defineInRange("minSecondsBetweenEvents", 100, 10, 36000);
        MAX_SECONDS = b.comment("Longest wait between appearances").defineInRange("maxSecondsBetweenEvents", 260, 10, 36000);
        HUNTS = b.comment("Allow it to attack (false = jumpscares and watching only)").define("hunts", true);
        BREAK_BLOCKS = b.comment("Let it break doors, cages and walls while hunting (also obeys the mobGriefing gamerule)")
                .define("breakBlocks", true);
        COMMON = b.build();
        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        SCARE_OVERLAY = c.comment("Show the full-screen face during jumpscares").define("jumpscareOverlay", true);
        CLIENT = c.build();
    }
}
