package com.ftc.mixin.client;

import com.ftc.client.ClaimMenu;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import xaero.map.gui.GuiMap;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;

import java.util.ArrayList;

/** Adds the claiming options where Xaero would put Open Parties and Claims' ones. */
@Mixin(value = GuiMap.class, remap = false)
public class GuiMapMixin {
    @Shadow
    private MapTileSelection mapTileSelection;
    @Shadow
    private int rightClickX;
    @Shadow
    private int rightClickZ;
    @Shadow
    private ResourceKey<Level> rightClickDim;

    @ModifyVariable(method = "getRightClickOptions", ordinal = 0,
            at = @At(value = "INVOKE", target = "Lxaero/map/mods/SupportMods;pac()Z"))
    private ArrayList<RightClickOption> ftc$addClaimOptions(ArrayList<RightClickOption> options) {
        ClaimMenu.addOptions(options, (IRightClickableElement) this, rightClickDim, mapTileSelection, rightClickX, rightClickZ);
        return options;
    }
}
