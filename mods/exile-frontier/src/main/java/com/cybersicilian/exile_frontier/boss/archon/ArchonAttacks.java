package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRig.Act;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.foundry.ColdRoom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Archon's attacks and the room's rules round them (docs/bosses/22-archon.md § Attacks, § Arena rule; #3112, #3223).
 * One attack winds up at a time; what it leaves in the room (falling stars and their craters, venting lanes, the
 * cradle's line, the cold coming in) runs on by itself here, read against the Count.
 *
 * <ul>
 *   <li><b>Tuning Stroke</b>: a 210° sweep in front of him, reach 5, for 30%. From phase 2 the <b>Return</b> follows
 *       it, swept behind him.</li>
 *   <li><b>Ring Down</b>: a star over each of up to three players (five from phase 2; two at least), landing 50 ticks
 *       after the fork is raised for 40%, each leaving a crater that burns 120 ticks. From phase 2, inside a Count's
 *       last 100 ticks, the circles are drawn on the patterns and land 30 ticks after the put-back.</li>
 *   <li><b>Pod Vent</b>: six alternate pods run their cycle (46 ticks) and their lanes fill with vapour for 60: 12% on
 *       entry, 6% a half second, and Rime (Slowness II) while inside and 40 ticks after. Phase 2 breathes the two
 *       halves in turn; phase 3 vents all eleven.</li>
 *   <li><b>Long Step</b>: a vault of up to 10 blocks at the farthest player, its landing marked at once; 20%.</li>
 *   <li><b>Starfall</b> (phase 3): twelve stars in three waves of four, spiralling out from the plinth.</li>
 *   <li><b>Cradle Pull</b> (phase 3): the casing's arms run out along a line to one player; anyone within a block of
 *       it is drawn to 3 blocks from the casing. No damage.</li>
 * </ul>
 *
 * <p><b>Fairness.</b> No more than two tells land on one player within any 20 ticks, nothing of his lands for 20 ticks
 * after a put-back, and every tell asks the {@code AttackDirector} first. <b>The room.</b> He keeps within
 * {@link #LEASH} of the plinth; with nobody in the room for 200 ticks he walks home and heals 1% a second, and the
 * Count starts over. Blocks placed in the room break and drop at every Count's zero. In phase 3 the cold comes in a
 * block at each zero, to radius 14. <b>Dissonant's Over Again</b> (phase 4): at each zero, what landed in the last 100
 * ticks lands again over the next 100, and while it does he only swings.
 *
 * <p><b>Seal Arc</b> (phase 2; {@link ArchonSeals}): his hand traces the seal for 30 ticks and a wall of sigil light
 * stands on a 120° arc 9 blocks from him, toward the player he looks at, for 160. <b>Spent Iterations</b> (phases 2 and
 * 3; {@link SpentIterationEntity}): when a vent ends, one named pod of it lets one out, up to the cap. <b>The limb
 * struck</b>: with Exile Core's part health in play, a crater's burn and the Long Step's shock land on the legs, a
 * seal's touch on the arms and a Spent Iteration's hug on the chest and arms, each by its own named damage; his other
 * blows are placed by the body's own rule. The lanes in tell or venting are synced ({@link ArchonEntity#ventMask}).
 */
public final class ArchonAttacks {
    /** His named blows: {@code exile_frontier:archon_<name>}. */
    enum Blow {
        STROKE, STAR, CRATER(BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG), VENT, STEP(BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG), FROST,
        SEAL(BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM), HUG(BodyPart.TORSO, BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM);

        final String id = "archon_" + name().toLowerCase(Locale.ROOT);
        /** The parts it lands on, shared evenly, where the body keeps parts; none: the body places it by its own rule. */
        final BodyPart[] limbs;

        Blow(BodyPart... limbs) {
            this.limbs = limbs;
        }
    }

    private enum Kind { STROKE, RING, VENT, STEP, STARFALL, PULL, SEAL }

    /** His attack damage is a quarter of an on-band player's health: a blow's share times this is its weight. */
    static final float PER_SHARE = 4.0F;
    static final double REACH = 5.0, STROKE_HALF = 105.0, STAR_R = 2.5, STARFALL_R = 3.0, STEP_R = 3.0, STEP_FAR = 10.0;
    /** How far from the plinth he will go, how far in the lanes are all one floor, and the cold's two edges. */
    static final double LEASH = 17.0, MEET = 5.0, FROST_IN = 14.0;
    static final int STAR_TELL = 50, RING_RAISE = 20, STAR_AFTER_ZERO = 30, CRATER = 120, STARFALL_CRATER = 80,
            VENT_TELL = 46, VENT_TICKS = 60, RIME = 40, STEP_TELL = 26, PULL_TELL = 24, EMPTY = 200, GRACE = 20;
    static final float STROKE = 0.30F, STAR = 0.40F, BURN = 0.08F, VENT_ENTRY = 0.12F, VENT_STAY = 0.06F, STEP = 0.20F,
            FROST = 0.05F;

    private static final class Star {
        final Vec3 at;
        final double radius;
        final int total, crater;
        int left;

        Star(Vec3 at, double radius, int tell, int crater) {
            this.at = at;
            this.radius = radius;
            this.total = tell;
            this.left = tell;
            this.crater = crater;
        }
    }

    private static final class Crater {
        final Vec3 at;
        final double radius;
        int left;

        Crater(Vec3 at, double radius, int ticks) {
            this.at = at;
            this.radius = radius;
            this.left = ticks;
        }
    }

    private static final class Vent {
        final Set<Integer> places;
        int tell = VENT_TELL, active = VENT_TICKS;
        final Set<UUID> inside = new HashSet<>();
        @Nullable Runnable atActive;

        Vent(Set<Integer> places) {
            this.places = places;
        }
    }

    /** Something due later: a Starfall wave, a replayed hazard. */
    private static final class Due {
        int in;
        final Runnable run;

        Due(int in, Runnable run) {
            this.in = in;
            this.run = run;
        }
    }

    /** A hazard that landed, for Over Again: when, how long its tell was, and how to set it again. */
    private record Landed(long at, int tell, Runnable again) {
    }

    private final ArchonEntity archon;
    private final List<Star> stars = new ArrayList<>();
    private final List<Crater> craters = new ArrayList<>();
    private final List<Vent> vents = new ArrayList<>();
    private final List<Due> due = new ArrayList<>();
    private final List<Landed> landed = new ArrayList<>();
    private final Map<UUID, Long> graceUntil = new HashMap<>();
    /** The game ticks of the last two tells that landed on each player. */
    private final Map<UUID, long[]> lastTells = new HashMap<>();
    private final Set<BlockPos> placed = new HashSet<>();
    private int rest = 40;
    private @Nullable Kind last;
    private double frost = ColdRoom.R;
    private int empty;
    private boolean home;
    private long replayUntil = Long.MIN_VALUE;
    private boolean replaying;

    ArchonAttacks(ArchonEntity archon) {
        this.archon = archon;
    }

    // ---- the tick ----------------------------------------------------------------------------------------------

    void tick(ServerLevel level) {
        hazards(level);
        List<Player> players = archon.players();
        if (homing(level, players)) return;
        if (archon.steppingBack()) return; // into phase 2 he walks to the plinth and starts nothing
        if (archon.windingUp()) return;
        Player target = archon.getTarget() instanceof Player p && p.isAlive() ? p : players.isEmpty() ? null : players.get(0);
        if (target == null) return;
        if (--rest > 0) {
            approach(target);
            return;
        }
        Kind kind = choose(level, players);
        if (kind == null || !start(level, kind, target, players)) rest = 10;
    }

    /** Between attacks he walks at his target, never past his leash. */
    private void approach(Player target) {
        Vec3 c = archon.centre();
        Vec3 to = target.position();
        double dx = to.x - c.x, dz = to.z - c.z, d = Math.sqrt(dx * dx + dz * dz);
        if (d > LEASH - 1.0) to = new Vec3(c.x + dx / d * (LEASH - 1.0), to.y, c.z + dz / d * (LEASH - 1.0));
        if (archon.position().distanceToSqr(to) > 9.0) archon.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
        else archon.getNavigation().stop();
        archon.getLookControl().setLookAt(target);
    }

    /** With nobody in the room for {@link #EMPTY} ticks he walks home and heals; the Count starts over. */
    private boolean homing(ServerLevel level, List<Player> players) {
        if (!players.isEmpty()) {
            empty = 0;
            if (home) {
                home = false;
                rest = 40;
            }
            return false;
        }
        if (++empty < EMPTY) return false;
        if (!home) {
            home = true;
            clear(level);
            archon.patterns().clear();
            archon.resetCount();
            archon.dropBlows();
        }
        Vec3 threshold = archon.threshold();
        if (archon.position().distanceToSqr(threshold) > 2.0) {
            archon.getNavigation().moveTo(threshold.x, threshold.y, threshold.z, 1.0);
        } else if (archon.tickCount % 20 == 0 && archon.getHealth() < archon.getMaxHealth()) {
            archon.heal(archon.getMaxHealth() * 0.01F);
        }
        return true;
    }

    boolean atHome() {
        return home;
    }

    // ---- choosing ----------------------------------------------------------------------------------------------

    private @Nullable Kind choose(ServerLevel level, List<Player> players) {
        int phase = Math.min(3, archon.phase());
        if (replaying) return Kind.STROKE; // while the room replays, he only swings
        List<Kind> bag = new ArrayList<>();
        add(bag, Kind.STROKE, 3);
        boolean starsDown = stars.isEmpty();
        if (phase < 3 && starsDown) add(bag, Kind.RING, 2);
        if (phase == 3 && starsDown && due.isEmpty()) add(bag, Kind.STARFALL, 2);
        if (vents.isEmpty() && archon.can(Act.VENT_CALL)) add(bag, Kind.VENT, 2);
        // Solo, the vault always picks the one player: half as often.
        if (archon.can(Act.LONG_STEP)) add(bag, Kind.STEP, phase == 1 && players.size() > 1 ? 2 : 1);
        if (phase == 3 && ventsSettled()) add(bag, Kind.PULL, 2);
        if (phase == 2 && archon.seals().none() && archon.can(Act.SEAL_DRAW)) add(bag, Kind.SEAL, 2);
        bag.removeIf(k -> k == last && k != Kind.STROKE);
        if (!archon.can(Act.TUNING_STROKE)) bag.removeIf(k -> k == Kind.STROKE || k == Kind.RING || k == Kind.STARFALL || k == Kind.PULL);
        return bag.isEmpty() ? null : bag.get(archon.getRandom().nextInt(bag.size()));
    }

    private static void add(List<Kind> bag, Kind kind, int weight) {
        for (int i = 0; i < weight; i++) bag.add(kind);
    }

    /** The pull lands at least 30 ticks before any vent goes active: none may be about to. */
    private boolean ventsSettled() {
        for (Vent v : vents) {
            if (v.tell > 0 && v.tell < PULL_TELL + 30) return false;
        }
        return true;
    }

    private int gap() {
        int phase = Math.min(3, archon.phase());
        int low = phase == 1 ? 60 : phase == 2 ? 50 : 40;
        return low + archon.getRandom().nextInt(phase == 1 ? 21 : 11);
    }

    private boolean start(ServerLevel level, Kind kind, Player target, List<Player> players) {
        long now = level.getGameTime();
        boolean began = switch (kind) {
            case STROKE -> archon.director().admit(target.getUUID(), now, strokeTell()) && stroke(level, target);
            case RING -> archon.director().admit(null, now, STAR_TELL) && ringDown(level, players);
            case VENT -> archon.director().admit(null, now, VENT_TELL) && ventCall(level);
            case STEP -> longStep(level, players, now);
            case STARFALL -> archon.director().admit(null, now, 30 + STAR_TELL) && starfall(level);
            case PULL -> archon.director().admit(target.getUUID(), now, PULL_TELL) && cradlePull(level, players);
            case SEAL -> archon.director().admit(null, now, ArchonSeals.TELL) && sealArc(level, target, players);
        };
        if (began) last = kind;
        return began;
    }

    // ---- the fork ----------------------------------------------------------------------------------------------

    private int strokeTell() {
        return archon.phase() >= 3 ? 14 : 18;
    }

    /** Tuning Stroke, and from phase 2 its Return. */
    private boolean stroke(ServerLevel level, Player target) {
        float yaw = archon.face(target.position());
        int tell = strokeTell();
        boolean twice = archon.phase() >= 2 && archon.can(Act.STROKE_RETURN);
        GroundArc arc = new GroundArc(archon.position(), yaw, 0.0, REACH, STROKE_HALF, ArchonRig.fx(ArchonRig.P_TONE));
        archon.act(Act.TUNING_STROKE);
        BossSound.play(level, archon.position(), ArchonRig.S_FORK_HUM, 2.0F, 1.0F);
        archon.windUp(tell, arc, () -> {
            sweep(level, arc);
            if (!twice) return;
            // The same arc swept back from where the first ended: behind him is unsafe for the second.
            int back = archon.phase() >= 3 ? 14 : 16;
            GroundArc ret = new GroundArc(archon.position(), yaw + 180.0F, 0.0, REACH, STROKE_HALF, ArchonRig.fx(ArchonRig.P_TONE));
            archon.act(Act.STROKE_RETURN);
            BossSound.play(level, archon.position(), ArchonRig.S_FORK_HUM, 2.0F, 1.2F);
            archon.windUp(back, ret, () -> sweep(level, ret));
        });
        rest = tell + (twice ? 16 : 0) + gap();
        return true;
    }

    private void sweep(ServerLevel level, GroundArc arc) {
        BossSound.play(level, archon.position(), ArchonRig.S_STROKE, 2.5F, 1.0F);
        for (Player p : archon.players()) {
            if (Math.abs(p.getY() - archon.getY()) < 3.0 && arc.contains(p.position())) {
                hit(level, p, Blow.STROKE, STROKE, true, archon.position(), 1.5);
            }
        }
    }

    /** Ring Down: the pommel strikes the floor, and a star forms over each circle. */
    private boolean ringDown(ServerLevel level, List<Player> players) {
        int phase = Math.min(3, archon.phase());
        int most = phase == 1 ? 3 : 5;
        int toZero = archon.toZero();
        List<Vec3> onPatterns = phase >= 2 && toZero > 0 && toZero <= 100 ? archon.patterns().spots() : List.of();
        archon.act(Act.RING_DOWN);
        archon.windUp(RING_RAISE, null, () -> {
            BossSound.play(level, archon.position(), ArchonRig.S_RING, 4.0F, 1.0F);
            if (!onPatterns.isEmpty()) {
                // Inside a Count's last 100 ticks the circles are on the patterns, and land after the put-back.
                int tell = Math.max(STAR_TELL - RING_RAISE, archon.toZero() + STAR_AFTER_ZERO);
                for (int i = 0; i < Math.min(most, onPatterns.size()); i++) star(level, onPatterns.get(i), STAR_R, tell, CRATER, false);
                return;
            }
            List<Player> now = archon.players();
            int n = Math.min(most, Math.max(2, now.size()));
            for (int i = 0; i < n; i++) {
                Vec3 at;
                if (i < now.size()) {
                    at = now.get(i).position();
                } else if (now.isEmpty()) {
                    break;
                } else {
                    // Fewer players than stars: the spare falls beside the first, where they would step to.
                    double a = archon.getRandom().nextDouble() * Math.PI * 2.0;
                    at = now.get(0).position().add(Math.cos(a) * 5.0, 0.0, Math.sin(a) * 5.0);
                }
                star(level, floor(at), STAR_R, STAR_TELL - RING_RAISE, CRATER, false);
            }
        });
        rest = RING_RAISE + gap();
        return true;
    }

    /** Starfall: twelve stars in three waves of four, 20 ticks apart, spiralling out from the plinth. */
    private boolean starfall(ServerLevel level) {
        archon.act(Act.STARFALL);
        double turn = archon.getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 c = archon.centre();
        archon.windUp(30, null, () -> {
            BossSound.play(level, archon.position(), ArchonRig.S_RING, 4.0F, 1.3F);
            for (int wave = 0; wave < 3; wave++) {
                int w = wave;
                due.add(new Due(wave * 20, () -> {
                    for (int j = 0; j < 4; j++) {
                        int index = w * 4 + j;
                        double a = turn + index * Math.toRadians(100.0), r = 5.0 + index * 1.0;
                        star(level, new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), STARFALL_R, STAR_TELL,
                                STARFALL_CRATER, false);
                    }
                }));
            }
        });
        rest = 30 + 40 + gap();
        return true;
    }

    /** Long Step: a crouch on the planted fork, then a vault at the farthest player. */
    private boolean longStep(ServerLevel level, List<Player> players, long now) {
        Player far = null;
        for (Player p : players) {
            if (far == null || p.distanceToSqr(archon) > far.distanceToSqr(archon)) far = p;
        }
        if (far == null || far.distanceToSqr(archon) < 16.0 || !archon.director().admit(far.getUUID(), now, STEP_TELL)) return false;
        Vec3 from = archon.position(), to = far.position();
        Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double d = Math.min(STEP_FAR, run.length());
        Vec3 spot = floor(leashed(from.add(run.normalize().scale(d))));
        archon.face(spot);
        archon.act(Act.LONG_STEP);
        archon.windUp(STEP_TELL, new GroundMark(spot, STEP_R, ArchonRig.fx(ArchonRig.P_RIME)), () -> {
            archon.teleportTo(spot.x, spot.y, spot.z);
            BossSound.play(level, spot, ArchonRig.S_LONG_STEP, 3.0F, 1.0F);
            BossImpact.shake(level, spot, 12.0, 0.4F, 10);
            level.sendParticles(ArchonRig.fx(ArchonRig.P_DUST), spot.x, spot.y + 0.2, spot.z, 40, STEP_R / 2, 0.2, STEP_R / 2, 0.05);
            for (Player p : archon.players()) {
                if (flat(p.position(), spot) <= STEP_R) hit(level, p, Blow.STEP, STEP, true, spot, 1.0);
            }
        });
        rest = STEP_TELL + gap();
        return true;
    }

    /** Cradle Pull: the casing's arms run out along a line locked at the start. */
    private boolean cradlePull(ServerLevel level, List<Player> players) {
        if (players.isEmpty()) return false;
        Player picked = players.get(archon.getRandom().nextInt(players.size()));
        Vec3 c = archon.centre(), to = picked.position();
        if (flat(c, to) < 4.0) return false;
        archon.face(to);
        archon.act(Act.POINT_CRADLE);
        pull(level, c, new Vec3(to.x, c.y, to.z), false);
        rest = PULL_TELL + gap();
        return true;
    }

    private void pull(ServerLevel level, Vec3 from, Vec3 to, boolean again) {
        BossSound.play(level, from, ArchonRig.S_WINCH, 3.0F, 1.0F);
        GroundLane line = new GroundLane(from, to, 1.0, ArchonRig.fx(ArchonRig.P_LAMP));
        Runnable land = () -> {
            Vec3 along = to.subtract(from).normalize();
            Vec3 drawn = from.add(along.scale(3.0));
            for (Player p : archon.players()) {
                if (offLine(p.position(), from, to) > 1.0) continue;
                p.teleportTo(drawn.x, p.getY(), drawn.z);
                p.fallDistance = 0.0F;
                level.sendParticles(ParticleTypes.SNOWFLAKE, drawn.x, p.getY() + 1.0, drawn.z, 12, 0.3, 0.6, 0.3, 0.02);
            }
            if (!again) remember(level, PULL_TELL, () -> pull(level, from, to, true));
        };
        if (again) {
            due.add(new Due(0, () -> tellThen(level, line, PULL_TELL, land)));
        } else {
            archon.windUp(PULL_TELL, line, land);
        }
    }

    /**
     * Seal Arc: his left hand traces the seal, and the wall stands on an arc toward the player he looks at. With
     * eight in the room a second stands behind him, at 180°.
     */
    private boolean sealArc(ServerLevel level, Player target, List<Player> players) {
        float yaw = archon.face(target.position());
        Vec3 c = floor(archon.position());
        boolean pair = players.size() >= 8;
        archon.act(Act.SEAL_DRAW);
        BossSound.play(level, c, ArchonRig.S_SEAL_DRAW, 2.0F, 1.0F);
        archon.windUp(ArchonSeals.TELL, archon.seals().tell(c, yaw, pair), () -> {
            archon.seals().raise(level, c, yaw);
            if (pair) archon.seals().raise(level, c, yaw + 180.0F);
        });
        rest = ArchonSeals.TELL + gap();
        return true;
    }

    /** He starts nothing for {@code ticks} (the step back into phase 2); what is in the room runs on. */
    void pause(int ticks) {
        rest = Math.max(rest, ticks);
    }

    // ---- the pods ----------------------------------------------------------------------------------------------

    /** Pod Vent in phase 1, Breathing Vents in phase 2, Twelve Vents in phase 3. */
    private boolean ventCall(ServerLevel level) {
        int phase = Math.min(3, archon.phase());
        Set<Integer> odd = new HashSet<>(), even = new HashSet<>(), all = new HashSet<>();
        for (int i = 0; i < ColdRoom.PLACES; i++) {
            if (i == ColdRoom.DOOR) continue;
            (i % 2 == 1 ? odd : even).add(i);
            all.add(i);
        }
        archon.act(Act.VENT_CALL);
        if (phase == 3) {
            vent(level, all, false);
        } else {
            boolean first = archon.getRandom().nextBoolean();
            Vent v = vent(level, phase == 1 || first ? odd : even, false);
            if (phase == 2) v.atActive = () -> vent(level, first ? even : odd, false); // the other half hisses as this one goes
        }
        rest = 12 + gap();
        return true;
    }

    private Vent vent(ServerLevel level, Set<Integer> places, boolean again) {
        Vent v = new Vent(places);
        vents.add(v);
        BlockPos room = archon.room();
        if (room != null) {
            for (int i : places) ColdRoom.ventPod(level, room, i); // the pod's own hiss, frost and unseal
        }
        if (!again) remember(level, VENT_TELL, () -> vent(level, places, true), VENT_TELL);
        return v;
    }

    /** Whether a spot is in one of a vent's lanes: inside the lanes' meeting every vent covers the floor. */
    private boolean vented(Vent v, Vec3 at) {
        Vec3 c = archon.centre();
        double dx = at.x - c.x, dz = at.z - c.z;
        if (dx * dx + dz * dz > (ColdRoom.R + 0.5) * (ColdRoom.R + 0.5) || Math.abs(at.y - c.y) > 4.0) return false;
        if (dx * dx + dz * dz < MEET * MEET) return true;
        return v.places.contains(ColdRoom.lane(dx, dz));
    }

    // ---- what is left in the room ----------------------------------------------------------------------------------

    private void star(ServerLevel level, Vec3 at, double radius, int tell, int crater, boolean again) {
        stars.add(new Star(at, radius, tell, crater));
        BossSound.play(level, at.add(0.0, 18.0, 0.0), ArchonRig.S_STAR_FALL, 3.0F, 1.0F);
        if (!again) remember(level, tell, () -> star(level, at, radius, tell, crater, true), tell);
    }

    private void hazards(ServerLevel level) {
        List<Due> ready = new ArrayList<>();
        for (Iterator<Due> it = due.iterator(); it.hasNext();) {
            Due d = it.next();
            if (d.in-- <= 0) {
                it.remove();
                ready.add(d);
            }
        }
        for (Due d : ready) d.run.run(); // after the walk: what one runs may queue more
        List<Player> players = archon.players();
        for (Iterator<Star> it = stars.iterator(); it.hasNext();) {
            Star s = it.next();
            double done = 1.0 - (double) s.left / s.total;
            if (s.left % 2 == 0) new GroundMark(s.at, s.radius, ArchonRig.fx(ArchonRig.P_SEAL)).draw(level, done);
            // The star itself, forming 18 blocks up and falling through the last 20 ticks.
            double up = s.left > 20 ? 18.0 : 18.0 * s.left / 20.0;
            level.sendParticles(ParticleTypes.END_ROD, s.at.x, s.at.y + up, s.at.z, 2, 0.15, 0.15, 0.15, 0.0);
            if (--s.left > 0) continue;
            it.remove();
            BossSound.play(level, s.at, ArchonRig.S_STAR_IMPACT, 3.0F, 1.0F);
            BossImpact.shake(level, s.at, 14.0, 0.5F, 10);
            level.sendParticles(ArchonRig.fx(ArchonRig.P_LAMP), s.at.x, s.at.y + 0.3, s.at.z, 40, s.radius / 2, 0.3, s.radius / 2, 0.1);
            for (Player p : players) {
                if (flat(p.position(), s.at) <= s.radius && Math.abs(p.getY() - s.at.y) < 4.0) {
                    hit(level, p, Blow.STAR, STAR, true, s.at, 0.0);
                }
            }
            craters.add(new Crater(s.at, s.radius, s.crater));
        }
        for (Iterator<Crater> it = craters.iterator(); it.hasNext();) {
            Crater c = it.next();
            if (c.left % 4 == 0) {
                level.sendParticles(ArchonRig.fx(ArchonRig.P_TONE), c.at.x, c.at.y + 0.15, c.at.z, 4, c.radius / 2, 0.05, c.radius / 2, 0.0);
            }
            if (c.left % 10 == 0) {
                for (Player p : players) {
                    if (flat(p.position(), c.at) <= c.radius && Math.abs(p.getY() - c.at.y) < 2.0) {
                        hit(level, p, Blow.CRATER, BURN, false, c.at, 0.0);
                    }
                }
            }
            if (--c.left <= 0) it.remove();
        }
        List<Runnable> next = new ArrayList<>();
        for (Iterator<Vent> it = vents.iterator(); it.hasNext();) {
            Vent v = it.next();
            if (v.tell > 0) {
                if (v.tell % 4 == 0) lanes(level, v, false);
                if (--v.tell == 0 && v.atActive != null) next.add(v.atActive);
                continue;
            }
            if (v.active % 3 == 0) lanes(level, v, true);
            for (Player p : players) {
                if (!vented(v, p.position())) {
                    v.inside.remove(p.getUUID());
                    continue;
                }
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RIME, 1, false, true)); // Rime: never a root
                if (v.inside.add(p.getUUID())) hit(level, p, Blow.VENT, VENT_ENTRY, true, null, 0.0);
                else if (v.active % 10 == 0) hit(level, p, Blow.VENT, VENT_STAY, false, null, 0.0);
            }
            if (--v.active <= 0) {
                it.remove();
                BlockPos room = archon.room();
                if (room != null) {
                    for (int i : v.places) ColdRoom.sealPod(level, room, i);
                }
                spent(level, v, players.size());
            }
        }
        next.forEach(Runnable::run);
        int mask = 0;
        for (Vent v : vents) {
            for (int i : v.places) mask |= 1 << i;
        }
        archon.ventMask(mask); // the lanes in tell or venting, for every client
        cold(level, players);
        if (replaying && level.getGameTime() >= replayUntil) replaying = false;
        if (archon.tickCount % 100 == 0) {
            long old = level.getGameTime() - 300;
            landed.removeIf(l -> l.at() < old);
            graceUntil.values().removeIf(t -> t < old);
        }
    }

    /** How many Spent Iterations may walk the room: 1 solo, 2 for a group (3 in phase 3), 4 for eight (5). */
    static int spentCap(int players, int phase) {
        if (players <= 1) return 1;
        return (players >= 8 ? 4 : 2) + (phase >= 3 ? 1 : 0);
    }

    /** A vent has ended: in phases 2 and 3, if the cap allows, one of its pods whose panel bears a name lets one out. */
    private void spent(ServerLevel level, Vent v, int players) {
        int phase = archon.phase();
        if (phase < 2 || players == 0 || SpentIterationEntity.count(level, archon) >= spentCap(players, phase)) return;
        List<Integer> open = new ArrayList<>();
        for (int i : v.places) {
            if (archon.named(i)) open.add(i);
        }
        if (open.isEmpty()) return;
        int place = open.get(archon.getRandom().nextInt(open.size()));
        Vec3 c = archon.centre();
        double[] u = ColdRoom.toward(place);
        SpentIterationEntity.walkOut(level, archon, new Vec3(c.x + u[0] * (ColdRoom.R - 1.5), c.y, c.z + u[1] * (ColdRoom.R - 1.5)));
    }

    /** A vent's lanes drawn: frost creeping along their edges in the tell, vapour over them once they go. */
    private void lanes(ServerLevel level, Vent v, boolean active) {
        Vec3 c = archon.centre();
        for (int i : v.places) {
            double[] u = ColdRoom.toward(i);
            for (double r = ColdRoom.LANE_FROM; r <= ColdRoom.R; r += active ? 2.0 : 1.5) {
                double x = c.x + u[0] * r, z = c.z + u[1] * r;
                if (active) {
                    level.sendParticles(ParticleTypes.CLOUD, x, c.y + 0.4, z, 1, 0.7, 0.4, 0.7, 0.01);
                } else {
                    for (int side = -1; side <= 1; side += 2) {
                        level.sendParticles(ArchonRig.fx(ArchonRig.P_RIME), x - u[1] * ColdRoom.LANE_HALF * side, c.y + 0.1,
                                z + u[0] * ColdRoom.LANE_HALF * side, 1, 0.05, 0.02, 0.05, 0.0);
                    }
                }
            }
        }
    }

    /** Phase 3's cold: past the frost's edge, 5% a second and Rime. The edge is drawn as a white rim. */
    private void cold(ServerLevel level, List<Player> players) {
        if (archon.phase() < 3 || frost >= ColdRoom.R) return;
        Vec3 c = archon.centre();
        if (archon.tickCount % 10 == 0) {
            int n = (int) (frost * 4);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2.0 * i / n;
                level.sendParticles(ParticleTypes.SNOWFLAKE, c.x + Math.cos(a) * frost, c.y + 0.1, c.z + Math.sin(a) * frost, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (archon.tickCount % 20 != 0) return;
        for (Player p : players) {
            if (flat(p.position(), c) > frost && Math.abs(p.getY() - c.y) < 4.0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RIME, 1, false, true));
                hit(level, p, Blow.FROST, FROST, false, null, 0.0);
            }
        }
    }

    // ---- the Count's zero ------------------------------------------------------------------------------------------

    /** At every Count's zero: placed blocks are put back with the room, the cold comes in, and Dissonant replays. */
    void zero(ServerLevel level) {
        for (BlockPos pos : placed) {
            if (!level.getBlockState(pos).isAir()) level.destroyBlock(pos, true); // it breaks and drops as an item
        }
        placed.clear();
        if (archon.phase() >= 3) frost = Math.max(FROST_IN, frost - 1.0);
        if (archon.phase() >= 4) overAgain(level);
    }

    /** Over Again: what landed in the 100 ticks before zero lands again, in the same places and order, over the next 100. */
    private void overAgain(ServerLevel level) {
        long now = level.getGameTime();
        boolean any = false;
        for (Landed l : new ArrayList<>(landed)) {
            if (l.at() <= now - 100 || l.at() > now) continue;
            int in = (int) Math.max(0, (l.at() - (now - 100)) - l.tell());
            due.add(new Due(in, l.again()));
            any = true;
        }
        landed.clear();
        if (any) {
            replaying = true;
            replayUntil = now + 100;
        }
    }

    private void remember(ServerLevel level, int tell, Runnable again) {
        remember(level, tell, again, tell);
    }

    private void remember(ServerLevel level, int landsIn, Runnable again, int tell) {
        if (archon.phase() >= 4) landed.add(new Landed(level.getGameTime() + landsIn, tell, again));
    }

    /** A tell with no wind-up of his own (a replay): drawn for its ticks, then it lands. */
    private void tellThen(ServerLevel level, GroundLane line, int ticks, Runnable land) {
        for (int t = 0; t < ticks; t += 4) {
            double done = (double) t / ticks;
            due.add(new Due(t, () -> line.draw(level, done)));
        }
        due.add(new Due(ticks, land));
    }

    // ---- hits ------------------------------------------------------------------------------------------------------

    /** After a put-back nothing of his lands on that player for {@link #GRACE} ticks. */
    void putBack(Player player) {
        graceUntil.put(player.getUUID(), player.level().getGameTime() + GRACE);
    }

    /**
     * One of his blows on a player: {@code share} of an on-band player's health. A {@code tell} counts against the
     * two a player may take in 20 ticks; what burns or chills on (a crater, a lane, the cold) does not.
     */
    boolean hit(ServerLevel level, Player p, Blow blow, float share, boolean tell, @Nullable Vec3 from, double back) {
        long now = level.getGameTime();
        if (graceUntil.getOrDefault(p.getUUID(), Long.MIN_VALUE) > now) return false;
        long[] two = lastTells.computeIfAbsent(p.getUUID(), k -> new long[] {Long.MIN_VALUE / 2, Long.MIN_VALUE / 2});
        if (tell && now - two[0] < 20 && now - two[1] < 20) return false;
        float damage = (float) archon.getAttributeValue(Attributes.ATTACK_DAMAGE) * share * PER_SHARE;
        if (!land(level, p, blow, damage)) return false;
        if (tell) {
            two[0] = two[1];
            two[1] = now;
        }
        if (back > 0.0 && from != null) {
            Vec3 away = p.position().subtract(from).multiply(1.0, 0.0, 1.0);
            if (away.lengthSqr() > 1.0E-4) {
                p.setDeltaMovement(away.normalize().scale(back * 0.4).add(0.0, 0.35, 0.0));
                p.hurtMarked = true;
            }
        }
        return true;
    }

    /**
     * The blow itself. One that names its limbs lands on them where the body keeps parts (Exile Core's): armour comes
     * off first as a plain hurt's would, the same half-second between hurts holds, and a death by it reads as the
     * blow's own. Any other, or with no part health, is a plain hurt by the blow's damage type.
     */
    private boolean land(ServerLevel level, Player p, Blow blow, float damage) {
        DamageSource source = BossDamage.blow(archon, blow.id);
        if (blow.limbs.length == 0 || !(p instanceof ServerPlayer sp) || !ExileBody.present()) return p.hurt(source, damage);
        if (sp.isInvulnerableTo(source) || sp.invulnerableTime > 10) return false;
        float through = CombatRules.getDamageAfterAbsorb(sp, damage, source, sp.getArmorValue(),
                (float) sp.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        for (BodyPart part : blow.limbs) ExileBody.hurt(sp, part, through / blow.limbs.length, source);
        sp.invulnerableTime = 20;
        sp.hurtDuration = 10;
        sp.hurtTime = sp.hurtDuration;
        sp.setLastHurtByMob(archon);
        level.broadcastDamageEvent(sp, source);
        return true;
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    /** Every hazard ends (Iteration One, his death, the walk home). */
    void clear(ServerLevel level) {
        stars.clear();
        craters.clear();
        due.clear();
        landed.clear();
        replaying = false;
        BlockPos room = archon.room();
        for (Vent v : vents) {
            if (room != null) {
                for (int i : v.places) ColdRoom.sealPod(level, room, i);
            }
        }
        vents.clear();
        archon.ventMask(0);
        archon.seals().clear();
        SpentIterationEntity.crumbleAll(level, archon);
        archon.director().clear();
    }

    /** Iteration One: the hazards end, and his first attack waits 40 ticks after he stands. */
    void breather(ServerLevel level, int ticks) {
        clear(level);
        rest = ticks + 40;
    }

    private Vec3 leashed(Vec3 at) {
        Vec3 c = archon.centre();
        double dx = at.x - c.x, dz = at.z - c.z, d = Math.sqrt(dx * dx + dz * dz);
        return d <= LEASH ? at : new Vec3(c.x + dx / d * LEASH, at.y, c.z + dz / d * LEASH);
    }

    /** A spot at the room's floor height (a star never forms under a jumping player). */
    private Vec3 floor(Vec3 at) {
        return new Vec3(at.x, archon.centre().y, at.z);
    }

    private static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** How far {@code at} lies from the segment {@code from}-{@code to}, on the floor. */
    private static double offLine(Vec3 at, Vec3 from, Vec3 to) {
        double rx = to.x - from.x, rz = to.z - from.z, len2 = rx * rx + rz * rz;
        if (len2 < 1.0E-6) return flat(at, from);
        double t = Mth.clamp(((at.x - from.x) * rx + (at.z - from.z) * rz) / len2, 0.0, 1.0);
        double px = from.x + rx * t, pz = from.z + rz * t;
        return Math.sqrt((at.x - px) * (at.x - px) + (at.z - pz) * (at.z - pz));
    }

    // ---- placed blocks ---------------------------------------------------------------------------------------------

    /** A block a player places in his room is noted, to be put back with the room at the Count's zero. */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer) || !(event.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockPos pos = event.getPos();
        for (ArchonEntity archon : level.getEntitiesOfClass(ArchonEntity.class, new AABB(pos).inflate(ArchonEntity.ROOM), ArchonEntity::isAlive)) {
            Vec3 c = archon.centre();
            if (flat(Vec3.atCenterOf(pos), c) <= ColdRoom.R + 0.5 && pos.getY() >= c.y - 1.0 && pos.getY() <= c.y + ColdRoom.DOME_H + 1) {
                archon.attacks().placed.add(pos.immutable());
            }
        }
    }
}
