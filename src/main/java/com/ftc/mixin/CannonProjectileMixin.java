package com.ftc.mixin;

import com.ftc.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create Big Cannons: shots treat blocks on claimed land as unbreakable unless the land is under siege. */
@Pseudo
@Mixin(targets = {
        "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile",
        "rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile"
}, remap = false)
public abstract class CannonProjectileMixin {
    @Unique
    private BlockPos ftc$hitPos;

    @Inject(method = "calculateBlockPenetration", at = @At("HEAD"))
    private void ftc$rememberHit(@Coerce Object context, BlockState state, BlockHitResult hit, CallbackInfoReturnable<?> cir) {
        ftc$hitPos = hit.getBlockPos();
    }

    // The first boolean in the method is "this block can't be broken".
    @ModifyVariable(method = "calculateBlockPenetration", at = @At("STORE"), ordinal = 0)
    private boolean ftc$protectClaims(boolean unbreakable) {
        return unbreakable || ClaimProtection.isProtectedFromSiegeWeapons(((Entity) (Object) this).level(), ftc$hitPos);
    }
}
