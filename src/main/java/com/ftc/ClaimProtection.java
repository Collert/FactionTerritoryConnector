package com.ftc;

import com.talhanation.recruits.ClaimEvents;
import com.minecolonies.api.colony.IColony;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
import java.lang.reflect.Field;

/**
 * Closes the gaps in Recruits' land protection. Recruits stops outsiders from breaking and placing blocks by hand,
 * even during a siege. This adds:
 * - explosions and cannon shots only damage claimed land while it's under siege
 * - outsiders can't use buckets there
 * - Create machines can't dig, harvest or cut there, unless they come from land of the same faction
 * MineColonies protects cities from players, but not from machines and cannons, so those two rules cover cities as well.
 */
public class ClaimProtection {
    /** Where the machine that's checking its path right now was assembled. Only used on the server's own thread. */
    @Nullable
    public static BlockPos movingFrom;
    private static Field anchor;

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
        if (getCity(level, pos) != null) return true; // Cities can't be besieged.
        RecruitsClaim claim = getClaim(level, pos);
        return claim != null && !claim.isUnderSiege;
    }

    /**
     * True if a machine may not change this block. Machines have no owner we could ask, so what counts is where they
     * stand, or for moving ones where they were assembled.
     */
    public static boolean isProtectedFromMachine(Level level, BlockPos pos, BlockPos home) {
        IColony city = getCity(level, pos);
        if (city != null && city == getCity(level, home)) return false;
        String side = getSide(level, pos, city);
        return side != null && !side.equals(getSide(level, home, getCity(level, home)));
    }

    @Nullable
    private static IColony getCity(Level level, BlockPos pos) {
        return level instanceof ServerLevel world ? CityTracker.cityAt(world, new ChunkPos(pos)) : null;
    }

    /** Whose land this is: a faction, or a city owner without one. Null if it's nobody's. */
    @Nullable
    private static String getSide(Level level, BlockPos pos, @Nullable IColony city) {
        if (city != null) {
            RecruitsFaction faction = Factions.ofPlayerName(level.getServer(), city.getPermissions().getOwnerName());
            return faction != null ? faction.getStringID() : "city owner " + city.getPermissions().getOwner();
        }
        RecruitsClaim claim = getClaim(level, pos);
        return claim == null ? null : claim.getOwnerFactionStringID();
    }

    /** Create isn't on our build path, so this looks the field up by name. */
    @Nullable
    public static BlockPos assembledAt(Object contraption) {
        try {
            if (anchor == null) anchor = Class.forName("com.simibubi.create.content.contraptions.Contraption").getField("anchor");
            return (BlockPos) anchor.get(contraption);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Create changed how its moving machines work", e);
        }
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
