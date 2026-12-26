package com.ftc;

import com.ftc.network.Network;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Shows MineColonies cities and Recruits faction land on Xaero's maps, and lets faction leaders claim land there. */
@Mod(FactionTerritoryConnector.MOD_ID)
public class FactionTerritoryConnector {
    public static final Logger LOGGER = LogManager.getLogger();
    public static final String MOD_ID = "factionterritoryconnector";

    public FactionTerritoryConnector() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        Network.register();
        MinecraftForge.EVENT_BUS.register(new CityTracker());
        MinecraftForge.EVENT_BUS.register(new ClaimProtection());
        MinecraftForge.EVENT_BUS.register(new Raids());
    }
}
