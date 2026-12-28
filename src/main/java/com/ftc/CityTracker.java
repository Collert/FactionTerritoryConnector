package com.ftc;

import com.ftc.network.Network;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.util.ColonyUtils;
import com.talhanation.recruits.world.RecruitsFaction;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Knows which chunks each colony owns and tells every player's map.
 * MineColonies keeps the owner inside each chunk, which can only be read while the chunk is loaded, so this
 * remembers the owners. They're updated whenever a chunk loads or MineColonies changes its owner
 * (see {@link com.ftc.mixin.ColonyChunkOwnerMixin}).
 */
public class CityTracker {
    private static final int UPDATE_INTERVAL_TICKS = 20;

    /** What the players were last told. */
    private static final Map<City.Key, City> sent = new HashMap<>();
    private int ticks = 0;

    /** Chunk owners, saved with the world in data/factionterritoryconnector_cities.dat. */
    private static class Owners extends SavedData {
        private static final String NAME = "factionterritoryconnector_cities";
        private final Map<ResourceKey<Level>, Long2IntOpenHashMap> byDimension = new HashMap<>();

        static Owners get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(Owners::load, Owners::new, NAME);
        }

        int owner(ResourceKey<Level> dimension, long chunk) {
            Long2IntOpenHashMap owners = byDimension.get(dimension);
            return owners == null ? 0 : owners.get(chunk);
        }

        void set(ResourceKey<Level> dimension, long chunk, int colony) {
            if (owner(dimension, chunk) == colony) return;
            Long2IntOpenHashMap owners = byDimension.computeIfAbsent(dimension, d -> new Long2IntOpenHashMap());
            if (colony == 0) owners.remove(chunk);
            else owners.put(chunk, colony);
            setDirty();
        }

        static Owners load(CompoundTag tag) {
            Owners result = new Owners();
            for (Tag entry : tag.getList("colonies", Tag.TAG_COMPOUND)) {
                CompoundTag colony = (CompoundTag) entry;
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(colony.getString("dimension")));
                for (long chunk : colony.getLongArray("chunks")) result.set(dimension, chunk, colony.getInt("id"));
            }
            result.setDirty(false);
            return result;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag colonies = new ListTag();
            byDimension.forEach((dimension, owners) -> groupByColony(owners).forEach((id, chunks) -> {
                CompoundTag colony = new CompoundTag();
                colony.putString("dimension", dimension.location().toString());
                colony.putInt("id", id);
                colony.putLongArray("chunks", chunks.toLongArray());
                colonies.add(colony);
            }));
            tag.put("colonies", colonies);
            return tag;
        }
    }

    private static Map<Integer, LongSet> groupByColony(Long2IntOpenHashMap owners) {
        Map<Integer, LongSet> result = new HashMap<>();
        owners.long2IntEntrySet().fastForEach(e -> result.computeIfAbsent(e.getIntValue(), id -> new LongOpenHashSet()).add(e.getLongKey()));
        return result;
    }

    /** The colony that owns this chunk, or null. */
    @Nullable
    public static IColony cityAt(ServerLevel level, ChunkPos pos) {
        int id = Owners.get(level.getServer()).owner(level.dimension(), pos.toLong());
        return id == 0 ? null : IColonyManager.getInstance().getColonyByDimension(id, level.dimension());
    }

    public static void onOwnerChanged(LevelChunk chunk, int colony) {
        if (chunk.getLevel() instanceof ServerLevel level) {
            Owners.get(level.getServer()).set(level.dimension(), chunk.getPos().toLong(), colony);
        }
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (event.getChunk() instanceof LevelChunk chunk && chunk.getLevel() instanceof ServerLevel) {
            onOwnerChanged(chunk, ColonyUtils.getOwningColony(chunk));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < UPDATE_INTERVAL_TICKS) return;
        ticks = 0;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) sendChanges(server);
    }

    /** Also picks up renames, new colours, new owners and faction changes, which have no single event. */
    public static void sendChanges(MinecraftServer server) {
        Map<City.Key, City> current = currentCities(server);
        Set<City.Key> removed = new HashSet<>(sent.keySet());
        removed.removeAll(current.keySet());
        for (City.Key key : removed) Network.sendToAll(new Network.RemoveCity(key));
        for (City city : current.values()) {
            if (!city.equals(sent.get(city.key()))) Network.sendToAll(new Network.UpdateCity(city));
        }
        sent.clear();
        sent.putAll(current);
    }

    public static Map<City.Key, City> currentCities(MinecraftServer server) {
        Map<City.Key, City> result = new HashMap<>();
        Owners.get(server).byDimension.forEach((dimension, owners) -> groupByColony(owners).forEach((id, chunks) -> {
            IColony colony = IColonyManager.getInstance().getColonyByDimension(id, dimension);
            if (colony == null) return; // Deleted. Its chunks are cleaned up when they next load.
            String ownerName = colony.getPermissions().getOwnerName();
            if (ownerName == null || ownerName.startsWith("[")) return; // "[abandoned]": nobody's city, so not on the map.
            RecruitsFaction faction = Factions.ofPlayerName(server, ownerName);
            Integer color = colony.getTeamColonyColor() == null ? null : colony.getTeamColonyColor().getColor();
            UUID owner = colony.getPermissions().getOwner();
            City city = new City(dimension, id, colony.getName(), color == null ? 0xFFFFFF : color,
                    owner == null ? Util.NIL_UUID : owner, ownerName, faction == null ? "" : faction.getStringID(), chunks);
            result.put(city.key(), city);
        }));
        return result;
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (City city : sent.values()) Network.sendTo(player, new Network.UpdateCity(city));
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        sent.clear();
    }
}
