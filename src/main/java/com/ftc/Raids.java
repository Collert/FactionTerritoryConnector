package com.ftc;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.permissions.ColonyPlayer;
import com.minecolonies.api.colony.permissions.IPermissions;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsDiplomacyManager.DiplomacyStatus;
import com.talhanation.recruits.world.RecruitsFaction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Players raiding another faction's city. A raid only lives in memory: MineColonies' saved permissions are never touched,
 * its permission check is answered differently while a raid runs (see {@link com.ftc.mixin.PermissionsMixin}).
 * So a crash or restart always ends a raid and closes the city. Only the city's rest time is saved ({@link RaidRecords}).
 */
public class Raids {
    private static final String KEY = "factionterritoryconnector.raid.";
    /**
     * What raiders may do in the city. Not here, so still refused: breaking, placing, buckets, huts and their menus, and
     * everything that changes the city. GUARDS_ATTACK means the guards attack them.
     */
    private static final Set<Action> ALLOWED = EnumSet.of(Action.ACCESS_TOGGLEABLES, Action.RIGHTCLICK_BLOCK,
            Action.OPEN_CONTAINER, Action.RIGHTCLICK_ENTITY, Action.PICKUP_ITEM, Action.TOSS_ITEM, Action.THROW_POTION,
            Action.SHOOT_ARROW, Action.ATTACK_ENTITY, Action.ATTACK_CITIZEN, Action.HURT_CITIZEN, Action.HURT_VISITOR,
            Action.GUARDS_ATTACK);

    private static final Map<City.Key, Raid> RAIDS = new HashMap<>();
    /** When each faction may start another raid. */
    private static final Map<String, Long> ATTACKERS_REST = new HashMap<>();
    private int ticks = 0;

    private static final class Raid {
        final City.Key city;
        final String attackers, attackersName, defenders;
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        /** Raiders who died. They don't get back in. */
        final Set<UUID> out = new HashSet<>();
        /** Everyone raiding right now. Real players only, so a machine acting in a player's name isn't in it. */
        Set<ServerPlayer> raiders = Set.of();
        int warning = Config.RAID_WARNING.get(), left = Config.RAID_MINUTES.get() * 60, empty = 0;
        int killed = 0, mostKilled = 0;

        Raid(City.Key city, RecruitsFaction attackers, String defenders) {
            this.city = city;
            this.attackers = attackers.getStringID();
            this.attackersName = attackers.getTeamDisplayName();
            this.defenders = defenders;
        }

        boolean isOpen() {
            return warning <= 0;
        }
    }

    // ---- What the mixins ask ----

    /** The raid on this city, once its warning time is over. */
    @Nullable
    private static Raid openRaid(@Nullable IColony colony) {
        if (RAIDS.isEmpty() || colony == null) return null;
        Raid raid = RAIDS.get(new City.Key(colony.getDimension(), colony.getID()));
        return raid != null && raid.isOpen() ? raid : null;
    }

    public static boolean allows(IColony colony, Player player, Action action) {
        return ALLOWED.contains(action) && isRaiding(colony, player);
    }

    public static boolean isRaiding(@Nullable IColony colony, Player player) {
        Raid raid = openRaid(colony);
        return raid != null && player instanceof ServerPlayer && raid.raiders.contains(player);
    }

    /** True if Recruits' land protection has to let this player open things here. Only on the raided side's own land. */
    public static boolean opensClaim(Level level, BlockPos pos, Player player) {
        if (RAIDS.isEmpty() || !(level instanceof ServerLevel world)) return false;
        IColony colony = CityTracker.cityAt(world, new ChunkPos(pos));
        if (!isRaiding(colony, player)) return false;
        RecruitsClaim claim = ClaimEvents.recruitsClaimManager.getClaim(new ChunkPos(pos));
        return claim != null && openRaid(colony).defenders.equals(claim.getOwnerFactionStringID());
    }

    /** True if this is a soldier of the faction that's raiding the city. */
    public static boolean isRaidingSoldier(@Nullable IColony colony, Entity entity) {
        Raid raid = openRaid(colony);
        return raid != null && entity instanceof AbstractRecruitEntity && entity.getTeam() != null
                && raid.attackers.equals(entity.getTeam().getName());
    }

