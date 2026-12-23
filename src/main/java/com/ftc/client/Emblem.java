package com.ftc.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.datafixers.util.Pair;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A faction's banner, drawn flat so it stays readable at any size. Banners are twice as tall as they're wide. */
public final class Emblem {
    private record Layer(ResourceLocation texture, float red, float green, float blue) {}

    private static final Map<CompoundTag, Emblem> cache = new HashMap<>();
    private final List<Layer> layers = new ArrayList<>();

    @Nullable
    public static Emblem of(@Nullable RecruitsFaction faction) {
        if (faction == null || faction.getBanner() == null || faction.getBanner().isEmpty()) return null;
        if (cache.size() > 200) cache.clear();
        Emblem emblem = cache.computeIfAbsent(faction.getBanner(), Emblem::new);
        return emblem.layers.isEmpty() ? null : emblem;
    }

    private Emblem(CompoundTag banner) {
        ItemStack stack = ItemStack.of(banner);
        if (!(stack.getItem() instanceof BannerItem item)) return;
        for (Pair<Holder<BannerPattern>, DyeColor> pattern : BannerBlockEntity.createPatterns(item.getColor(), BannerBlockEntity.getItemPatterns(stack))) {
            float[] color = pattern.getSecond().getTextureDiffuseColors();
            pattern.getFirst().unwrapKey().ifPresent(key -> layers.add(new Layer(
                    BannerPattern.location(key, true).withPath(path -> "textures/" + path + ".png"), color[0], color[1], color[2])));
        }
    }

    public void draw(GuiGraphics graphics, int x, int y, int width, float alpha) {
        int height = width * 2;
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, (int) (alpha * 160) << 24);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (Layer layer : layers) {
            graphics.setColor(layer.red(), layer.green(), layer.blue(), alpha);
            // The front of the flag is the 20x40 pixels at (1, 1) of the 64x64 texture.
            graphics.blit(layer.texture(), x, y, width, height, 1, 1, 20, 40, 64, 64);
        }
        graphics.setColor(1, 1, 1, 1);
    }
}
