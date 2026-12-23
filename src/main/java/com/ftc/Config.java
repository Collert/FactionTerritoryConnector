package com.ftc;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-world settings: serverconfig/factionterritoryconnector-server.toml. The price per chunk is Recruits' ChunkCost. */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_CLAIM_DISTANCE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        MAX_CLAIM_DISTANCE = builder
                .comment("How many chunks away from themselves a faction leader can claim land on the map.")
                .defineInRange("maxClaimDistance", 5, 0, 64);
        SPEC = builder.build();
    }

    private Config() {}
}
