package com.ftc.client;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import xaero.common.XaeroMinimapSession;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;
import xaero.map.WorldMapSession;
import xaero.map.world.MapDimension;

import javax.annotation.Nullable;
import java.util.Objects;

/** Our layer on Xaero's World Map and Minimap. Both use the same colour format but have their own classes. */
public final class XaeroMaps {
    private static final int FILL_OPACITY = 90;
    private static final int BORDER_OPACITY = 215;

    /** The land under the mouse on the world map, set each frame while the map would show a tooltip there. */
    @Nullable
    static Territory hovered;

    /** The line under the minimap that needs an emblem in front of it. */
    @Nullable
    public static Component minimapLine;
    @Nullable
    public static Territory minimapTerritory;

    private XaeroMaps() {}

    static void refresh(ResourceKey<Level> dimension, LongSet regions) {
        WorldMapSession map = WorldMapSession.getCurrentSession();
        if (map != null && map.isUsable() && map.getMapProcessor().getMapWorld() != null) {
            MapDimension mapDimension = map.getMapProcessor().getMapWorld().getDimension(dimension);
            if (mapDimension != null) {
                regions.forEach((long region) -> mapDimension.getHighlightHandler().clearCachedHash(ChunkPos.getX(region), ChunkPos.getZ(region)));
            }
        }
        XaeroMinimapSession minimap = XaeroMinimapSession.getCurrentSession();
        if (minimap != null && minimap.getMinimapProcessor() != null) {
            var handler = minimap.getMinimapProcessor().getMinimapWriter().getDimensionHighlightHandler();
            if (handler != null) handler.requestRefresh();
        }
    }

    /** Fills {@code result} with the colours of the middle, top, right, bottom and left of a chunk. */
    private static int[] colors(int[] result, ResourceKey<Level> dimension, int x, int z) {
        Territory here = ClientTerritories.at(dimension, x, z);
        if (here == null) return null;
        int rgb = here.color();
        int base = (rgb & 255) << 24 | (rgb >> 8 & 255) << 16 | (rgb >> 16 & 255) << 8;
        result[0] = base | FILL_OPACITY;
        result[1] = base | opacity(here, dimension, x, z - 1);
        result[2] = base | opacity(here, dimension, x + 1, z);
        result[3] = base | opacity(here, dimension, x, z + 1);
        result[4] = base | opacity(here, dimension, x - 1, z);
        return result;
    }

    private static int opacity(Territory here, ResourceKey<Level> dimension, int neighbourX, int neighbourZ) {
        Territory neighbour = ClientTerritories.at(dimension, neighbourX, neighbourZ);
        return neighbour != null && neighbour.key().equals(here.key()) ? FILL_OPACITY : BORDER_OPACITY;
    }

    public static final class WorldMapLayer extends xaero.map.highlight.ChunkHighlighter {
        public WorldMapLayer() {
            super(true); // Also show land on parts of the map that aren't explored yet.
        }

        @Override
        public boolean regionHasHighlights(ResourceKey<Level> dimension, int regionX, int regionZ) {
            return ClientTerritories.hasLandInRegion(dimension, regionX, regionZ);
        }

        @Override
        public int calculateRegionHash(ResourceKey<Level> dimension, int regionX, int regionZ) {
            if (!regionHasHighlights(dimension, regionX, regionZ)) return 0;
            int hash = 1;
            // One chunk extra on each side, because neighbours decide where the border lines go.
            for (int x = -1; x <= 32; x++) {
                for (int z = -1; z <= 32; z++) {
                    Territory territory = ClientTerritories.at(dimension, (regionX << 5) + x, (regionZ << 5) + z);
                    hash = hash * 31 + (territory == null ? 0 : Objects.hash(territory.key(), territory.color()));
                }
            }
            return hash;
        }

        @Override
        public boolean chunkIsHighlit(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            return ClientTerritories.at(dimension, chunkX, chunkZ) != null;
        }

        @Override
        protected int[] getColors(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            return colors(resultStore, dimension, chunkX, chunkZ);
        }

        @Override
        public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            return null;
        }

        /** Xaero's tooltip is text only, so note what's hovered and let {@link TerritoryHud} draw it with the emblem. */
        @Override
        public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            hovered = ClientTerritories.at(dimension, chunkX, chunkZ);
            return null;
        }

        @Override
        public void addMinimapBlockHighlightTooltips(java.util.List<Component> list, ResourceKey<Level> dimension, int blockX, int blockZ, int width) {
        }
    }

    public static final class MinimapLayer extends xaero.common.minimap.highlight.ChunkHighlighter {
        public MinimapLayer() {
            super(true);
        }

        @Override
        public boolean regionHasHighlights(ResourceKey<Level> dimension, int regionX, int regionZ) {
            return ClientTerritories.hasLandInRegion(dimension, regionX, regionZ);
        }

        @Override
        public boolean chunkIsHighlit(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            return ClientTerritories.at(dimension, chunkX, chunkZ) != null;
        }

        @Override
        protected int[] getColors(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
            return colors(resultStore, dimension, chunkX, chunkZ);
        }

        @Override
        public void addChunkHighlightTooltips(InfoDisplayCompiler compiler, ResourceKey<Level> dimension, int chunkX, int chunkZ, int width) {
            Territory here = ClientTerritories.at(dimension, chunkX, chunkZ);
            if (here == null) return;
            Component title = here.title();
            if (Emblem.of(here.faction()) != null) {
                // Leaves room for the emblem, which InfoDisplayRendererMixin draws.
                title = Component.literal(" ".repeat(EMBLEM_SPACES)).append(title);
                minimapLine = title;
                minimapTerritory = here;
            }
            compiler.addLine(title);
            Component subtitle = here.subtitle();
            if (subtitle != null && Minecraft.getInstance().font.width(subtitle) <= width) compiler.addLine(subtitle);
        }
    }

    private static final int EMBLEM_SPACES = 2;
}
