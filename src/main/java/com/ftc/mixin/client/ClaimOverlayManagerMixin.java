package com.ftc.mixin.client;

import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.client.gui.overlay.ClaimOverlayManager;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Our notice names the land you enter, so keep Recruits' panel at the top of the screen for sieges only. */
@Mixin(value = ClaimOverlayManager.class, remap = false)
public class ClaimOverlayManagerMixin {
    @Inject(method = "onRenderGameOverlay", at = @At("HEAD"), cancellable = true)
    private void ftc$siegesOnly(RenderGuiOverlayEvent.Post event, CallbackInfo ci) {
        if (ClientManager.currentClaim == null || !ClientManager.currentClaim.isUnderSiege) ci.cancel();
    }
}
