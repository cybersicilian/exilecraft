package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile.rules.boss.Tempered.Lodestar;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Engine's attacks and its phase change (docs/bosses/05-mossback-engine.md § Attacks, § The memorable moment), each
 * a fair blow through {@code FrontierBoss.windup} with its tell on the floor, asked of the {@code AttackDirector} first.
 * Damage is its attack damage (the burrow's blow, 40% of an on-band player) times the blow's weight.
 * <ul>
 *   <li>Phase 1, Moss-backed: the <b>Lead Burrow</b> ({@link MossbackBurrow}) every {@link #BURROW_EVERY}, the
 *   <b>Shell Slam</b> on a player in front, the <b>Cogvine Stamp</b> (a ring of sprouts). From 75%, the
 *   <b>Plough</b>: a stamp is followed {@link #PLOUGH_DELAY} later by a burrow at whoever is nearest the sprouts.</li>
 *   <li>The <b>Burn-off</b> at 50%: it digs to the plinth and docks {@link #DOCK} ticks while its moss burns, then fire
 *   runs out along the vines only ({@link MossbackVines#startFire}); ploughed furrows are firebreaks.</li>
 *   <li>Phase 2, Burned clean: the <b>Hot Burrow</b> twice, the <b>Double Slam</b> (its second impact sows a ring), the
 *   <b>Exhaust Breath</b> on a player who lingers behind it.</li>
 * </ul>
 * Both phases: the <b>Cog Toss</b> ({@link MossbackCogToss}), one cog, two from phase 2. Dissonant's phase 3, "Thrown
 * gear": hot burrows every {@link #THROWN_EVERY} and the <b>Gyre</b> ({@link MossbackGyre}).
 * Phase 2 on, beside the rest: the <b>Vent Cycle</b> ({@link MossbackVents}). Dissonant's rolling plates are shed as
 * phase 3 begins ({@link MossbackPlate}, #3100).
 *
 * <p>Returned Starborn after the Seal (#3380) it has one move more, in every phase: the <b>Lodestar</b>
 * ({@link MossbackLodestar}), every {@link Lodestar#EVERY} ticks.
 *
 * <p>Its legs answer (#3096): on its belly, three legs or more gone ({@link MossbackRig#grounded}), it can't lift its
 * feet for the Stamp or rear for a Slam, so neither starts, and its burrows come {@link #BELLY_BURROW} of the way
 * sooner: breaking its legs trades the sprouts and the slams for more of the lane it must be led down.
 */
final class MossbackAttacks {
    static final int BURROW_EVERY = 200, HOT_EVERY = 180, STAMP_EVERY = 240, STAMP_AFTER_BURROW = 120, SLAM_COOLDOWN = 60,
            DOUBLE_COOLDOWN = 80, EXHAUST_COOLDOWN = 100, EXHAUST_LINGER = 20, PLOUGH_DELAY = 30, DOCK = 100,
            THROWN_EVERY = 140;
    /** Where it docks: this far from the plinth's centre, on the side it came from. */
    static final double DOCK_OFF = 2.5;
    static final int SLAM_TELL = MossbackRig.SLAM_IMPACT, STAMP_TELL = MossbackRig.STAMP_IMPACT, EXHAUST_TELL = MossbackRig.EXHAUST_BLOW,
            EXHAUST_LASTS = 20;
    /** Weights of its attack damage: the burrow is the unit (40%). */
    static final float SLAM = 0.875F, EXHAUST = 0.1875F;
    /** The slam's reach ahead of its middle, and its half width; the stamp's ring; the exhaust's cone. */
    static final double SLAM_REACH = 5.0, SLAM_HALF = 1.75, SLAM_TRIGGER = 4.5, STAMP_INNER = 4.0, STAMP_OUTER = 9.0,
            EXHAUST_REACH = 8.0, EXHAUST_HALF = 30.0;
    /** The ring's share of the floor: solo, a group, eight. */
    static final float STAMP_SOLO = 0.25F, STAMP_GROUP = 0.4F, STAMP_EIGHT = 0.5F;
    static final float PLOUGH_AT = 0.75F;
    /** The share of its burrow's wait it keeps once it lies on its belly. */
    static final float BELLY_BURROW = 0.75F;

    private final MossbackEngineEntity engine;
    private int burrowIn = 60, stampIn = 100, slamIn, doubleIn, exhaustIn, ploughIn = -1, dockIn = -1, exhaustLeft;
    private float exhaustYaw;
    private final Map<UUID, Integer> behind = new HashMap<>();
    private final MossbackCogToss cogs;
    private final MossbackGyre gyre;
    private final MossbackVents vents;
    private final MossbackLodestar lodestar;

    MossbackAttacks(MossbackEngineEntity engine) {
        this.engine = engine;
        this.cogs = new MossbackCogToss(engine);
        this.gyre = new MossbackGyre(engine);
        this.vents = new MossbackVents(engine);
        this.lodestar = new MossbackLodestar(engine);
    }

    MossbackLodestar lodestar() {
        return lodestar;
    }

    MossbackVents vents() {
        return vents;
    }

    MossbackCogToss cogs() {
        return cogs;
    }

    MossbackGyre gyre() {
        return gyre;
    }

    /** The hot burrow's cadence: quicker once the heart overspins (Dissonant's phase 3). */
    private int hotEvery() {
        return engine.phase() >= 3 ? THROWN_EVERY : HOT_EVERY;
    }

    /** The wait to its next burrow: the phase's cadence, shorter on its belly. */
    private int nextBurrow() {
        int every = engine.phase() >= 2 ? hotEvery() : BURROW_EVERY;
        return engine.grounded() ? Math.round(every * BELLY_BURROW) : every;
    }

    /** True while it sits docked on the plinth (the Burn-off). */
    boolean docking() {
        return dockIn >= 0;
    }

    void tick(ServerLevel level) {
        vents.tick(level);
        if (dockIn >= 0) {
            docked(level);
            return;
        }
        tickExhaust(level);
        lodestar.tick(level);
        if (engine.busy()) return;
        lodestar.cool();
        burrowIn--;
        stampIn--;
        slamIn--;
        doubleIn--;
        exhaustIn--;
        if (ploughIn > 0 && --ploughIn == 0) {
            ploughIn = -1;
            Player p = nearestSprouts();
            if (p != null && admit(p, MossbackBurrow.DIG + MossbackBurrow.LOCK)) {
                engine.burrow().start(level, p, engine.phase() >= 2);
                burrowIn = nextBurrow();
                return;
            }
        }
        List<Player> players = engine.players(MossbackEngineEntity.PRESENT);
        if (players.isEmpty()) return;
        if (burrowIn <= 0) {
            Player p = burrowTarget(players);
            if (p != null && admit(p, MossbackBurrow.DIG + MossbackBurrow.LOCK)) {
                engine.burrow().start(level, p, engine.phase() >= 2);
                burrowIn = nextBurrow();
                stampIn = Math.min(stampIn, STAMP_AFTER_BURROW);
                return;
            }
        }
        if (lodestar.ready() && admit(null, Lodestar.TELL + Lodestar.DRAW)) {
            lodestar.start(level);
            return;
        }
        if (engine.phase() >= 3 && gyre.due(level)) return;
        if (engine.phase() >= 2 && exhaustIn <= 0 && exhaust(level, players)) return;
        boolean grounded = engine.grounded(); // on its belly: no rear, no stamp
        Player front = grounded ? null : inFront(players);
        if (front != null) {
            if (engine.phase() >= 2 && doubleIn <= 0 && admit(front, SLAM_TELL)) {
                doubleSlam(level);
                return;
            }
            if (engine.phase() < 2 && slamIn <= 0 && admit(front, SLAM_TELL)) {
                slam(level, false);
                return;
            }
        }
        if (!grounded && stampIn <= 0 && admit(null, STAMP_TELL)) {
            stamp(level);
            return;
        }
        cogs.tick(level, players);
    }

    private boolean admit(@Nullable Player p, int tell) {
        return engine.director().admit(p == null ? null : p.getUUID(), engine.level().getGameTime(), tell);
    }

    // ---- targets ----

    /** The lead burrow picks the farthest player not in grace: it goes for the one who has room to lead it. */
    private @Nullable Player burrowTarget(List<Player> players) {
        return players.stream().filter(p -> !engine.director().inGrace(p.getUUID(), engine.level().getGameTime()))
                .max(Comparator.comparingDouble(p -> p.distanceToSqr(engine))).orElse(null);
    }

    private @Nullable Player nearestSprouts() {
        return engine.players(MossbackEngineEntity.PRESENT).stream()
                .min(Comparator.comparingDouble(p -> engine.vines().nearestVine(p.position()))).orElse(null);
    }

    /** A player in its slam's reach ahead of it. */
    private @Nullable Player inFront(List<Player> players) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, engine.getYRot());
        for (Player p : players) {
            Vec3 off = p.position().subtract(engine.position());
            double along = off.x * ahead.x + off.z * ahead.z, side = Math.abs(off.x * ahead.z - off.z * ahead.x);
            if (along > 0.0 && along <= SLAM_TRIGGER + 2.0 && side <= SLAM_HALF + 0.5) return p;
        }
        return null;
    }

    // ---- the Shell Slam and the Double Slam ----

    private GroundLane slamMark() {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, engine.getYRot());
        return new GroundLane(engine.position(), engine.position().add(ahead.scale(SLAM_REACH)), SLAM_HALF, MossbackRig.MOSS_DUST);
    }

    private void slam(ServerLevel level, boolean sow) {
        slamIn = SLAM_COOLDOWN;
        engine.act(Act.SLAM);
        MossbackRig.sound(level, engine.position(), "slam", 1.5F, 0.7F);
        GroundLane mark = slamMark();
        engine.windUp(SLAM_TELL, mark, () -> slamLands(level, mark, sow));
    }

    /** Hollow's brake: it comes up and goes straight into a slam on whoever is nearest (not on its belly: no rear). */
    void slamNearest(ServerLevel level) {
        if (engine.grounded()) return;
        engine.players(MossbackEngineEntity.PRESENT).stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(engine)))
                .ifPresent(p -> engine.face(p.position()));
        slam(level, false);
    }

    private void doubleSlam(ServerLevel level) {
        doubleIn = DOUBLE_COOLDOWN;
        boolean left = engine.getRandom().nextBoolean();
        engine.act(left ? Act.DOUBLE_SLAM_L : Act.DOUBLE_SLAM_R);
        GroundLane first = slamMark();
        engine.windUp(SLAM_TELL, first, () -> {
            slamLands(level, first, false);
            float turned = engine.getYRot() + (left ? -90.0F : 90.0F);
            engine.setYRot(turned);
            engine.setYBodyRot(turned);
            GroundLane second = slamMark();
            engine.windUp(MossbackRig.DOUBLE_SECOND - SLAM_TELL, second, () -> slamLands(level, second, true));
        });
    }

    private void slamLands(ServerLevel level, GroundLane mark, boolean sow) {
        Vec3 run = mark.to().subtract(mark.from());
        double length = Math.hypot(run.x, run.z);
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            Vec3 off = p.position().subtract(mark.from());
            double along = (off.x * run.x + off.z * run.z) / length, side = Math.abs(off.x * run.z - off.z * run.x) / length;
            if (along >= 0.0 && along <= length && side <= SLAM_HALF && Math.abs(off.y) < 3.0) {
                engine.strike(p, SLAM, run, 0.6);
            }
        }
        Vec3 at = mark.from().add(run.scale(0.7));
        level.sendParticles(MossbackRig.fx(MossbackRig.P_DUST), at.x, at.y + 0.2, at.z, 30, 1.5, 0.2, 1.5, 0.05);
        BossImpact.shake(level, at, 20.0, 0.5F, 10);
        MossbackRig.sound(level, at, "slam", 2.0F, 0.6F);
        if (sow) engine.vines().sowRing(level, engine.position(), STAMP_INNER, STAMP_OUTER, stampShare());
    }

    // ---- the Cogvine Stamp ----

    private void stamp(ServerLevel level) {
        stampIn = STAMP_EVERY;
        engine.act(Act.STAMP);
        engine.windUp(STAMP_TELL, () -> {
            MossbackRig.sound(level, engine.position(), "stamp", 2.0F, 0.8F);
            BossImpact.shake(level, engine.position(), 16.0, 0.4F, 6);
            engine.vines().sowRing(level, engine.position(), STAMP_INNER, STAMP_OUTER, stampShare());
            if (engine.getHealth() / engine.getMaxHealth() <= PLOUGH_AT) ploughIn = PLOUGH_DELAY;
        });
    }

    private float stampShare() {
        int n = engine.players(MossbackEngineEntity.PRESENT).size();
        return n <= 1 ? STAMP_SOLO : n >= 8 ? STAMP_EIGHT : STAMP_GROUP;
    }

    // ---- the Exhaust Breath ----

    /** A player who has stood {@link #EXHAUST_LINGER} ticks within its cone behind it gets the stacks. */
    private boolean exhaust(ServerLevel level, List<Player> players) {
        float back = engine.getYRot() + 180.0F;
        GroundArc cone = new GroundArc(engine.position(), back, 0.5, EXHAUST_REACH, EXHAUST_HALF, MossbackRig.fx(MossbackRig.P_STEAM));
        Player lingerer = null;
        for (Player p : players) {
            int t = cone.contains(p.position()) ? behind.merge(p.getUUID(), 1, Integer::sum) : 0;
            if (t == 0) behind.remove(p.getUUID());
            if (t >= EXHAUST_LINGER) lingerer = p;
        }
        if (lingerer == null || !admit(lingerer, EXHAUST_TELL)) return false;
        behind.clear();
        exhaustIn = EXHAUST_COOLDOWN;
        exhaustYaw = back;
        engine.act(Act.EXHAUST);
        MossbackRig.sound(level, engine.position(), "exhaust", 1.5F, 1.6F);
        engine.windUp(EXHAUST_TELL, cone, () -> exhaustLeft = EXHAUST_LASTS);
        return true;
    }

    private void tickExhaust(ServerLevel level) {
        if (exhaustLeft <= 0) return;
        exhaustLeft--;
        GroundArc cone = new GroundArc(engine.position(), exhaustYaw, 0.5, EXHAUST_REACH, EXHAUST_HALF, MossbackRig.fx(MossbackRig.P_JET));
        Vec3 dir = Vec3.directionFromRotation(0.0F, exhaustYaw);
        Vec3 at = engine.position().add(dir.scale(3.0)).add(0.0, 1.5, 0.0);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_JET), at.x, at.y, at.z, 6, dir.x, 0.1, dir.z, 0.4);
        if (exhaustLeft % 5 != 0) return;
        for (Player p : engine.players(EXHAUST_REACH + 2.0)) {
            if (cone.contains(p.position())) engine.strike(p, EXHAUST, dir, 0.3);
        }
    }

    // ---- the Burn-off ----

    /**
     * Phase 2 begins: it drops whatever it does and burrows to the plinth, its lane marked like a burrow's but hurting
     * nobody, erupts beside it and docks.
     */
    void burnOff(ServerLevel level) {
        engine.burrow().stop();
        gyre.stop();
        lodestar.stop();
        exhaustLeft = 0;
        ploughIn = -1;
        engine.director().clear();
        Vec3 c = engine.centre(), off = engine.position().subtract(c);
        Vec3 side = off.x * off.x + off.z * off.z < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(off.x, 0.0, off.z).normalize();
        Vec3 beside = c.add(side.scale(DOCK_OFF));
        if (engine.position().distanceToSqr(beside) < 9.0) dock(level, beside);
        else engine.burrow().approach(level, beside, () -> dock(level, beside));
    }

    /** Beside the plinth: it sits astride its heart and the moss begins to burn. */
    private void dock(ServerLevel level, Vec3 at) {
        Vec3 c = engine.centre();
        engine.setPos(at.x, c.y, at.z);
        engine.face(c);
        dockIn = DOCK;
        MossbackRig.sound(level, c, "dock", 3.0F, 0.6F);
    }

    private void docked(ServerLevel level) {
        dockIn--;
        engine.getNavigation().stop();
        Vec3 at = engine.position();
        level.sendParticles(MossbackRig.fx(MossbackRig.P_MOSS_FIRE), at.x, at.y + 2.0, at.z, 4, 1.2, 0.4, 1.8, 0.02);
        if (dockIn % 10 == 0) engine.vines().smoke(level);
        if (dockIn <= 0) {
            dockIn = -1;
            engine.vines().startFire(level, engine.centre(), MossbackVines.CLEAR + 2.0);
            burrowIn = 40;
            doubleIn = 40;
        }
    }

    /** After a hot burrow flips it, the second burrow is cancelled; it rights itself and waits. */
    void afterFlip() {
        burrowIn = Math.max(burrowIn, 60);
    }

    void save(CompoundTag tag) {
        tag.putInt("BurrowIn", burrowIn);
        tag.putInt("StampIn", stampIn);
        tag.putInt("DockIn", dockIn);
    }

    void load(CompoundTag tag) {
        burrowIn = tag.getInt("BurrowIn");
        stampIn = tag.getInt("StampIn");
        dockIn = tag.contains("DockIn") ? tag.getInt("DockIn") : -1;
    }
}
