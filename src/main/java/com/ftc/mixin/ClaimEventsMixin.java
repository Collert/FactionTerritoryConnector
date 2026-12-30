package com.ftc.mixin;

import com.ftc.Raids;
import com.ftc.Sieges;
import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.world.RecruitsClaim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Defenders slow down sieges (see {@link Sieges}), and claims stay in the overworld.
 * <p>
 * Claims only exist in the overworld, but Recruits never checks the dimension: land claimed there was also protected
 * at the same coordinates in the Nether and the End, and every block broken there loaded an overworld chunk.
 */
@Mixin(value = ClaimEvents.class, remap = false)
public class ClaimEventsMixin {
    @Inject(method = "onBlockBreakEvent", at = @At("HEAD"), cancellable = true)
    private void ftc$break(BlockEvent.BreakEvent event, CallbackInfo ci) {
        if (ftc$elsewhere(event.getLevel())) ci.cancel();
    }

    @Inject(method = "onBlockPlaceEvent", at = @At("HEAD"), cancellable = true)
    private void ftc$place(BlockEvent.EntityPlaceEvent event, CallbackInfo ci) {
        if (ftc$elsewhere(event.getLevel())) ci.cancel();
    }

    @Inject(method = "onExplosion", at = @At("HEAD"), cancellable = true)
    private void ftc$explode(ExplosionEvent event, CallbackInfo ci) {
        if (ftc$elsewhere(event.getLevel())) ci.cancel();
    }

    @Inject(method = "onBlockInteract", at = @At("HEAD"), cancellable = true)
    private void ftc$interact(PlayerInteractEvent.RightClickBlock event, CallbackInfo ci) {
        if (ftc$elsewhere(event.getLevel()) || Raids.opensClaim(event.getLevel(), event.getPos(), event.getEntity())) ci.cancel();
    }

    /** The only place where a siege wears a claim down. */
    @Redirect(method = "tickActiveSieges", at = @At(value = "INVOKE",
            target = "Lcom/talhanation/recruits/world/RecruitsClaim;setHealth(I)V"))
    private void ftc$wearDown(RecruitsClaim claim, int health) {
        int full = claim.getHealth() - health;
        claim.setHealth(claim.getHealth() - Sieges.damage(ClaimEvents.server.overworld(), claim, full));
    }

    private static boolean ftc$elsewhere(LevelAccessor level) {
        return level instanceof Level world && world.dimension() != Level.OVERWORLD;
    }
}
