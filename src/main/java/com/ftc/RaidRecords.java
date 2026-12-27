package com.ftc;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Each city's last raid: how long it rests, and news for an owner who was offline. Also when players were last here. In data/factionterritoryconnector_raids.dat. */
class RaidRecords extends SavedData {
    private static final String NAME = "factionterritoryconnector_raids";
    private final Map<City.Key, Last> cities = new HashMap<>();
    private final Map<UUID, Long> lastSeen = new HashMap<>();

    /** @param absentOwner the owner who hasn't heard of it yet, or null */
    record Last(long restsUntil, String attackers, int killed, @Nullable UUID absentOwner) {}

    static RaidRecords get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(RaidRecords::load, RaidRecords::new, NAME);
    }

    long restsUntil(City.Key city) {
        Last last = cities.get(city);
        return last == null ? 0 : last.restsUntil;
    }

    void raided(City.Key city, long restsUntil, String attackers, @Nullable UUID absentOwner) {
        cities.put(city, new Last(restsUntil, attackers, 0, absentOwner));
        setDirty();
    }

    void killed(City.Key city, int killed) {
        cities.computeIfPresent(city, (key, last) -> new Last(last.restsUntil, last.attackers, killed, last.absentOwner));
        setDirty();
    }

    void seen(UUID player) {
        lastSeen.put(player, System.currentTimeMillis());
        setDirty();
    }

    /** When this player was last online. Someone who was never noted, like in a world from before this record, counts from now. */
    long lastSeen(UUID player) {
        Long time = lastSeen.get(player);
        if (time != null) return time;
        seen(player);
        return lastSeen.get(player);
    }

    /** The raids this owner missed. They're only given once. */
    Map<City.Key, Last> takeNews(UUID owner) {
        Map<City.Key, Last> news = new HashMap<>();
        cities.forEach((city, last) -> {
            if (owner.equals(last.absentOwner)) news.put(city, last);
        });
        news.forEach((city, last) -> cities.put(city, new Last(last.restsUntil, last.attackers, last.killed, null)));
        if (!news.isEmpty()) setDirty();
        return news;
    }

    private static RaidRecords load(CompoundTag tag) {
        RaidRecords result = new RaidRecords();
        for (Tag entry : tag.getList("cities", Tag.TAG_COMPOUND)) {
            CompoundTag city = (CompoundTag) entry;
            City.Key key = new City.Key(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(city.getString("dimension"))), city.getInt("id"));
            result.cities.put(key, new Last(city.getLong("restsUntil"), city.getString("attackers"), city.getInt("killed"),
                    city.hasUUID("absentOwner") ? city.getUUID("absentOwner") : null));
        }
        CompoundTag seen = tag.getCompound("lastSeen");
        for (String id : seen.getAllKeys()) result.lastSeen.put(UUID.fromString(id), seen.getLong(id));
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        cities.forEach((key, last) -> {
            CompoundTag city = new CompoundTag();
            city.putString("dimension", key.dimension().location().toString());
            city.putInt("id", key.id());
            city.putLong("restsUntil", last.restsUntil);
            city.putString("attackers", last.attackers);
            city.putInt("killed", last.killed);
            if (last.absentOwner != null) city.putUUID("absentOwner", last.absentOwner);
            list.add(city);
        });
        tag.put("cities", list);
        CompoundTag seen = new CompoundTag();
        lastSeen.forEach((player, time) -> seen.putLong(player.toString(), time));
        tag.put("lastSeen", seen);
        return tag;
    }
}
