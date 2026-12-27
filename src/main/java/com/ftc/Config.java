package com.ftc;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-world settings: serverconfig/factionterritoryconnector-server.toml. The price per chunk is Recruits' ChunkCost. */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_CLAIM_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue RAIDS_ENABLED, RAID_NEEDS_ENEMY;
    public static final ForgeConfigSpec.IntValue RAID_MINUTES, RAID_WARNING, RAID_EMPTY_SECONDS, RAID_MIN_RAIDERS, RAID_ABSENT_DAYS,
            RAID_DISTANCE, RAID_MIN_CITIZENS, RAID_MIN_DAYS, RAID_MOST_KILLED, RAID_CITY_REST, RAID_ATTACKER_REST;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        MAX_CLAIM_DISTANCE = builder
                .comment("How many chunks away from themselves a faction leader can claim land on the map.")
                .defineInRange("maxClaimDistance", 5, 0, 64);
        builder.comment("Players raiding another faction's city").push("raids");
        RAIDS_ENABLED = builder.define("enabled", true);
        RAID_MINUTES = builder.comment("How long raiders have.").defineInRange("minutes", 10, 1, 120);
        RAID_WARNING = builder.comment("Seconds between the horn and the raid.").defineInRange("warningSeconds", 60, 0, 600);
        RAID_EMPTY_SECONDS = builder.comment("The raid ends early when no living raider has been near the city for this many seconds.")
                .defineInRange("endsWhenEmptySeconds", 30, 5, 600);
        RAID_MIN_RAIDERS = builder.comment("Members of the raiding faction who have to be near the city.").defineInRange("minRaiders", 1, 1, 50);
        RAID_ABSENT_DAYS = builder.comment("A city can't be raided while nobody from it is online, unless everyone from it has been away for this many real days.",
                        "0 allows raids on offline players at any time, -1 never allows them.")
                .defineInRange("offlineProtectionDays", 10, -1, 3650);
        RAID_DISTANCE = builder.comment("How many chunks from the city's border still count as near.").defineInRange("distance", 4, 0, 16);
        RAID_NEEDS_ENEMY = builder.comment("The raiders' leader has to declare the city's faction an enemy first. Cities whose owner has no faction can always be raided.")
                .define("onlyEnemies", true);
        RAID_MIN_CITIZENS = builder.comment("Smaller cities can't be raided.").defineInRange("minCitizens", 10, 0, 500);
        RAID_MIN_DAYS = builder.comment("Younger cities can't be raided. In game days.").defineInRange("minCityDays", 14, 0, 1000);
        RAID_MOST_KILLED = builder.comment("Percent of the citizens who can be killed in one raid. Guards don't count and can always be fought.")
                .defineInRange("mostKilledPercent", 50, 0, 100);
        RAID_CITY_REST = builder.comment("Hours before the same city can be raided again. Real time.").defineInRange("cityRestHours", 24, 0, 720);
        RAID_ATTACKER_REST = builder.comment("Minutes before the same faction can start another raid, also after one that was called off. Real time.")
                .defineInRange("attackerRestMinutes", 60, 0, 10080);
        builder.pop();
        SPEC = builder.build();
    }

    private Config() {}
}
