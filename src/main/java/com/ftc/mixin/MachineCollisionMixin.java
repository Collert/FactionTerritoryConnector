package com.ftc.mixin;

import com.ftc.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A machine moves into whatever its drills could break, so while it checks its path, protected blocks count as solid. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
public abstract class MachineCollisionMixin {
    @Inject(method = "isCollidingWithWorld", at = @At("HEAD"))
    private static void ftc$start(Level level, @Coerce Object contraption, BlockPos at, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide()) ClaimProtection.movingFrom = ClaimProtection.assembledAt(contraption);
    }

    @Inject(method = "isCollidingWithWorld", at = @At("RETURN"))
    private static void ftc$end(Level level, @Coerce Object contraption, BlockPos at, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide()) ClaimProtection.movingFrom = null;
    }
}
