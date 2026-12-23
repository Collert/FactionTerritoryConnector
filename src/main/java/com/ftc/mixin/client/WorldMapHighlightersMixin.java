package com.ftc.mixin.client;

import com.ftc.client.XaeroMaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.highlight.HighlighterRegistry;

/** Adds our layer just before the world map closes its list of layers. */
@Mixin(value = HighlighterRegistry.class, remap = false)
public class WorldMapHighlightersMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void ftc$addLayer(CallbackInfo ci) {
        ((HighlighterRegistry) (Object) this).register(new XaeroMaps.WorldMapLayer());
    }
}
