package com.ftc;

import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsClaimManager;
import com.talhanation.recruits.world.RecruitsFaction;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Adds and removes chunks in Recruits' claims. A Recruits claim is a group of up to 50 chunks, so new land joins a
 * neighbouring claim of the same faction if there's room. Claims are saved once per call, because every
 * Recruits claim update re-sends all claims to every player.
 */
public final class RecruitsClaimEditor {
    private RecruitsClaimEditor() {}

    public static void add(ServerLevel overworld, Collection<ChunkPos> chunks, RecruitsFaction faction, UUID leader) {
        RecruitsClaimManager manager = ClaimEvents.recruitsClaimManager;
        Set<RecruitsClaim> changed = new LinkedHashSet<>();
        // The manager's lookup only updates when a claim is saved, so remember this call's chunks separately.
        Map<ChunkPos, RecruitsClaim> added = new HashMap<>();
        for (ChunkPos pos : chunks) {
            RecruitsClaim target = findNeighbour(manager, added, pos, faction);
            if (target == null) {
                target = new RecruitsClaim(faction.getTeamDisplayName(), faction);
                target.setCenter(pos);
                target.setPlayer(new RecruitsPlayerInfo(leader, faction.getTeamLeaderName(), faction));
            }
            target.addChunk(pos);
            added.put(pos, target);
            changed.add(target);
        }
        for (RecruitsClaim claim : changed) manager.addOrUpdateClaim(overworld, claim);
    }

    public static void remove(ServerLevel overworld, Collection<ChunkPos> chunks) {
        RecruitsClaimManager manager = ClaimEvents.recruitsClaimManager;
        Set<RecruitsClaim> changed = new LinkedHashSet<>();
        for (ChunkPos pos : chunks) {
            RecruitsClaim claim = manager.getClaim(pos);
            if (claim == null) continue;
            claim.removeChunk(pos);
            changed.add(claim);
        }
        for (RecruitsClaim claim : changed) {
            if (claim.getClaimedChunks().isEmpty()) {
                claim.isRemoved = true;
            } else if (!claim.containsChunk(claim.getCenter())) {
                claim.setCenter((ChunkPos) claim.getClaimedChunks().get(0));
            }
            manager.addOrUpdateClaim(overworld, claim);
        }
    }

    @Nullable
    private static RecruitsClaim findNeighbour(RecruitsClaimManager manager, Map<ChunkPos, RecruitsClaim> added,
                                               ChunkPos pos, RecruitsFaction faction) {
        ChunkPos[] neighbours = {
                new ChunkPos(pos.x + 1, pos.z), new ChunkPos(pos.x - 1, pos.z),
                new ChunkPos(pos.x, pos.z + 1), new ChunkPos(pos.x, pos.z - 1)
        };
        for (ChunkPos neighbour : neighbours) {
            RecruitsClaim claim = added.containsKey(neighbour) ? added.get(neighbour) : manager.getClaim(neighbour);
            if (claim != null && !claim.isUnderSiege && claim.getClaimedChunks().size() < RecruitsClaim.MAX_SIZE
                    && Factions.isSame(Factions.ownerOf(claim), faction)) {
                return claim;
            }
        }
        return null;
    }
}
