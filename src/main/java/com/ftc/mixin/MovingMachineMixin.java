package com.ftc.mixin;

import com.ftc.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** Create machines on trains, carts, bearings and pistons. A deployer isn't here, because it acts as its owner. */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour",
        "com.simibubi.create.content.kinetics.saw.SawMovementBehaviour",
        "com.simibubi.create.content.contraptions.actors.plough.PloughMovementBehaviour",
        "com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour",
        "com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour"
}, remap = false)
public abstract class MovingMachineMixin {
    @Unique
    private static Field ftc$world, ftc$contraption;

    @Inject(method = "visitNewPosition", at = @At("HEAD"), cancellable = true)
    private void ftc$protectClaims(@Coerce Object context, BlockPos pos, CallbackInfo ci) {
        try {
            if (ftc$contraption == null) {
                ftc$world = context.getClass().getField("world");
                ftc$contraption = context.getClass().getField("contraption");
            }
            BlockPos home = ClaimProtection.assembledAt(ftc$contraption.get(context));
            if (home != null && ClaimProtection.isProtectedFromMachine((Level) ftc$world.get(context), pos, home)) ci.cancel();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Create changed how its moving machines work", e);
        }
    }
}
