package com.ftc.client;

import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/**
 * One piece of land on the map: a city, or a faction's claimed land.
 *
 * @param key       chunks with the same key belong together, so there's no border line between them
 * @param cityName  null for faction land outside cities
 * @param cityOwner the player who owns the city
 * @param factionId empty if a city's owner has no faction
 */
public record Territory(String key, @Nullable String cityName, @Nullable String cityOwner, String factionId, String factionName, int color, boolean besieged) {

    public Component title() {
        return cityName != null ? Component.literal(cityName) : factionLand();
    }

    /** Who owns the city, or null for faction land. */
    @Nullable
    public Component owner() {
        return cityOwner == null ? null : Component.translatable("factionterritoryconnector.owner", cityOwner);
    }

    /** The last line: whose land a city is on. */
    @Nullable
    public Component subtitle() {
        return cityName != null && !factionId.isEmpty() ? factionLand() : null;
    }

    private Component factionLand() {
        return Component.translatable("factionterritoryconnector.land", factionName);
    }

    @Nullable
    public RecruitsFaction faction() {
        return findFaction(factionId);
    }

    @Nullable
    static RecruitsFaction findFaction(String id) {
        if (id.isEmpty()) return null;
        for (RecruitsFaction faction : ClientManager.factions) {
            if (id.equals(faction.getStringID())) return faction;
        }
        // The full list may not have arrived yet; claims carry a copy of their owner.
        for (RecruitsClaim claim : ClientManager.recruitsClaims) {
            if (claim.getOwnerFaction() != null && id.equals(claim.getOwnerFactionStringID())) return claim.getOwnerFaction();
        }
        return null;
    }
}
