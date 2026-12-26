package com.ftc.mixin;

import com.ftc.Raids;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.colony.Colony;
import com.minecolonies.core.colony.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Raiders get a few extra rights while their raid runs. Nothing is written into the city's own permissions. */
@Mixin(value = Permissions.class, remap = false)
public abstract class PermissionsMixin {
    @Shadow
    @Final
    private Colony colony;

    @Inject(method = "hasPermission(Lnet/minecraft/world/entity/player/Player;Lcom/minecolonies/api/colony/permissions/Action;)Z",
            at = @At("HEAD"), cancellable = true)
    private void ftc$raiders(Player player, Action action, CallbackInfoReturnable<Boolean> cir) {
        if (Raids.allows(colony, player, action)) cir.setReturnValue(true);
    }
}
