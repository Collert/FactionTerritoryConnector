package com.ftc.mixin;

import com.ftc.Raids;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Who can hurt citizens, and how many can die in a raid. */
@Mixin(value = EntityCitizen.class, remap = false)
public abstract class EntityCitizenMixin {
    @Inject(method = "checkIfValidDamageSource", at = @At("HEAD"), cancellable = true)
    private void ftc$raids(DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        EntityCitizen self = (EntityCitizen) (Object) this;
        if (self.level().isClientSide()) return;
        Boolean answer = Raids.canHurt(self, source.getEntity());
        if (answer != null) cir.setReturnValue(answer);
    }
}
