package com.ftc.mixin;

import com.ftc.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See {@link MachineCollisionMixin}. */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour",
        "com.simibubi.create.content.kinetics.saw.SawMovementBehaviour",
        "com.simibubi.create.content.contraptions.actors.plough.PloughMovementBehaviour",
        "com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour"
}, remap = false)
public abstract class MachineReachMixin {
    @Inject(method = "canBreak", at = @At("HEAD"), cancellable = true)
    private void ftc$protectClaims(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        BlockPos home = level.isClientSide() ? null : ClaimProtection.movingFrom;
        if (home != null && ClaimProtection.isProtectedFromMachine(level, pos, home)) cir.setReturnValue(false);
    }
}
