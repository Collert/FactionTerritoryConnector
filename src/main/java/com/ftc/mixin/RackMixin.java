package com.ftc.mixin;

import com.ftc.Raids;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.permissions.IPermissions;
import com.minecolonies.core.blocks.BlockMinecoloniesGrave;
import com.minecolonies.core.blocks.BlockMinecoloniesRack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Racks and graves ask for the right to use huts, which raiders don't get, because it also opens the huts' menus.
 * So raiders are let in here only. m_6227_ is Block.use.
 */
@Mixin(value = {BlockMinecoloniesRack.class, BlockMinecoloniesGrave.class}, remap = false)
public abstract class RackMixin {
    @Redirect(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Lcom/minecolonies/api/colony/permissions/IPermissions;hasPermission(Lnet/minecraft/world/entity/player/Player;Lcom/minecolonies/api/colony/permissions/Action;)Z"))
    private boolean ftc$raiders(IPermissions permissions, Player player, Action action,
                                BlockState state, Level level, BlockPos pos, Player user, InteractionHand hand, BlockHitResult hit) {
        return permissions.hasPermission(player, action)
                || Raids.isRaiding(IColonyManager.getInstance().getColonyByPosFromWorld(level, pos), player);
    }
}
