package com.ftc.client;

import com.ftc.City;
import com.ftc.network.Network;
import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;

import javax.annotation.Nullable;
import java.util.ArrayList;

/** The claiming and raiding options in the world map's right-click menu. Drag with the right mouse button to select an area. */
public final class ClaimMenu {
    private static final String KEY = "factionterritoryconnector.menu.";

    private ClaimMenu() {}

    public static void addOptions(ArrayList<RightClickOption> options, IRightClickableElement target, ResourceKey<Level> dimension,
                                  @Nullable MapTileSelection selection, int blockX, int blockZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        City city = ClientTerritories.cityAt(dimension, blockX >> 4, blockZ >> 4);
        String ownFaction = ClientManager.ownFaction == null ? "" : ClientManager.ownFaction.getStringID();
        if (city != null && mc.player.level().dimension() == dimension && !city.owner().equals(mc.player.getUUID())
                && (city.factionId().isEmpty() || !city.factionId().equals(ownFaction))) {
            add(options, target, "raid", new Network.RaidRequest(city.key()), city.name());
        }
        if (dimension != Level.OVERWORLD || mc.player.level().dimension() != Level.OVERWORLD) return;
        RecruitsFaction faction = ClientManager.ownFaction;
        if (faction == null) {
            add(options, target, "no_faction", null);
            return;
        }
        if (!mc.player.getUUID().equals(faction.getTeamLeaderUUID())) {
            add(options, target, "not_leader", null);
            return;
        }
        int left = selection == null ? blockX >> 4 : selection.getLeft();
        int right = selection == null ? blockX >> 4 : selection.getRight();
        int top = selection == null ? blockZ >> 4 : selection.getTop();
        int bottom = selection == null ? blockZ >> 4 : selection.getBottom();

        int free = 0, mine = 0;
        // An area this big can't be claimed anyway, so don't count forever.
        for (int x = left; x <= Math.min(right, left + 128); x++) {
            for (int z = top; z <= Math.min(bottom, top + 128); z++) {
                Territory here = ClientTerritories.at(dimension, x, z);
                if (here == null) free++;
                else if (here.cityName() == null && here.factionId().equals(faction.getStringID())) mine++;
            }
        }
        if (free > 0) {
            add(options, target, free == 1 ? "claim_one" : "claim", new Network.ClaimRequest(true, left, top, right, bottom),
                    free, free * ClientManager.configValueChunkCost, ClientManager.currencyItemStack.getHoverName());
        }
        if (mine > 0) {
            add(options, target, mine == 1 ? "give_up_one" : "give_up", new Network.ClaimRequest(false, left, top, right, bottom), mine);
        }
    }

    private static void add(ArrayList<RightClickOption> options, IRightClickableElement target, String key,
                            @Nullable Object request, Object... args) {
        options.add(new RightClickOption(KEY + key, options.size(), target) {
            @Override
            public void onAction(Screen screen) {
                if (request != null) Network.sendToServer(request);
            }
        }.setNameFormatArgs(args).setActive(request != null));
    }
}
