package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import com.cybersicilian.exile_frontier.boss.tyrant.TyrantRig.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Crown Charge (docs/bosses/18-arc-tyrant.md § The memorable moment; #3146), first at 35% and then every
 * {@link #EVERY} ticks ({@link #RETRY} after one fails). It rides to the throne's top and grips its crown; the Ring Main
 * goes dark (no spoke, no water, no jump), and the throne's ten rings light, one every {@link #RING_EVERY} ticks, each on
 * a rising note. While it runs every thrown breaker <b>latches</b>.
 * <ul>
 *   <li><b>The Trip</b>: at 100, 200 and 300 ticks it points a claw at one latched stand; the stand crackles
 *   {@link #TRIP_TELL} ticks, then is kicked back to live: 20% and 3 blocks of knockback to anyone on it.</li>
 *   <li><b>The Grand Earthing</b>: all six grounded as the tenth ring lights. Six pillars of light, six booms; it
 *   falls down the throne and lies earthed at its foot for {@link #GRAND_TICKS} ticks, taking twice the damage.</li>
 *   <li><b>The Crown Discharge</b>: otherwise. Everyone not standing on a grounded stand takes 40%; it does not fall,
 *   and tries again sooner.</li>
 * </ul>
 */
final class TyrantCrown {
    static final int RINGS = 10, RING_EVERY = 40, LENGTH = RINGS * RING_EVERY, EVERY = 1200, RETRY = 900, TRIP_TELL = 30,
            GRAND_TICKS = 300;
    static final int[] TRIPS = {100, 200, 300};
    /** Dissonant (#3453): four Trips, closer together. */
    static final int[] TRIPS_DISSONANT = {80, 160, 240, 320};

    /** When a charge's Trips come, by mode. */
    static int[] trips(boolean dissonant) {
        return dissonant ? TRIPS_DISSONANT : TRIPS;
    }
    /** Against the Landfall's 25%: the Trip's 20%, the Discharge's 40%. */
    static final float TRIP = 0.8F, DISCHARGE = 1.6F;
    static final float GRAND_TAKES = 2.0F;

    private final ArcTyrantEntity tyrant;
    private final TyrantSky sky = new TyrantSky();
    /** Ticks to the next charge (phase 3), ticks into the running one (-1, none), the stand a Trip points at and its
     *  tell, and ticks it still lies after a Grand Earthing. */
    private int in = EVERY, at = -1, tripStand = -1, tripTell, grand;

    TyrantCrown(ArcTyrantEntity tyrant) {
        this.tyrant = tyrant;
    }

    /** How many of the throne's rings are lit {@code ticks} into a charge. */
    static int rings(int ticks) {
        return Math.max(0, Math.min(RINGS, ticks / RING_EVERY));
    }

    /** Whether a charge with {@code grounded} of the six breakers thrown ends in the Grand Earthing. */
    static boolean earths(int grounded) {
        return grounded >= TyrantWheel.SPIRES;
    }

    /** The charge is running: it sits the throne, and nothing else of its fight goes on. */
    boolean active() {
        return at >= 0;
    }

    /** Lying at the throne's foot after a Grand Earthing: it takes twice the damage. */
    boolean grand() {
        return grand > 0;
    }

    Vec3 throneTop() {
        return tyrant.centre().add(0.0, TyrantWheel.THRONE_UP, 0.0);
    }

    Vec3 throneFoot() {
        return tyrant.centre().add(0.0, 0.0, 2.0);
    }

    /** It climbs the throne and the rings begin. */
    void start(ServerLevel level) {
        if (active() || grand > 0) return;
        at = 0;
        tripStand = -1;
        tripTell = 0;
        Vec3 top = throneTop();
        tyrant.setState(0);
        tyrant.setPos(top.x, top.y, top.z);
        tyrant.spin(TyrantRig.SPIN_LEADER);
        tyrant.act(Act.CROWN_CHARGE);
        tyrant.wheel().dead(true);
        tyrant.wheel().latching(level, true);
        tyrant.setDark(true); // the sky goes black
        TyrantRig.sound(level, top, TyrantRig.S_SKY, 6.0F, 1.0F);
        TyrantRig.sound(level, top, TyrantRig.S_CROWN_RING, 6.0F, 0.5F);
    }

    void tick(ServerLevel level) {
        if (grand > 0) {
            if (--grand == 0) rise(level);
            return;
        }
        if (!active()) {
            if (tyrant.phase() >= 3 && !tyrant.fault().active() && !tyrant.earthed() && !tyrant.riding()
                    && !tyrant.windingUp() && --in <= 0) start(level);
            return;
        }
        at++;
        if (at % 10 == 1) sky.black(tyrant.players(ArcTyrantEntity.PRESENT));
        Vec3 c = tyrant.centre();
        if (at % RING_EVERY == 0) {
            int lit = rings(at);
            TyrantRig.sound(level, c, TyrantRig.S_CROWN_RING, 6.0F, 0.5F + lit * 0.12F);
        }
        if (at % 4 == 0) { // the lit rings, up the throne
            for (int ring = 1; ring <= rings(at); ring++) {
                double y = c.y + TyrantWheel.THRONE_UP * ring / (double) (RINGS + 1);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2.0 * k / 8.0 + at * 0.05;
                    level.sendParticles(TyrantRig.ARC, c.x + Math.cos(a) * 1.6, y, c.z + Math.sin(a) * 1.6, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        trips(level, c);
        if (at < LENGTH) return;
        at = -1;
        light(level);
        if (earths(tyrant.wheel().groundedCount())) grandEarthing(level, c);
        else discharge(level, c);
    }

    private void trips(ServerLevel level, Vec3 c) {
        TyrantWheel wheel = tyrant.wheel();
        if (tripTell > 0) {
            Vec3 s = TyrantWheel.stand(c, tripStand);
            level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), s.x, s.y + 1.5, s.z, 3, 0.6, 0.4, 0.6, 0.05);
            if (--tripTell > 0) return;
            if (wheel.grounded(tripStand)) {
                int with = wheel.partner(tripStand); // a wired pair trips together
                for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
                    if (wheel.onStand(c, tripStand, p)) tyrant.strike(p, Blow.TRIP, TRIP, s, 3.0);
                    else if (with >= 0 && wheel.onStand(c, with, p)) tyrant.strike(p, Blow.TRIP, TRIP, TyrantWheel.stand(c, with), 3.0);
                }
                wheel.kick(level, tripStand);
            }
            tripStand = -1;
            return;
        }
        for (int when : trips(com.cybersicilian.exile_frontier.boss.Resonance.dissonant(level.getServer()))) {
            if (at != when) continue;
            List<Integer> latched = new ArrayList<>();
            for (int i = 0; i < TyrantWheel.SPIRES; i++) if (wheel.grounded(i)) latched.add(i);
            if (latched.isEmpty()) return;
            tripStand = latched.get(tyrant.getRandom().nextInt(latched.size()));
            tripTell = TRIP_TELL;
            Vec3 s = TyrantWheel.stand(c, tripStand);
            tyrant.face(s);
            tyrant.act(Act.TRIP);
            TyrantRig.sound(level, s, TyrantRig.S_TRIP, 3.0F, 1.0F);
            new GroundMark(s.add(0.0, 1.0, 0.0), 1.5, TyrantRig.ARC).draw(level, 1.0);
        }
    }

    /** All six grounded: the charge goes to earth through every spire, and it falls. */
    private void grandEarthing(ServerLevel level, Vec3 c) {
        for (int i = 0; i < TyrantWheel.SPIRES; i++) {
            Vec3 foot = tyrant.foot(i);
            for (double y = 0.0; y <= ArcTyrantEntity.CAP_UP; y += 1.0) {
                level.sendParticles(TyrantRig.fx(TyrantRig.P_FLARE), foot.x, foot.y + y, foot.z, 1, 0.1, 0.1, 0.1, 0.0);
            }
            TyrantRig.sound(level, foot, TyrantRig.S_GRAND_EARTH, 6.0F, 0.8F + i * 0.04F);
        }
        BossImpact.shake(level, c, 40.0, 0.8F, 20);
        Vec3 foot = throneFoot();
        tyrant.act(Act.GRAND_FALL);
        tyrant.spin(TyrantRig.SPIN_NONE);
        tyrant.setState(2);
        tyrant.setPos(foot.x, foot.y, foot.z);
        tyrant.loseSegment();
        grand = GRAND_TICKS;
        in = EVERY;
        tyrant.attacks().holdEarthed(GRAND_TICKS); // it only lies there, then breaks free with its recoil
    }

    /** It rises from the Grand Earthing: the Ring Main relights and the breakers go live. */
    private void rise(ServerLevel level) {
        tyrant.wheel().latching(level, false);
        tyrant.wheel().dead(false); // its recoil, as any earthing's end, takes it back up its spire
    }

    /** Not all six: everything live discharges. Only a grounded stand is safe. */
    private void discharge(ServerLevel level, Vec3 c) {
        TyrantWheel wheel = tyrant.wheel();
        TyrantRig.sound(level, c, TyrantRig.S_DISCHARGE, 6.0F, 1.0F);
        BossImpact.shake(level, c, 40.0, 0.6F, 12);
        for (int i = 0; i < TyrantWheel.SPIRES; i++) {
            Vec3 foot = tyrant.foot(i);
            level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), foot.x, foot.y + 1.0, foot.z, 40, 2.0, 1.0, 2.0, 0.3);
        }
        for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
            if (!wheel.onGroundedStand(c, p)) tyrant.strike(p, Blow.DISCHARGE, DISCHARGE, p.position(), 0.0);
        }
        wheel.latching(level, false);
        wheel.dead(false);
        in = RETRY;
        tyrant.attacks().rideHome();
    }

    /** The charge is over, either way: the sky comes back. */
    private void light(ServerLevel level) {
        tyrant.setDark(false);
        sky.lift(level);
    }

    /** The fight is over or reset: no charge runs. */
    void cancel(ServerLevel level) {
        light(level);
        if (active() || grand > 0) {
            tyrant.wheel().latching(level, false);
            tyrant.wheel().dead(false);
        }
        at = -1;
        grand = 0;
        tripTell = 0;
        tripStand = -1;
    }

    void save(CompoundTag tag) {
        tag.putInt("CrownIn", in);
    }

    void load(CompoundTag tag) {
        if (tag.contains("CrownIn")) in = tag.getInt("CrownIn");
    }
}
