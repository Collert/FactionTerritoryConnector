package com.ftc.mixin;

import com.ftc.Raids;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.Colony;
import com.minecolonies.core.colony.events.raid.RaidManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every citizen's death goes through here, while the citizen still has their job. */
@Mixin(value = RaidManager.class, remap = false)
public abstract class RaidManagerMixin {
    @Shadow
    @Final
    private Colony colony;

    @Inject(method = "onLostCitizen", at = @At("HEAD"))
    private void ftc$count(ICitizenData citizen, CallbackInfo ci) {
        Raids.onCitizenLost(colony, citizen);
    }
}
