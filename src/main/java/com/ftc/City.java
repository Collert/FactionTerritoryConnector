package com.ftc;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * What the map needs to know about one MineColonies colony.
 *
 * @param factionId the faction of the city's owner, or an empty string
 * @param chunks    the chunks the colony owns, as {@link net.minecraft.world.level.ChunkPos#toLong}
 */
public record City(ResourceKey<Level> dimension, int id, String name, int color, UUID owner, String ownerName, String factionId, LongSet chunks) {

    public record Key(ResourceKey<Level> dimension, int id) {
        public void write(FriendlyByteBuf buf) {
            buf.writeResourceKey(dimension);
            buf.writeVarInt(id);
        }

        public static Key read(FriendlyByteBuf buf) {
            return new Key(buf.readResourceKey(Registries.DIMENSION), buf.readVarInt());
        }
    }

    public Key key() {
        return new Key(dimension, id);
    }

    public void write(FriendlyByteBuf buf) {
        key().write(buf);
        buf.writeUtf(name);
        buf.writeInt(color);
        buf.writeUUID(owner);
        buf.writeUtf(ownerName);
        buf.writeUtf(factionId);
        buf.writeLongArray(chunks.toLongArray());
    }

    public static City read(FriendlyByteBuf buf) {
        Key key = Key.read(buf);
        return new City(key.dimension(), key.id(), buf.readUtf(), buf.readInt(), buf.readUUID(), buf.readUtf(), buf.readUtf(),
                new LongOpenHashSet(buf.readLongArray()));
    }
}
