package com.ftc;

import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.world.RecruitsClaim;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;

/**
 * Closes the gaps in Recruits' land protection. Recruits stops outsiders from breaking and placing blocks by hand,
 * even during a siege. This adds:
 * - explosions and cannon shots only damage claimed land while it's under siege
 * - outsiders can't use buckets there
 */
public class ClaimProtection {
    @Nullable
    private static RecruitsClaim getClaim(Level level, BlockPos pos) {
        // Recruits claims only exist in the overworld.
        if (level.isClientSide() || level.dimension() != Level.OVERWORLD || ClaimEvents.recruitsClaimManager == null) return null;
        RecruitsClaim claim = ClaimEvents.recruitsClaimManager.getClaim(new ChunkPos(pos));
        return claim == null || claim.getOwnerFaction() == null ? null : claim;
    }

    private static boolean isMember(@Nullable LivingEntity entity, RecruitsClaim claim) {
        return entity != null && entity.getTeam() != null && entity.getTeam().getName().equals(claim.getOwnerFactionStringID());
    }

    /** True if siege weapons can't damage this block, because it's on claimed land that isn't under siege. */
    public static boolean isProtectedFromSiegeWeapons(Level level, BlockPos pos) {
        RecruitsClaim claim = getClaim(level, pos);
        return claim != null && !claim.isUnderSiege;
    }

    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Detonate event) {
        LivingEntity source = event.getExplosion().getIndirectSourceEntity();
        event.getAffectedBlocks().removeIf(pos -> {
            RecruitsClaim claim = getClaim(event.getLevel(), pos);
            // Members may still blow up their own land, e.g. for mining. A creeper's or cannon's explosion has no member.
            return claim != null && !claim.isUnderSiege && !(source instanceof Player && isMember(source, claim));
        });
    }

    @SubscribeEvent
    public void onBucket(FillBucketEvent event) {
        if (!(event.getTarget() instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return;
        Player player = event.getEntity();
        if (player.isCreative() && player.hasPermissions(2)) return;
        // The liquid can end up in the clicked block or in the one next to it.
        for (BlockPos pos : new BlockPos[]{hit.getBlockPos(), hit.getBlockPos().relative(hit.getDirection())}) {
            RecruitsClaim claim = getClaim(event.getLevel(), pos);
            if (claim != null && !isMember(player, claim)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
