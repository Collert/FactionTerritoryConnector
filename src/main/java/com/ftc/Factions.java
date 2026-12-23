package com.ftc;

import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import javax.annotation.Nullable;

/** Server-side faction lookups. Recruits stores a faction's members as a scoreboard team with the same id. */
public final class Factions {
    private Factions() {}

    @Nullable
    public static RecruitsFaction of(ServerPlayer player) {
        return ofPlayerName(player.server, player.getScoreboardName());
    }

    /** Works for offline players too, because teams are stored by player name. */
    @Nullable
    public static RecruitsFaction ofPlayerName(MinecraftServer server, @Nullable String name) {
        if (name == null || FactionEvents.recruitsFactionManager == null) return null;
        PlayerTeam team = server.getScoreboard().getPlayersTeam(name);
        return team == null ? null : FactionEvents.recruitsFactionManager.getFactionByStringID(team.getName());
    }

    public static boolean isLeader(ServerPlayer player, @Nullable RecruitsFaction faction) {
        return faction != null && player.getUUID().equals(faction.getTeamLeaderUUID());
    }

    /** The faction that owns a claim. The copy stored inside the claim can be out of date, so look up the live one. */
    @Nullable
    public static RecruitsFaction ownerOf(RecruitsClaim claim) {
        RecruitsFaction stored = claim.getOwnerFaction();
        if (stored == null || FactionEvents.recruitsFactionManager == null) return stored;
        RecruitsFaction live = FactionEvents.recruitsFactionManager.getFactionByStringID(stored.getStringID());
        return live != null ? live : stored;
    }

    public static boolean isSame(@Nullable RecruitsFaction a, @Nullable RecruitsFaction b) {
        return a != null && b != null && a.getStringID() != null && a.getStringID().equals(b.getStringID());
    }
}
