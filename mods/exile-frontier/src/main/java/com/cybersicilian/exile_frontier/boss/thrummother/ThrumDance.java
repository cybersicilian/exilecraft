package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumRig.Act;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Her verb, <b>read her dance</b> (docs/bosses/04-thrummother.md § Attacks, Waggle run). The floor is a dial: 12 spokes
 * every 30 degrees from the arena's centre, spoke 0 north, and four bands 4 blocks deep. On the dance floor she turns
 * to a spoke ({@link #turn}, a rising chirp; the spoke lights along the floor), then waggles along it once per buzz:
 * {@code n} countable buzzes. Then a return loop, and the swarm boils out of her mantle; the landing circle shimmers
 * gold for {@link #SHIMMER} ticks, and the swarm lands {@link #RADIUS} round band {@code n}'s middle on that spoke,
 * {@code 4n - 2} blocks out, exactly {@code 42 + 8n} ticks after the turn ({@code 38 + 6n} in phase two).
 *
 * <p>It lingers {@link #LINGER} ticks ({@link #STAY} a second inside) and flies back along the same line; touching it
 * in flight stings ({@link #FLIGHT}). She stays on the dance floor from the turn until it is back: the group's window.
 *
 * <p>Under phase two's curtain (#2581) a dance never lands within {@link #CURTAIN_CLEAR} spokes of where a curtain will
 * be at landing (it turns to the nearest spoke that is clear), and its strike peels a gap in the curtain at its band.
 * In a Hollow world it leans one spoke the way you have dodged twice ({@link ThrumHabits}). In the Royal Chamber it
 * never lands in a smoke pot's column, and its bees sting no one standing in smoke (#2580). In a Dissonant world's
 * third phase every other dance is a heat dance ({@link ThrumHeat}): orange stripes, a low sizzle, and where it lands
 * the swarm balls the nearest player instead of striking (#2651).
 */
final class ThrumDance {
    static final int SPOKES = 12, BANDS = 4, SHIMMER = 20, LINGER = 40, FLIGHT_TICKS = 10;
    static final double BAND = 4.0, RADIUS = 3.5, SWARM_HALF = 1.2, CURTAIN_CLEAR = 2.0;
    /** Weights of her attack damage (a charge, 30%): the landing 25%, lingering 5% a second, the flight 10%. */
    static final float LAND = 25.0F / 30.0F, STAY = 5.0F / 30.0F, FLIGHT = 10.0F / 30.0F;

    private final ThrummotherEntity queen;
    private int t = -1, spoke, buzzes;
    private boolean fast, heat;
    private final Set<UUID> stung = new HashSet<>();
    /** Who stood in the circle as it began to shimmer, and their bearing then: their way out feeds Hollow's habits. */
    private final Map<UUID, Double> caughtAt = new HashMap<>();
    /** Where and when (game time) the last swarm landed, and when its dance turned: the GameTest reads them. */
    private Vec3 landedAt = Vec3.ZERO;
    private long landedTick = -1, turnedTick = -1;

    ThrumDance(ThrummotherEntity queen) {
        this.queen = queen;
    }

    // ---- the dial ----

    /** The unit vector along {@code spoke}, clockwise from north (-z) seen from above. */
    static Vec3 along(int spoke) {
        double a = Math.toRadians(Math.floorMod(spoke, SPOKES) * 30.0);
        return new Vec3(Math.sin(a), 0.0, -Math.cos(a));
    }

    /** The unit vector {@code degrees} clockwise from north: a turning curtain's arm. */
    static Vec3 alongDegrees(double degrees) {
        double a = Math.toRadians(degrees);
        return new Vec3(Math.sin(a), 0.0, -Math.cos(a));
    }

    /** The spoke nearest {@code at}'s bearing from {@code centre}. */
    static int spokeOf(Vec3 centre, Vec3 at) {
        double deg = Math.toDegrees(Math.atan2(at.x - centre.x, -(at.z - centre.z)));
        return Math.floorMod((int) Math.round(deg / 30.0), SPOKES);
    }

    /** The band (1-4) {@code at} stands in. */
    static int bandOf(Vec3 centre, Vec3 at) {
        double r = Math.hypot(at.x - centre.x, at.z - centre.z);
        return Mth.clamp((int) (r / BAND) + 1, 1, BANDS);
    }

    /** Where a dance of {@code buzzes} along {@code spoke} lands: band {@code n}'s middle. */
    static Vec3 landing(Vec3 centre, int spoke, int buzzes) {
        return centre.add(along(spoke).scale(BAND * buzzes - 2.0));
    }

    // ---- its clock ----

    int turn() {
        return fast ? 8 : 10;
    }

    int buzz() {
        return fast ? 6 : 8;
    }

    int back() {
        return fast ? 10 : 12;
    }

    /** Ticks from the turn to the landing: 42 + 8n, or 38 + 6n in phase two. */
    int lands() {
        return turn() + buzzes * buzz() + back() + SHIMMER;
    }

    boolean running() {
        return t >= 0;
    }

    /** From the turn until the swarm is back home. */
    int length() {
        return lands() + LINGER + FLIGHT_TICKS;
    }

    int spoke() {
        return spoke;
    }

    int buzzes() {
        return buzzes;
    }

    /**
     * A dance at {@code target}: the spoke under them (leaned by their habit in a Hollow world) and the band they stand
     * in, turned to the nearest spoke clear of the curtains at landing and of smoke. False when none is clear: no dance.
     */
    boolean at(ServerLevel level, Player target) {
        Vec3 c = queen.centre();
        int band = bandOf(c, target.position());
        int lean = queen.hollow() ? queen.habits().lean(target.getUUID()) : 0;
        int aim = spokeOf(c, target.position()) + lean;
        boolean hot = queen.heat().wantHeat();
        boolean two = queen.phase() >= 2;
        int ticks = (two ? 8 : 10) + band * (two ? 6 : 8) + (two ? 10 : 12) + SHIMMER;
        for (int off = 0; off <= SPOKES / 2; off++) {
            for (int s : new int[] {aim + off, aim - off}) {
                if (!queen.curtains().near(Math.floorMod(s, SPOKES), ticks, CURTAIN_CLEAR)
                        && !queen.chamber().smoke(landing(c, s, band))) {
                    start(level, s, band, hot);
                    return true;
                }
            }
        }
        return false;
    }

    void start(ServerLevel level, int spoke, int buzzes) {
        start(level, spoke, buzzes, false);
    }

    /** A dance along {@code spoke} of {@code buzzes}; {@code heat} for a heat dance (#2651). */
    void start(ServerLevel level, int spoke, int buzzes, boolean heat) {
        this.heat = heat;
        queen.heat().danced(heat);
        this.spoke = Math.floorMod(spoke, SPOKES);
        this.buzzes = Mth.clamp(buzzes, 1, BANDS);
        this.fast = queen.phase() >= 2;
        t = 0;
        stung.clear();
        turnedTick = level.getGameTime();
        queen.face(queen.centre().add(along(this.spoke)));
        queen.act(Act.DANCE_TURN);
        ThrumRig.sound(level, queen.position(), "turn", 1.6F, 1.2F);
        tick(level); // the turn's own tick, so the landing comes exactly lands() after it, whoever started it
    }

    /** Whether the dance running (or the last one) is a heat dance. */
    boolean heat() {
        return heat;
    }

    Vec3 landedAt() {
        return landedAt;
    }

    /** Ticks from the last dance's turn to its landing, or -1 before one lands. */
    long tookTicks() {
        return landedTick < 0 || landedTick < turnedTick ? -1 : landedTick - turnedTick;
    }

    void stop() {
        t = -1;
    }

    void tick(ServerLevel level) {
        if (t < 0) return;
        Vec3 c = queen.centre(), dir = along(spoke), land = landing(c, spoke, buzzes);
        int waggle = turn(), home = waggle + buzzes * buzz(), launch = home + back(), shimmer = lands() - SHIMMER;
        if (t < waggle) {
            // the spoke lights out along the floor as she turns to it: the dial, drawn while it matters
            new GroundLane(c.add(dir.scale(4.0)), c.add(dir.scale(BAND * BANDS)), 0.3, ThrumRig.SPOKE)
                    .draw(level, t / (double) waggle);
        } else if (t < home && (t - waggle) % buzz() == 0) {
            queen.act(fast ? Act.BUZZ_FAST : Act.BUZZ);
            queen.pulseGlow();
            ThrumRig.sound(level, queen.position(), "buzz", 2.0F, 1.0F); // the same pitch each time: count them
            if (heat) { // the stripes glow orange, and a low sizzle under the buzz
                level.sendParticles(ThrumRig.fx(ThrumRig.P_HEAT), queen.getX(), queen.getY() + 1.4, queen.getZ(), 12, 0.9, 0.5, 0.9, 0.0);
                ThrumRig.sound(level, queen.position(), "heat_ball", 1.2F, 0.5F);
            }
        } else if (t == launch - back() / 2) {
            queen.act(Act.LAUNCH);
            ThrumRig.sound(level, queen.position(), "launch", 2.0F, 0.8F);
        }
        if (t >= launch && t < lands()) {
            Vec3 at = flight(c, land, (t - launch) / (double) (lands() - launch));
            swarm(level, at, 18);
            sting(level, at);
        }
        if (t >= shimmer && t < lands()) new GroundMark(land, RADIUS, heat ? ThrumRig.HEAT : ThrumRig.SHIMMER).draw(level, (t - shimmer) / (double) SHIMMER);
        if (t == shimmer) {
            caughtAt.clear();
            for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
                if (inside(p.position(), land)) caughtAt.put(p.getUUID(), ThrumCurtains.bearing(c, p.position()));
            }
        }
        if (t == lands() && heat) { // the swarm balls the nearest player, and the dance is done
            landedAt = land;
            landedTick = level.getGameTime();
            caughtAt.clear();
            queen.heat().ball(level, land);
            t = -1;
            return;
        }
        if (t == lands()) {
            stung.clear();
            habits(c, land);
            if (queen.curtains().up()) queen.curtains().peel(buzzes); // an exit through the curtain at its band
            landedAt = land;
            landedTick = level.getGameTime();
            for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
                if (inside(p.position(), land) && !calm(p) && !queen.director().inGrace(p.getUUID(), level.getGameTime())) {
                    queen.strike(p, "thrummother_swarm", LAND, Vec3.ZERO, 0.0);
                }
            }
            ThrumRig.sound(level, land, "land", 2.0F, 0.9F);
        }
        if (t > lands() && t <= lands() + LINGER) {
            swarm(level, land.add(0, 0.6, 0), 24);
            if ((t - lands()) % 20 == 0) {
                for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
                    if (inside(p.position(), land) && !calm(p)) queen.strike(p, "thrummother_swarm", STAY, Vec3.ZERO, 0.0);
                }
            }
        }
        if (t > lands() + LINGER) {
            Vec3 at = flight(land, c, (t - lands() - LINGER) / (double) FLIGHT_TICKS);
            swarm(level, at, 18);
            sting(level, at);
        }
        if (++t > length()) t = -1;
    }

    /** Who got out of the circle, and which way round the band they went. */
    private void habits(Vec3 c, Vec3 land) {
        for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
            Double then = caughtAt.get(p.getUUID());
            if (then == null || inside(p.position(), land)) continue;
            double moved = Mth.wrapDegrees(ThrumCurtains.bearing(c, p.position()) - then);
            if (Math.abs(moved) > 1.0) queen.habits().exit(p.getUUID(), moved > 0 ? 1 : -1);
        }
        caughtAt.clear();
    }

    private static Vec3 flight(Vec3 from, Vec3 to, double u) {
        Vec3 at = from.lerp(to, Mth.clamp(u, 0.0, 1.0));
        return at.add(0.0, 1.0 + Math.sin(Math.PI * u) * 2.0, 0.0);
    }

    /** Smoke calms her bees: they sting no one standing in it. */
    private boolean calm(Player p) {
        return queen.chamber().smoke(p.position());
    }

    private static boolean inside(Vec3 p, Vec3 land) {
        return Math.hypot(p.x - land.x, p.z - land.z) <= RADIUS && Math.abs(p.y - land.y) < 3.0;
    }

    private void swarm(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), at.x, at.y, at.z, count, 1.0, 0.6, 1.0, 0.05);
    }

    /** Touching the cloud in flight: once a flight per player. */
    private void sting(ServerLevel level, Vec3 at) {
        for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
            if (p.getBoundingBox().inflate(SWARM_HALF).contains(at) && !calm(p) && stung.add(p.getUUID())) {
                queen.strike(p, "thrummother_swarm", FLIGHT, Vec3.ZERO, 0.0);
            }
        }
    }
}