    /** Whether this attacker can hurt a citizen, or null to let MineColonies decide. It makes citizens immune to players in any raid. */
    @Nullable
    public static Boolean canHurt(AbstractEntityCitizen citizen, @Nullable Entity attacker) {
        IColony colony = citizen.getCitizenColonyHandler().getColonyOrRegister();
        if (colony == null) return null;
        if (attacker instanceof Player player) {
            if (!isRaiding(colony, player)) return null;
        } else {
            // Soldiers and other cities' guards: MineColonies lets them kill citizens at any time. In a city, only a raid does.
            IColony theirs = attacker instanceof AbstractEntityCitizen other ? other.getCitizenColonyHandler().getColonyOrRegister() : null;
            boolean soldier = attacker instanceof AbstractRecruitEntity recruit && (recruit.isOwned() || recruit.getTeam() != null);
            if (!soldier && (theirs == null || theirs.getID() == colony.getID())) return null;
            if (!colony.isCoordInColony(citizen.level(), citizen.blockPosition())) return null;
            Raid raid = openRaid(colony);
            if (raid == null) return false;
            if (soldier ? !isRaidingSoldier(colony, attacker) : !raid.attackers.equals(factionOf(citizen.getServer(), theirs))) return false;
        }
        Raid raid = openRaid(colony);
        return isGuard(citizen.getCitizenData()) || raid.killed < raid.mostKilled;
    }

    public static void onCitizenLost(IColony colony, ICitizenData citizen) {
        Raid raid = openRaid(colony);
        if (raid == null || isGuard(citizen)) return;
        raid.killed++;
        MinecraftServer server = colony.getWorld().getServer();
        RaidRecords.get(server).killed(raid.city, raid.killed);
        if (raid.killed == raid.mostKilled) tell(raid.raiders, ChatFormatting.YELLOW, "most_killed");
    }

    private static boolean isGuard(@Nullable ICitizenData citizen) {
        return citizen != null && citizen.getJob() instanceof AbstractJobGuard;
    }

    // ---- Starting ----

