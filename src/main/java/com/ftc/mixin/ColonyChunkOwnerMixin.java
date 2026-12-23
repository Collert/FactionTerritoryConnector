package com.ftc.mixin;

import com.ftc.CityTracker;
import com.minecolonies.api.colony.IColonyTagCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every change of a chunk's colony goes through these methods. */
@Mixin(value = IColonyTagCapability.Impl.class, remap = false)
public abstract class ColonyChunkOwnerMixin {
    @Shadow
    public abstract int getOwningColony();

    @Inject(method = {"addColony", "removeColony", "setOwningColony"}, at = @At("RETURN"))
    private void ftc$onColony(int id, LevelChunk chunk, CallbackInfo ci) {
        CityTracker.onOwnerChanged(chunk, getOwningColony());
    }

    @Inject(method = {"addBuildingClaim", "removeBuildingClaim"}, at = @At("RETURN"))
    private void ftc$onBuilding(int id, BlockPos pos, LevelChunk chunk, CallbackInfo ci) {
        CityTracker.onOwnerChanged(chunk, getOwningColony());
    }

    @Inject(method = "reset", at = @At("RETURN"))
    private void ftc$onReset(LevelChunk chunk, CallbackInfo ci) {
        CityTracker.onOwnerChanged(chunk, getOwningColony());
    }
}
