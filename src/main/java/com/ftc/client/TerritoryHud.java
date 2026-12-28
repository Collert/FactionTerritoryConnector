package com.ftc.client;

import com.ftc.FactionTerritoryConnector;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import xaero.map.gui.GuiMap;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The notice above the hotbar when you enter a territory, and the tooltip when you hover over one on the world map. */
@Mod.EventBusSubscriber(modid = FactionTerritoryConnector.MOD_ID, value = Dist.CLIENT)
public final class TerritoryHud {
    private static final int NOTICE_TICKS = 80;
    private static final int FADE_TICKS = 10;

    @Nullable
    private static Territory current;
    @Nullable
    private static Territory notice;
    private static int noticeTicks = 0;

    private TerritoryHud() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            current = null;
            notice = null;
            return;
        }
        if (noticeTicks > 0) noticeTicks--;
        ChunkPos pos = mc.player.chunkPosition();
        Territory here = ClientTerritories.at(mc.level.dimension(), pos.x, pos.z);
        if (here != null && (current == null || !here.key().equals(current.key()))) {
            notice = here;
            noticeTicks = NOTICE_TICKS;
        }
        current = here;
    }

    private static void renderNotice(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        if (notice == null || noticeTicks <= 0 || Minecraft.getInstance().options.hideGui) return;
        float left = noticeTicks - partialTick;
        float alpha = Mth.clamp(Math.min(left, NOTICE_TICKS - left) / FADE_TICKS, 0, 1);
        if (alpha < 0.05F) return; // Minecraft draws nearly invisible text as fully visible.
        drawBox(graphics, notice, screenWidth / 2, screenHeight - 92, alpha); // Clear of the armour and air bars.
    }

    /** Draws centred on {@code centerX}, ending at {@code bottom}. */
    private static void drawBox(GuiGraphics graphics, Territory territory, int centerX, int bottom, float alpha) {
        Font font = Minecraft.getInstance().font;
        List<Component> lines = lines(territory);
        Emblem emblem = Emblem.of(territory.faction());
        int emblemWidth = emblem == null ? 0 : 16;
        int width = textWidth(font, lines) + emblemWidth;
        int height = Math.max(lines.size() * 10, emblem == null ? 0 : 22);
        int x = centerX - width / 2, y = bottom - height;
        int textAlpha = (int) (alpha * 255) << 24;
        graphics.fill(x - 4, y - 3, x + width + 4, y + height + 3, (int) (alpha * 110) << 24);
        graphics.fill(x - 4, y + height + 3, x + width + 4, y + height + 4, textAlpha | territory.color());
        if (emblem != null) emblem.draw(graphics, x, y, 11, alpha);
        drawLines(graphics, font, lines, x + emblemWidth, y + (height - lines.size() * 10) / 2 + 1, textAlpha);
    }

    /** Runs after the whole map screen has been drawn. */
    @SubscribeEvent
    public static void onScreenRendered(ScreenEvent.Render.Post event) {
        if (!GuiMap.class.isInstance(event.getScreen())) return;
        Territory territory = XaeroMaps.hovered;
        XaeroMaps.hovered = null;
        if (territory == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        List<Component> lines = lines(territory);
        Emblem emblem = Emblem.of(territory.faction());
        int emblemWidth = emblem == null ? 0 : 20;
        int width = textWidth(font, lines) + emblemWidth;
        int height = Math.max(lines.size() * 10, emblem == null ? 0 : 30);
        int x = event.getMouseX() + 12, y = event.getMouseY() - 12;
        if (x + width + 6 > event.getScreen().width) x = event.getMouseX() - 16 - width;
        y = Mth.clamp(y, 6, event.getScreen().height - height - 6);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        TooltipRenderUtil.renderTooltipBackground(graphics, x, y, width, height, 0);
        graphics.flush();
        if (emblem != null) emblem.draw(graphics, x, y, 15, 1);
        drawLines(graphics, font, lines, x + emblemWidth, y + (height - lines.size() * 10) / 2 + 1, 0xFF000000);
        graphics.flush();
        graphics.pose().popPose();
    }

    private static List<Component> lines(Territory territory) {
        List<Component> lines = new ArrayList<>();
        lines.add(territory.title());
        if (territory.owner() != null) lines.add(territory.owner().copy().withStyle(ChatFormatting.GRAY));
        if (territory.subtitle() != null) lines.add(territory.subtitle().copy().withStyle(ChatFormatting.GRAY));
        if (territory.besieged()) lines.add(Component.translatable("factionterritoryconnector.besieged").withStyle(ChatFormatting.RED));
        return lines;
    }

    private static int textWidth(Font font, List<Component> lines) {
        return lines.stream().mapToInt(font::width).max().orElse(0);
    }

    private static void drawLines(GuiGraphics graphics, Font font, List<Component> lines, int x, int y, int alpha) {
        for (Component line : lines) {
            graphics.drawString(font, line, x, y, alpha | 0xFFFFFF);
            y += 10;
        }
    }

    @Mod.EventBusSubscriber(modid = FactionTerritoryConnector.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "territory_notice", TerritoryHud::renderNotice);
        }
    }
}
