package com.ftc.mixin;

import com.ftc.ClaimProtection;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create drills and saws that stand still. They break the block in front of them without asking anyone. */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity",
        "com.simibubi.create.content.kinetics.saw.SawBlockEntity"
}, remap = false)
public abstract class MachineMixin {
    @Inject(method = "onBlockBroken", at = @At("HEAD"), cancellable = true)
    private void ftc$protectClaims(BlockState broken, CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        BlockState state = self.getBlockState();
        if (self.getLevel() == null || !state.hasProperty(BlockStateProperties.FACING)) return;
        if (ClaimProtection.isProtectedFromMachine(self.getLevel(),
                self.getBlockPos().relative(state.getValue(BlockStateProperties.FACING)), self.getBlockPos())) ci.cancel();
    }
}
