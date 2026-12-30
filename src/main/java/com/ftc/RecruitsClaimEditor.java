package com.ftc;

import com.talhanation.recruits.config.RecruitsServerConfig;
import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsClaimManager;
import com.talhanation.recruits.world.RecruitsFaction;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Adds and removes chunks in Recruits' claims. A Recruits claim is a group of up to 50 chunks, so new land joins a
 * neighbouring claim of the same faction if there's room. Claims are saved once per call, because every
 * Recruits claim update re-sends all claims to every player.
 */
public final class RecruitsClaimEditor {
    private RecruitsClaimEditor() {}

    /**
     * Fills one claim at a time, chunk by touching chunk, so that one piece of land doesn't end up as several claims:
     * those would be besieged separately.
     */
    public static void add(ServerLevel overworld, Collection<ChunkPos> chunks, RecruitsFaction faction, UUID leader) {
        RecruitsClaimManager manager = ClaimEvents.recruitsClaimManager;
        Set<RecruitsClaim> changed = new LinkedHashSet<>();
        List<ChunkPos> starts = new ArrayList<>(chunks);
        // Beside our own land first, then from one corner, so what's left over stays in one piece.
        starts.sort(Comparator.comparing((ChunkPos pos) -> findNeighbour(manager, pos, faction) == null)
                .thenComparingInt(pos -> pos.x + pos.z));
        Set<ChunkPos> left = new HashSet<>(chunks);
        for (ChunkPos start : starts) {
            if (!left.contains(start)) continue;
            RecruitsClaim target = findNeighbour(manager, start, faction);
            if (target == null) {
                target = new RecruitsClaim(faction.getTeamDisplayName(), faction);
                target.setCenter(start);
                target.setPlayer(new RecruitsPlayerInfo(leader, faction.getTeamLeaderName(), faction));
            }
            Deque<ChunkPos> next = new ArrayDeque<>(List.of(start));
            while (!next.isEmpty() && target.getClaimedChunks().size() < RecruitsServerConfig.MaxClaimChunks.get()) {
                ChunkPos pos = next.poll();
                if (!left.remove(pos)) continue;
                target.addChunk(pos);
                next.addAll(List.of(neighbours(pos)));
            }
            changed.add(target);
        }
        for (RecruitsClaim claim : changed) manager.addOrUpdateClaim(overworld, claim);
    }

    private static ChunkPos[] neighbours(ChunkPos pos) {
        return new ChunkPos[]{
                new ChunkPos(pos.x + 1, pos.z), new ChunkPos(pos.x - 1, pos.z),
                new ChunkPos(pos.x, pos.z + 1), new ChunkPos(pos.x, pos.z - 1)
        };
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
    private static RecruitsClaim findNeighbour(RecruitsClaimManager manager, ChunkPos pos, RecruitsFaction faction) {
        for (ChunkPos neighbour : neighbours(pos)) {
            RecruitsClaim claim = manager.getClaim(neighbour);
            if (claim != null && !claim.isUnderSiege && claim.getClaimedChunks().size() < RecruitsServerConfig.MaxClaimChunks.get()
                    && Factions.isSame(Factions.ownerOf(claim), faction)) {
                return claim;
            }
        }
        return null;
    }
}