    /** A player chose "Raid" on the map. Everything is checked here, the map only offers it. */
    public static void request(ServerPlayer player, City.Key key) {
        IColony colony = key.dimension() == player.level().dimension()
                ? IColonyManager.getInstance().getColonyByDimension(key.id(), key.dimension()) : null;
        if (colony == null || !player.isAlive() || player.isSpectator()) return;
        MinecraftServer server = player.server;
        RecruitsFaction faction = Factions.of(player);
        String defenders = factionOf(server, colony);
        if (!Config.RAIDS_ENABLED.get()) {
            refuse(player, "disabled");
            return;
        }
        if (faction == null) {
            refuse(player, "no_faction");
            return;
        }
        String attackers = faction.getStringID();
        if (attackers.equals(defenders) || isMember(colony, player)) {
            refuse(player, "own_city");
            return;
        }
        DiplomacyStatus relation = FactionEvents.recruitsDiplomacyManager.getRelation(attackers, defenders);
        if (!defenders.isEmpty() && (relation == DiplomacyStatus.ALLY || Config.RAID_NEEDS_ENEMY.get() && relation != DiplomacyStatus.ENEMY)) {
            refuse(player, "not_enemy");
            return;
        }
        if (RAIDS.containsKey(key) || RAIDS.values().stream().anyMatch(raid -> raid.attackers.equals(attackers))) {
            refuse(player, "already");
            return;
        }
        if (colony.getCitizenManager().getCurrentCitizenCount() < Config.RAID_MIN_CITIZENS.get() || colony.getDay() < Config.RAID_MIN_DAYS.get()) {
            refuse(player, "too_small", Config.RAID_MIN_CITIZENS.get(), Config.RAID_MIN_DAYS.get());
            return;
        }
        long now = System.currentTimeMillis();
        long cityRest = RaidRecords.get(server).restsUntil(key) - now, ownRest = ATTACKERS_REST.getOrDefault(attackers, 0L) - now;
        if (cityRest > 0) {
            refuse(player, "city_rests", cityRest / 3_600_000 + 1);
            return;
        }
        if (ownRest > 0) {
            refuse(player, "you_rest", ownRest / 60_000 + 1);
            return;
        }
        if (!isNear(player, colony)) {
            refuse(player, "too_far", Config.RAID_DISTANCE.get());
            return;
        }
        Raid raid = new Raid(key, faction, defenders);
        raid.raiders = findRaiders(player.serverLevel(), raid);
        if (countNear(raid, colony) < Config.RAID_MIN_RAIDERS.get()) {
            refuse(player, "too_few", Config.RAID_MIN_RAIDERS.get());
            return;
        }
        List<ServerPlayer> defending = findDefenders(server, colony, raid);
        if (defending.isEmpty() && !isAbandoned(server, colony)) {
            int days = Config.RAID_ABSENT_DAYS.get();
            refuse(player, days < 0 ? "nobody_home" : "nobody_home_days", days);
            return;
        }

        ATTACKERS_REST.put(attackers, now + Config.RAID_ATTACKER_REST.get() * 60_000L);
        RAIDS.put(key, raid);
        tell(raid.raiders, ChatFormatting.YELLOW, "warning_raiders", colony.getName(), raid.warning);
        tell(defending, ChatFormatting.RED, "warning", raid.attackersName, colony.getName(), raid.warning);
        for (ServerPlayer defender : defending) {
            defender.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(KEY + "subtitle", raid.attackersName)));
            defender.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(KEY + "title", colony.getName()).withStyle(ChatFormatting.RED)));
        }
        horn(raid.raiders);
        horn(defending);
        // No warning time set: open at once.
        if (raid.isOpen()) open(server, raid, colony);
    }

    private static void open(MinecraftServer server, Raid raid, IColony colony) {
        long citizens = colony.getCitizenManager().getCitizens().stream().filter(citizen -> !isGuard(citizen)).count();
        raid.mostKilled = (int) Math.ceil(citizens * Config.RAID_MOST_KILLED.get() / 100.0);
        raid.bar.setColor(BossEvent.BossBarColor.RED);
        UUID owner = colony.getPermissions().getOwner();
        // Saved now, so a crash during the raid still leaves the city its rest.
        RaidRecords.get(server).raided(raid.city, System.currentTimeMillis() + Config.RAID_CITY_REST.get() * 3_600_000L,
                raid.attackersName, server.getPlayerList().getPlayer(owner) == null ? owner : null);
        server.overworld().getDataStorage().save();
        List<ServerPlayer> defending = findDefenders(server, colony, raid);
        tell(raid.raiders, ChatFormatting.RED, "open", colony.getName());
        tell(defending, ChatFormatting.RED, "open", colony.getName());
        horn(raid.raiders);
        horn(defending);
    }

    // ---- While it runs ----

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RAIDS.isEmpty() || ++ticks < 20) return;
        ticks = 0;
        for (Raid raid : new ArrayList<>(RAIDS.values())) everySecond(event.getServer(), raid);
    }

    private static void everySecond(MinecraftServer server, Raid raid) {
        ServerLevel level = server.getLevel(raid.city.dimension());
        IColony colony = level == null ? null : IColonyManager.getInstance().getColonyByDimension(raid.city.id(), raid.city.dimension());
        if (colony == null || colony.getWorld() == null) {
            RAIDS.remove(raid.city);
            raid.bar.removeAllPlayers();
            return;
        }
        raid.raiders = findRaiders(level, raid);
        List<ServerPlayer> defending = findDefenders(server, colony, raid);
        // MineColonies' own "raiders are passing" state. Citizens run home. It isn't saved and stops by itself after 20 seconds.
        colony.getRaiderManager().setPassThroughRaid();

        int near = countNear(raid, colony);
        if (!raid.isOpen()) {
            if (--raid.warning == 0) {
                if (near < Config.RAID_MIN_RAIDERS.get()) {
                    end(raid, colony, defending, "called_off");
                    return;
                }
                open(server, raid, colony);
            }
        } else {
            raid.left--;
            raid.empty = near == 0 ? raid.empty + 1 : 0;
            if (raid.left <= 0 || raid.empty >= Config.RAID_EMPTY_SECONDS.get()) {
                end(raid, colony, defending, raid.left <= 0 ? "time_up" : "driven_off");
                return;
            }
        }
        updateBar(raid, colony, defending);
    }

    private static void updateBar(Raid raid, IColony colony, List<ServerPlayer> defending) {
        int seconds = raid.isOpen() ? raid.left : raid.warning;
        int all = raid.isOpen() ? Config.RAID_MINUTES.get() * 60 : Config.RAID_WARNING.get();
        raid.bar.setName(Component.translatable(KEY + (raid.isOpen() ? "bar" : "bar_warning"), raid.attackersName, colony.getName(),
                String.format("%d:%02d", seconds / 60, seconds % 60)));
        raid.bar.setProgress(Math.min(1, seconds / (float) Math.max(1, all)));
        Set<ServerPlayer> watching = new HashSet<>(raid.raiders);
        watching.addAll(defending);
        for (ServerPlayer player : new ArrayList<>(raid.bar.getPlayers())) if (!watching.contains(player)) raid.bar.removePlayer(player);
        watching.forEach(raid.bar::addPlayer);
    }

    private static void end(Raid raid, IColony colony, List<ServerPlayer> defending, String how) {
        RAIDS.remove(raid.city);
        raid.bar.removeAllPlayers();
        // Otherwise a chest that's still open could be emptied after the raid.
        raid.raiders.forEach(ServerPlayer::closeContainer);
        for (Collection<ServerPlayer> side : List.of(raid.raiders, defending)) {
            tell(side, ChatFormatting.YELLOW, how, colony.getName(), raid.killed);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (Raid raid : RAIDS.values()) {
            if (!raid.isOpen() || !raid.raiders.contains(player)) continue;
            raid.out.add(player.getUUID());
            raid.raiders = new HashSet<>(raid.raiders);
            raid.raiders.remove(player);
            tell(List.of(player), ChatFormatting.RED, "you_died");
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        RaidRecords records = RaidRecords.get(player.server);
        records.seen(player.getUUID());
        records.takeNews(player.getUUID()).forEach((city, news) -> {
            IColony colony = IColonyManager.getInstance().getColonyByDimension(city.id(), city.dimension());
            if (colony != null) tell(List.of(player), ChatFormatting.RED, "while_away", news.attackers(), colony.getName(), news.killed());
        });
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) RaidRecords.get(player.server).seen(player.getUUID());
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        RAIDS.clear();
        ATTACKERS_REST.clear();
    }

    // ---- Who's who ----

    private static Set<ServerPlayer> findRaiders(ServerLevel level, Raid raid) {
        Set<ServerPlayer> result = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            RecruitsFaction faction = Factions.of(player);
            if (faction != null && raid.attackers.equals(faction.getStringID()) && player.isAlive() && !player.isSpectator()
                    && !raid.out.contains(player.getUUID())) result.add(player);
        }
        return result;
    }

    private static List<ServerPlayer> findDefenders(MinecraftServer server, IColony colony, Raid raid) {
        List<ServerPlayer> result = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            RecruitsFaction faction = Factions.of(player);
            String id = faction == null ? "" : faction.getStringID();
            if (!id.equals(raid.attackers) && (isMember(colony, player) || !id.isEmpty() && id.equals(raid.defenders))) result.add(player);
        }
        return result;
    }

    private static boolean isMember(IColony colony, ServerPlayer player) {
        ColonyPlayer member = colony.getPermissions().getPlayers().get(player.getUUID());
        return member != null && isMember(member);
    }

    /** Owner, officers, friends and custom ranks, but not neutral or hostile ones. */
    private static boolean isMember(ColonyPlayer player) {
        return !player.getRank().isHostile() && player.getRank().getId() != IPermissions.NEUTRAL_RANK_ID;
    }

    /** True if everyone from the city has been offline for so long that it may be raided without them. */
    private static boolean isAbandoned(MinecraftServer server, IColony colony) {
        int days = Config.RAID_ABSENT_DAYS.get();
        if (days < 0) return false;
        RaidRecords records = RaidRecords.get(server);
        long since = System.currentTimeMillis() - days * 86_400_000L;
        return colony.getPermissions().getPlayers().values().stream().filter(Raids::isMember).allMatch(member -> records.lastSeen(member.getID()) <= since);
    }

    /** The faction of the city's owner, or an empty string. */
    private static String factionOf(MinecraftServer server, IColony colony) {
        RecruitsFaction faction = Factions.ofPlayerName(server, colony.getPermissions().getOwnerName());
        return faction == null ? "" : faction.getStringID();
    }

    private static int countNear(Raid raid, IColony colony) {
        return (int) raid.raiders.stream().filter(raider -> isNear(raider, colony)).count();
    }

    private static boolean isNear(ServerPlayer player, IColony colony) {
        int reach = Config.RAID_DISTANCE.get();
        ChunkPos here = player.chunkPosition();
        for (int x = here.x - reach; x <= here.x + reach; x++) {
            for (int z = here.z - reach; z <= here.z + reach; z++) {
                IColony there = CityTracker.cityAt(player.serverLevel(), new ChunkPos(x, z));
                if (there != null && there.getID() == colony.getID()) return true;
            }
        }
        return false;
    }

    private static void horn(Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) player.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1, 1);
    }

    private static void tell(Collection<ServerPlayer> players, ChatFormatting color, String key, Object... args) {
        for (ServerPlayer player : players) player.sendSystemMessage(Component.translatable(KEY + key, args).withStyle(color));
    }

    private static void refuse(ServerPlayer player, String reason, Object... args) {
        tell(List.of(player), ChatFormatting.RED, reason, args);
    }
}
