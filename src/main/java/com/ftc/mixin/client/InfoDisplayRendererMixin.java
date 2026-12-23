package com.ftc.mixin.client;

import com.ftc.client.Emblem;
import com.ftc.client.XaeroMaps;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.misc.Misc;
import xaero.hud.minimap.Minimap;
import xaero.hud.minimap.info.render.InfoDisplayRenderer;
import xaero.hud.minimap.module.MinimapSession;

/** Draws the faction's emblem in front of the territory name under the minimap. */
@Mixin(value = InfoDisplayRenderer.class, remap = false)
public class InfoDisplayRendererMixin {
    @Unique
    private int ftc$x, ftc$y;
    @Unique
    private boolean ftc$found;

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lxaero/common/misc/Misc;drawNormalText(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/network/chat/Component;FFIZLnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V"))
    private void ftc$drawLine(PoseStack pose, Component line, float x, float y, int color, boolean shadow, MultiBufferSource.BufferSource buffers) {
        Misc.drawNormalText(pose, line, x, y, color, shadow, buffers);
        if (line == XaeroMaps.minimapLine) {
            ftc$x = (int) x;
            ftc$y = (int) y;
            ftc$found = true;
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void ftc$drawEmblem(GuiGraphics graphics, MinimapSession session, Minimap minimap, int height, int size, BlockPos pos,
                                int scaledX, int scaledY, float mapScale, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
        if (!ftc$found) return;
        ftc$found = false;
        Emblem emblem = XaeroMaps.minimapTerritory == null ? null : Emblem.of(XaeroMaps.minimapTerritory.faction());
        if (emblem != null) emblem.draw(graphics, ftc$x, ftc$y - 1, 5, 1);
    }
}
