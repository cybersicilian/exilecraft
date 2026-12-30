package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The town watch (docs/crime/watch.md, #1427): guards who shadow suspects, stop the wanted, fight outlaws and those who
 * resist, and the cell. Each guard's eye is its {@link GuardWatch}; a stop is a {@link Challenge}; the cell is
 * {@link Jail} in a room {@link Cells} finds. This class starts them and keeps what all guards of a town share: who
 * they hunt and who the jailer called them to.
 */
public final class Watch {
    /** The Diary hint trigger; its subject is a band ({@code suspect}, {@code wanted}, {@code outlaw}) or {@code cell}. */
    public static final String HINT = "exile_commons:watch";
    /** Acts for XP ({@code act_xp/watch.json}). Serving trains per in-game hour served (the act's level). */
    static final ResourceLocation SERVE_TIME = act("serve_time"), BREAK_OUT = act("break_out");
    /** Talking a guard round trains as talking a witness round does ({@code act_xp/talk.json}); level is the severity. */
    static final ResourceLocation TALK_BRIBE = act("talk_bribe"), TALK_THREATEN = act("talk_threaten"),
            TALK_LIE = act("talk_lie");

    /** A town's guards fight someone on sight from {@code from} until {@code until} (game time). */
    private record Hunt(long from, long until) {}

    /** By {@link WatchData#key}(town, character). */
    private static final Map<String, Hunt> HUNTS = new HashMap<>();
    /** By {@link WatchData#key}(town, character): until when the watch knows where they are, sight or not. */
    private static final Map<String, Long> CALLED = new HashMap<>();

    private Watch() {}

    public static void init(IEventBus modBus) {
        TownTopics.register(new WatchTalk());
        Jail.init();
        Inmates.init();
        Law.listen(Watch::changed);
        NeoForge.EVENT_BUS.addListener(Watch::onDeath);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> Challenge.drop(Characters.id(e.getEntity())));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            HUNTS.clear();
            CALLED.clear();
            Challenge.clear();
            Cells.forget();
            Inmates.clear();
        });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(WatchGameTest.class);
            e.register(DungeonGameTest.class);
        });
    }

    // ---- What the town's guards share ------------------------------------------------------------------------------

    /** Guards of {@code town} fight {@code who} on sight from {@code from} for {@link WatchRules#HUNT_TICKS}. */
    static void hunt(UUID town, UUID who, long from) {
        HUNTS.put(WatchData.key(town, who), new Hunt(from, from + WatchRules.HUNT_TICKS));
    }

    /** A guard saw a hunted player: the hunt goes on. */
    static void spotted(UUID town, UUID who, long now) {
        HUNTS.computeIfPresent(WatchData.key(town, who), (k, h) -> new Hunt(h.from, Math.max(h.until, now + WatchRules.HUNT_TICKS)));
    }

    /** Whether {@code town}'s guards fight {@code who} on sight now. */
    static boolean hunted(UUID town, UUID who, long now) {
        Hunt h = HUNTS.get(WatchData.key(town, who));
        return h != null && now >= h.from && now < h.until;
    }

    /** Whether a hunt was called for {@code who}, even one not begun (an outlaw was shouted at). */
    static boolean shouted(UUID town, UUID who, long now) {
        Hunt h = HUNTS.get(WatchData.key(town, who));
        return h != null && now < h.until;
    }

    /** Ends a hunt: the player gave themselves up, paid or served. */
    public static void unhunt(UUID town, UUID who) {
        HUNTS.remove(WatchData.key(town, who));
    }

    /**
     * The town's watch looks away from {@code who} until {@code until} (game time) and drops any hunt for them; an
     * {@code until} already past ends a look-away early. The heat stays. Fencing's Back Room uses it.
     */
    public static void lookAway(ServerLevel level, UUID town, UUID who, long until) {
        unhunt(town, who);
        WatchData.get(level.getServer()).standDown(town, who, until);
    }

    /** The jailer called the watch: its guards know where {@code who} is for {@link WatchRules#CALLED_TICKS}. */
    static void call(UUID town, UUID who, long now) {
        CALLED.put(WatchData.key(town, who), now + WatchRules.CALLED_TICKS);
    }

    static boolean called(UUID town, UUID who, long now) {
        Long until = CALLED.get(WatchData.key(town, who));
        return until != null && now < until;
    }

    /** Whether {@code guard}, of {@code town}, leaves {@code who} be: the watch stood down, or the guard is paid. */
    static boolean looksAway(ServerLevel level, UUID town, UUID guard, UUID who) {
        WatchData data = WatchData.get(level.getServer());
        return data.standingDown(town, who, level.getGameTime()) || LawPerks.hidden(level, town, who)
                || data.onPayroll(guard, who, day(level));
    }

    /** Whether {@code guard} is on {@code who}'s payroll today (Bribery's On the Payroll; Bought reads it). */
    public static boolean paidThisWeek(ServerLevel level, UUID guard, UUID who) {
        return WatchData.get(level.getServer()).paidThisWeek(guard, who, day(level));
    }

    public static boolean onPayroll(ServerLevel level, UUID guard, UUID who) {
        return WatchData.get(level.getServer()).onPayroll(guard, who, day(level));
    }

    /** Whether {@code who} paid any guard of {@code town} within the payroll's days (Bribery's Wave Through). */
    public static boolean paidGuard(ServerLevel level, SettlementData.Town town, UUID who) {
        return WatchData.get(level.getServer()).paidGuardOf(town, who, day(level));
    }

    /**
     * Doing Time's Cellmate: what the prisoner in the next cell has heard, for a prisoner of the town at the given
     * place. Exile Legends fills it with the realm's rumours; with nothing to tell, empty.
     */
    public static volatile java.util.function.BiFunction<ServerPlayer, net.minecraft.core.BlockPos, Optional<net.minecraft.network.chat.Component>>
            cellmate = (p, town) -> Optional.empty();

    /** The day for the payroll: the overworld's day count. */
    static long day(ServerLevel level) {
        return level.getServer().overworld().getDayTime() / 24000L;
    }

    // ---- Lookups ----------------------------------------------------------------------------------------------------

    /** The town a townsperson belongs to. */
    public static Optional<SettlementData.Town> townOf(ServerLevel level, Entity person) {
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (t.settlement.person(person.getUUID()).isPresent()) return Optional.of(t);
        }
        return Optional.empty();
    }

    /** The guards of {@code town} within {@code radius} of {@code around}, nearest first. */
    static List<TownspersonEntity> guards(ServerLevel level, SettlementData.Town town, net.minecraft.world.phys.Vec3 around,
                                         double radius) {
        List<TownspersonEntity> out = level.getEntitiesOfClass(TownspersonEntity.class, new AABB(around, around).inflate(radius),
                g -> g.isAlive() && g.isGuard() && town.settlement.person(g.getUUID()).isPresent());
        out.sort(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(around)));
        return out;
    }

    public static boolean questioning(ServerPlayer p,TownspersonEntity g) {
        return Challenge.questioning(p,g);
    }

    public static boolean changeSubject(ServerPlayer p,TownspersonEntity g) {
        var reply=Challenge.weather(p,g);
        reply.ifPresent(line->com.cybersicilian.exile_core.cue.Cue.say(g,line));
        return reply.isPresent();
    }

    /** Send the watch down a false trail without shortening a prior agreement. */
    public static void followTale(ServerPlayer p,SettlementData.Town town,net.minecraft.core.BlockPos at,long ticks) {
        var level=p.serverLevel();
        UUID id=town.settlement.id, who=Characters.id(p);
        long until=level.getGameTime()+ticks;
        unhunt(id,who);
        var data=WatchData.get(p.server);
        if (!data.standingDown(id,who,until)) data.standDown(id,who,until);
        for (var guard : guards(level,town,p.position(),64)) guard.investigate(p,at,ticks);
    }

    /** Tin Cup calls a guard from the holding town to a reachable spot outside the bars. */
    public static boolean callJailer(ServerPlayer p, net.minecraft.core.BlockPos bars) {
        ServerLevel level = p.serverLevel();
        var s = WatchData.get(p.server).sentence(Characters.id(p)).orElse(null);
        if (s == null || !s.holds(p) || !s.wall(bars) || bars.getY() < s.min.getY() || bars.getY() > s.max.getY()
                || !level.getBlockState(bars).is(net.minecraft.world.level.block.Blocks.IRON_BARS)) return false;
        var town = SettlementData.get(p.server).town(s.keeper).orElse(null);
        if (town == null) return false;
        var feet = bars.atY(s.min.getY());
        for (var guard : guards(level, town, feet.getCenter(), Jail.JAILER_RANGE)) {
            if (guard.getTarget()!=null || guard.getLastHurtByMob()!=null) continue;
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var outside = feet.relative(side);
                if (s.holds(outside) || !level.hasChunkAt(outside)) continue;
                if (guard.blockPosition().equals(outside)) {
                    guard.getLookControl().setLookAt(p);
                    return true;
                }
                var route = guard.getNavigation().createPath(outside, 0);
                if (route != null && route.canReach() && guard.getNavigation().moveTo(route, 1.2)) {
                    guard.getLookControl().setLookAt(p);
                    return true;
                }
            }
        }
        return false;
    }

    /** A niche skill's level by id ({@code bribery}, {@code doing_time}); 0 when the skill isn't loaded. */
    static int level(ServerPlayer p, String skill) {
        return Skill.byId(skill).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    private static ResourceLocation act(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCommons.MOD_ID, path);
    }

    // ---- Events -----------------------------------------------------------------------------------------------------

    /** A standing changed: a Diary hint for a band reached; a clean slate ends the town's hunt and any stop for it. */
    private static void changed(ServerLevel level, Standing before, Standing now, Optional<Crime> cause) {
        if (now.band() == Heat.Band.CLEAN) {
            unhunt(now.town(), now.player());
            CALLED.remove(WatchData.key(now.town(), now.player()));
            Challenge.settled(now.town(), now.player());
            return;
        }
        if (now.band().ordinal() <= before.band().ordinal()) return;
        ServerPlayer p = Characters.awake(level.getServer(), now.player());
        if (p != null) ExileHints.fire(p, HINT, now.band().name().toLowerCase(Locale.ROOT));
    }

    /**
     * Killing a guard is {@link CrimeKind#MURDER}, reported with whoever saw the killer. Nothing else reports a
     * townsperson's death; if the law's core comes to report every townsperson's, this goes (docs/crime/watch.md).
     */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof TownspersonEntity guard) || !guard.isGuard()
                || !(e.getSource().getEntity() instanceof ServerPlayer killer)
                || !(guard.level() instanceof ServerLevel level)) return;
        List<UUID> witnesses = ExileServices.sight().witnesses(level, killer, WatchRules.SIGHT).stream()
                .filter(w -> w != guard).map(LivingEntity::getUUID).toList();
        ExileServices.crimes().report(level, guard.blockPosition(),
                Crime.of(CrimeKind.MURDER, Characters.id(killer), guard.getUUID(), 0), witnesses);
    }
}
