package com.ftc.mixin;

import com.ftc.Raids;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** City guards also attack the raiders' soldiers. Raiding players they already attack because of {@link PermissionsMixin}. */
@Mixin(value = AbstractEntityAIGuard.class, remap = false)
public abstract class GuardMixin {
    @Inject(method = "isAttackableTarget", at = @At("HEAD"), cancellable = true)
    private static void ftc$soldiers(AbstractEntityCitizen guard, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (Raids.isRaidingSoldier(guard.getCitizenColonyHandler().getColonyOrRegister(), target)) cir.setReturnValue(true);
    }
}
