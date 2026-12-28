package com.ftc.client;

import com.ftc.City;
import com.ftc.FactionTerritoryConnector;
import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsFaction;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Everything both maps draw: cities sent by our server side, plus the claims Recruits already sends to every player. */
@Mod.EventBusSubscriber(modid = FactionTerritoryConnector.MOD_ID, value = Dist.CLIENT)
public final class ClientTerritories {
    private static final int UPDATE_INTERVAL_TICKS = 10;

    /** One dimension's land. Never changed once built, because the map also reads it from its own threads. */
    private record DimensionLand(Long2ObjectOpenHashMap<Territory> chunks, LongSet regions) {}

    private static final Map<City.Key, City> cities = new HashMap<>();
    private static volatile Map<ResourceKey<Level>, DimensionLand> land = Map.of();
    private static int ticks = 0;

    private ClientTerritories() {}

    public static void updateCity(City city) {
        cities.put(city.key(), city);
    }

    public static void removeCity(City.Key key) {
        cities.remove(key);
    }

    @Nullable
    public static Territory at(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        DimensionLand here = land.get(dimension);
        return here == null ? null : here.chunks().get(ChunkPos.asLong(chunkX, chunkZ));
    }

    @Nullable
    public static City cityAt(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        for (City city : cities.values()) {
            if (city.dimension() == dimension && city.chunks().contains(ChunkPos.asLong(chunkX, chunkZ))) return city;
        }
        return null;
    }

    /** A region is 32x32 chunks. */
    public static boolean hasLandInRegion(ResourceKey<Level> dimension, int regionX, int regionZ) {
        DimensionLand here = land.get(dimension);
        return here != null && here.regions().contains(ChunkPos.asLong(regionX, regionZ));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().level == null || ++ticks < UPDATE_INTERVAL_TICKS) return;
        ticks = 0;
        // Recruits has no event for new claim data, so rebuild and compare.
        Map<ResourceKey<Level>, DimensionLand> before = land;
        Map<ResourceKey<Level>, DimensionLand> after = build();
        if (after.equals(before)) return;
        land = after;
        refreshMaps(before, after);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        cities.clear();
        land = Map.of();
    }

    private static Map<ResourceKey<Level>, DimensionLand> build() {
        Map<ResourceKey<Level>, DimensionLand> result = new HashMap<>();
        for (RecruitsClaim claim : new ArrayList<>(ClientManager.recruitsClaims)) {
            if (claim.isRemoved || claim.getOwnerFaction() == null) continue;
            String id = claim.getOwnerFactionStringID();
            Territory territory = new Territory("claim:" + id + ":" + claim.isUnderSiege, null, null, id, factionName(id), factionColor(id), claim.isUnderSiege);
            for (Object chunk : claim.getClaimedChunks()) put(result, Level.OVERWORLD, ((ChunkPos) chunk).toLong(), territory);
        }
        for (City city : cities.values()) {
            Territory territory = new Territory("city:" + city.id(), city.name(), city.ownerName(), city.factionId(), factionName(city.factionId()), city.color(), false);
            city.chunks().forEach((long chunk) -> {
                DimensionLand here = result.get(city.dimension());
                Territory claimed = here == null ? null : here.chunks().get(chunk);
                // Where a city has grown into another faction's land, that faction still protects it, so keep showing them.
                if (claimed == null || claimed.factionId().equals(city.factionId())) put(result, city.dimension(), chunk, territory);
            });
        }
        return result;
    }

    private static void put(Map<ResourceKey<Level>, DimensionLand> result, ResourceKey<Level> dimension, long chunk, Territory territory) {
        DimensionLand here = result.computeIfAbsent(dimension, d -> new DimensionLand(new Long2ObjectOpenHashMap<>(), new LongOpenHashSet()));
        here.chunks().put(chunk, territory);
        here.regions().add(ChunkPos.asLong(ChunkPos.getX(chunk) >> 5, ChunkPos.getZ(chunk) >> 5));
    }

    private static String factionName(String id) {
        RecruitsFaction faction = Territory.findFaction(id);
        String name = faction == null ? null : faction.getTeamDisplayName();
        return name == null || name.isEmpty() ? id : name;
    }

    /** The faction's own colour, or else its leader's city colour. */
    private static int factionColor(String id) {
        RecruitsFaction faction = Territory.findFaction(id);
        if (faction != null) {
            ChatFormatting color = ChatFormatting.getById(faction.getTeamColor());
            if (color != null && color.getColor() != null) return color.getColor();
            for (City city : cities.values()) {
                if (city.owner().equals(faction.getTeamLeaderUUID())) return city.color();
            }
        }
        return 0xAAAAAA;
    }

    /** Redraws only the map regions whose land changed. */
    private static void refreshMaps(Map<ResourceKey<Level>, DimensionLand> before, Map<ResourceKey<Level>, DimensionLand> after) {
        Set<ResourceKey<Level>> dimensions = new HashSet<>(before.keySet());
        dimensions.addAll(after.keySet());
        for (ResourceKey<Level> dimension : dimensions) {
            Long2ObjectOpenHashMap<Territory> old = before.containsKey(dimension) ? before.get(dimension).chunks() : new Long2ObjectOpenHashMap<>();
            Long2ObjectOpenHashMap<Territory> now = after.containsKey(dimension) ? after.get(dimension).chunks() : new Long2ObjectOpenHashMap<>();
            LongSet chunks = new LongOpenHashSet(old.keySet());
            chunks.addAll(now.keySet());
            LongSet regions = new LongOpenHashSet();
            chunks.forEach((long chunk) -> {
                if (Objects.equals(old.get(chunk), now.get(chunk))) return;
                int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
                regions.add(ChunkPos.asLong(x >> 5, z >> 5));
                // A neighbour's border line can change too.
                regions.add(ChunkPos.asLong((x + 1) >> 5, z >> 5));
                regions.add(ChunkPos.asLong((x - 1) >> 5, z >> 5));
                regions.add(ChunkPos.asLong(x >> 5, (z + 1) >> 5));
                regions.add(ChunkPos.asLong(x >> 5, (z - 1) >> 5));
            });
            XaeroMaps.refresh(dimension, regions);
        }
    }
}
