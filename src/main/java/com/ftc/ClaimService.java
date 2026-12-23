package com.ftc;

import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.config.RecruitsServerConfig;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The rules for claiming and giving up faction land. Claims are stored as Recruits claims, so sieges work on them. */
public final class ClaimService {
    private static final String KEY = "factionterritoryconnector.claim.";

    private ClaimService() {}

    public static void handle(ServerPlayer player, boolean claim, int left, int top, int right, int bottom) {
        if (ClaimEvents.recruitsClaimManager == null) return;
        RecruitsFaction faction = Factions.of(player);
        if (faction == null) {
            refuse(player, "no_faction");
        } else if (!Factions.isLeader(player, faction)) {
            refuse(player, "not_leader", faction.getTeamLeaderName(), faction.getTeamDisplayName());
        } else if (player.level().dimension() != Level.OVERWORLD) {
            refuse(player, "overworld_only");
        } else if (claim) {
            claim(player, faction, left, top, right, bottom);
        } else {
            unclaim(player, faction, left, top, right, bottom);
        }
    }

    private static void claim(ServerPlayer player, RecruitsFaction faction, int left, int top, int right, int bottom) {
        if (!RecruitsServerConfig.AllowClaiming.get()) {
            refuse(player, "disabled");
            return;
        }
        ChunkPos here = player.chunkPosition();
        int reach = Config.MAX_CLAIM_DISTANCE.get();
        boolean tooFar = left < here.x - reach || right > here.x + reach || top < here.z - reach || bottom > here.z + reach;

        List<ChunkPos> free = new ArrayList<>();
        String blockedBy = null;
        // Only look at chunks within reach, so a huge request can't slow the server down.
        for (int x = Math.max(left, here.x - reach); x <= Math.min(right, here.x + reach); x++) {
            for (int z = Math.max(top, here.z - reach); z <= Math.min(bottom, here.z + reach); z++) {
                ChunkPos pos = new ChunkPos(x, z);
                RecruitsClaim existing = ClaimEvents.recruitsClaimManager.getClaim(pos);
                if (existing != null) {
                    blockedBy = Factions.isSame(Factions.ownerOf(existing), faction) ? "already_yours" : "other_faction";
                } else if (CityTracker.cityAt(player.serverLevel(), pos) != null) {
                    blockedBy = "city";
                } else {
                    free.add(pos);
                }
            }
        }
        if (free.isEmpty()) {
            if (blockedBy == null) refuse(player, "too_far", reach);
            else refuse(player, blockedBy);
            return;
        }

        int cost = CurrencyBridge.getChunkCost();
        int count = Math.min(free.size(), CurrencyBridge.getAffordableChunks(player));
        if (count == 0) {
            refuse(player, "too_expensive", cost, CurrencyBridge.getCurrencyName(), CurrencyBridge.getBalance(player));
            return;
        }
        // Nearest first, so what they can pay for stays in one piece.
        free.sort(Comparator.comparingInt(pos -> pos.getChessboardDistance(here)));
        if (!CurrencyBridge.tryCharge(player, cost * count)) return;
        RecruitsClaimEditor.add(player.server.overworld(), free.subList(0, count), faction, player.getUUID());

        MutableComponent message = Component.translatable(KEY + "done", count, cost * count, CurrencyBridge.getCurrencyName(),
                CurrencyBridge.getBalance(player));
        if (count < free.size()) message.append(" ").append(Component.translatable(KEY + "ran_out", free.size() - count));
        else if (tooFar) message.append(" ").append(Component.translatable(KEY + "partly_too_far", reach));
        player.sendSystemMessage(message.withStyle(ChatFormatting.GREEN));
    }

    private static void unclaim(ServerPlayer player, RecruitsFaction faction, int left, int top, int right, int bottom) {
        List<ChunkPos> mine = new ArrayList<>();
        for (RecruitsClaim claim : ClaimEvents.recruitsClaimManager.getAllClaims()) {
            if (!Factions.isSame(Factions.ownerOf(claim), faction)) continue;
            for (Object chunk : claim.getClaimedChunks()) {
                ChunkPos pos = (ChunkPos) chunk;
                if (pos.x < left || pos.x > right || pos.z < top || pos.z > bottom) continue;
                if (claim.isUnderSiege) {
                    // Otherwise a leader could end a siege by giving the land up.
                    refuse(player, "besieged");
                    return;
                }
                mine.add(pos);
            }
        }
        if (mine.isEmpty()) {
            refuse(player, "not_yours");
            return;
        }
        RecruitsClaimEditor.remove(player.server.overworld(), mine);
        player.sendSystemMessage(Component.translatable(KEY + "gave_up", mine.size()).withStyle(ChatFormatting.GREEN));
    }

    /**
     * Recruits' own map sends the whole edited claim and its server side trusts it. Take over only what a leader may
     * change there: the name, who may use the land, and giving the whole claim up.
     */
    public static void handleRecruitsEdit(ServerPlayer player, RecruitsClaim edited) {
        RecruitsClaim claim = null;
        for (RecruitsClaim candidate : ClaimEvents.recruitsClaimManager.getAllClaims()) {
            if (candidate.getUUID().equals(edited.getUUID())) claim = candidate;
        }
        if (claim == null) return;
        boolean admin = player.isCreative() && player.hasPermissions(2);
        if (!admin && !Factions.isLeader(player, Factions.ownerOf(claim))) return;
        if (edited.isRemoved) {
            if (claim.isUnderSiege && !admin) {
                refuse(player, "besieged");
                return;
            }
            RecruitsClaimEditor.remove(player.server.overworld(), new ArrayList<ChunkPos>(claim.getClaimedChunks()));
            return;
        }
        claim.setName(edited.getName());
        claim.setBlockInteractionAllowed(edited.isBlockInteractionAllowed());
        claim.setBlockPlacementAllowed(edited.isBlockPlacementAllowed());
        claim.setBlockBreakingAllowed(edited.isBlockBreakingAllowed());
        ClaimEvents.recruitsClaimManager.addOrUpdateClaim(player.server.overworld(), claim);
    }

    private static void refuse(ServerPlayer player, String reason, Object... args) {
        player.sendSystemMessage(Component.translatable(KEY + reason, args).withStyle(ChatFormatting.RED));
    }
}
