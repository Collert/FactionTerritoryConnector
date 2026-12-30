package com.ftc.mixin.client;

import com.talhanation.recruits.client.gui.worldmap.WorldMapScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Land is claimed on Xaero's map, so hide those options on Recruits' own map. Its routes and diplomacy still work. */
@Mixin(value = WorldMapScreen.class, remap = false)
public class RecruitsMapScreenMixin {
    @Inject(method = {"canClaimChunk", "canRemoveChunk", "canShowClaimChunkEntry", "canExecuteClaimChunkEntry", "canShowClaimAreaEntry", "canExecuteClaimAreaEntry"}, at = @At("HEAD"), cancellable = true)
    private void ftc$claimOnXaerosMap(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
