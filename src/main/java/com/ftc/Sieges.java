package com.ftc;

import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.util.ClaimUtil;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsDiplomacyManager.DiplomacyStatus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Makes defenders slow down a siege. Recruits takes the same amount off a besieged claim every 2.5 seconds, no matter who
 * defends it. Here that amount is multiplied by the attackers' share of all fighters on the land, so equal armies make
 * the capture take twice as long and three defenders per attacker four times as long.
 */
public final class Sieges {
    /** Health is a whole number, so what was rounded off is kept here for the next time. Server thread only. */
    private static final Map<RecruitsClaim, Double> LEFT_OVER = new WeakHashMap<>();

    private Sieges() {}

    /** How much health the claim loses now, instead of {@code full}. */
    public static int damage(Level level, RecruitsClaim claim, int full) {
        int attackers = 0, defenders = 0;
        String owner = claim.getOwnerFactionStringID();
        for (LivingEntity entity : ClaimUtil.getLivingEntitiesInClaim(level, claim, LivingEntity::isAlive)) {
            // Recruits puts a claimed village's villagers in the owner's faction, but they don't fight. City citizens have
            // no Recruits faction, so they don't count either.
            if (entity.getTeam() == null || entity instanceof AbstractVillager) continue;
            String team = entity.getTeam().getName();
            if (FactionEvents.recruitsFactionManager.getFactionByStringID(team) == null) continue;
            DiplomacyStatus relation = FactionEvents.recruitsDiplomacyManager.getRelation(team, owner);
            if (team.equals(owner) || relation == DiplomacyStatus.ALLY) defenders++;
            else if (relation == DiplomacyStatus.ENEMY) attackers++;
        }
        if (attackers == 0 || defenders == 0) return full;
        double exact = LEFT_OVER.getOrDefault(claim, 0.0) + full * (double) attackers / (attackers + defenders);
        int whole = (int) exact;
        LEFT_OVER.put(claim, exact - whole);
        return whole;
    }
}
