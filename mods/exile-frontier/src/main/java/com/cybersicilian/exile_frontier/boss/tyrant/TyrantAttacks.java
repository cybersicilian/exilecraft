package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import com.cybersicilian.exile_frontier.boss.tyrant.TyrantRig.Act;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Arc Tyrant's phase-one blows (docs/bosses/18-arc-tyrant.md § Attacks, #3105), each a tell first:
 * <ul>
 *   <li><b>Ride the Arc</b> (every {@link #JUMP_EVERY}): the stepped leader, a crooked blue-white line, grows from its
 *   cap to the cap of the spire nearest the hunted player over {@link TyrantRig#LEADER_TICKS}, while that spire's foot
 *   glows as a ring of radius 4. Then the return stroke and it is there. If a player stands at that spire's foot as the
 *   stroke comes (the plan's lineman at the breaker), it is <b>earthed</b>: it slides down the spire and lies clamped at
 *   its foot for {@link #EARTHED_TICKS}, taking half again, swatting and then recoiling back up. Otherwise,
 *   <b>Landfall</b>: the ring at the foot is struck. 25%.</li>
 *   <li><b>Busbar Lash</b> (every {@link #LASH_EVERY}, perched): an arm raised and a lane 2 wide and 18 long drawn from
 *   its spire's foot toward the hunted player (25); an arc runs the lane in 6 ticks. 20%.</li>
 *   <li><b>Spark Swat</b> (earthed, every 40): one claw drawn back with sparks between its prongs (15); a 90° cone 4
 *   deep before it. 20%. It turns only 3° a tick toward its mark, so the sides and back are safe.</li>
 *   <li><b>Recoil</b> (as the earthing ends): the crown relights and a whine rises (20); a pulse of radius 5 with 5
 *   blocks of knockback, and it rides back up its own spire. 15%.</li>
 * </ul>
 */
final class TyrantAttacks {
    /** Weights against the Landfall's damage (25%): the lash's 20%, the swat's 20%, the recoil's 15%. */
    static final float LANDFALL = 1.0F, LASH = 0.8F, SWAT = 0.8F, RECOIL = 0.6F;
    static final int JUMP_EVERY = 240, LASH_EVERY = 100, EARTHED_TICKS = 160, SWAT_EVERY = 40;
    static final double LANDFALL_RADIUS = 4.0, EARTH_REACH = 2.5, LASH_HALF = 1.0, LASH_LONG = 18.0, SWAT_DEEP = 4.0,
            RECOIL_RADIUS = 5.0;
    private static final float SWAT_TURN = 3.0F;

    /** Phases 2 and 3 (§ Phase 2, § Phase 3; #3146): jumps every 200 then 180, earthed 140 then 120. */
    static final int JUMP_EVERY_2 = 200, JUMP_EVERY_3 = 180, EARTHED_2 = 140, EARTHED_3 = 120;
    /** The Sag's lane (half width) and weight (30%); motes a live Landfall throws, and the cap on them. */
    static final double SAG_HALF = 1.0;
    static final float SAG = 1.2F;
    static final int MOTES = 2;

    private final ArcTyrantEntity tyrant;
    private final TyrantCharge charge;
    private int jumpIn = 120, lashIn = 60, earthedFor, swatIn;

    TyrantAttacks(ArcTyrantEntity tyrant) {
        this.tyrant = tyrant;
        this.charge = new TyrantCharge(tyrant);
    }

    private int jumpEvery() {
        int phase = tyrant.phase();
        return phase >= 3 ? JUMP_EVERY_3 : phase == 2 ? JUMP_EVERY_2 : JUMP_EVERY;
    }

    private int earthedTicks() {
        int phase = tyrant.phase();
        return phase >= 3 ? EARTHED_3 : phase == 2 ? EARTHED_2 : EARTHED_TICKS;
    }

    /** Lash lanes by phase, degrees off the line to the hunted: one, the Twin Lash's two, the Fan Lash's three. */
    private double[] lanes() {
        int phase = tyrant.phase();
        return phase >= 3 ? new double[]{-25.0, 0.0, 25.0} : phase == 2 ? new double[]{-20.0, 20.0} : new double[]{0.0};
    }

    /** Arc Motes allowed at once: 2, 4, 6 for one, four, eight players. */
    private int moteCap() {
        int n = tyrant.players(ArcTyrantEntity.PRESENT).size();
        return Math.min(6, 2 + 2 * ((Math.max(1, n) - 1) / 3));
    }

    private long now() {
        return tyrant.level().getGameTime();
    }

    /** Server: what it does this tick, perched or earthed. */
    void tick(ServerLevel level) {
        if (tyrant.phase() >= 3) charge.tick(level);
        if (tyrant.windingUp() || tyrant.riding()) return;
        if (tyrant.earthed()) {
            tickEarthed(level);
            return;
        }
        Player hunted = tyrant.hunted();
        if (hunted == null) return;
        tyrant.face(hunted.position());
        if (--jumpIn <= 0) {
            jumpIn = jumpEvery();
            ride(level, hunted);
        } else if (--lashIn <= 0) {
            lashIn = LASH_EVERY;
            lash(level, hunted);
        }
    }

    void tickHazards(ServerLevel level) {
        if (tyrant.tickCount % 4 == 0 && !tyrant.riding()) {
            level.sendParticles(TyrantRig.fx(TyrantRig.P_MOTE), tyrant.getX(), tyrant.getY() + 1.0, tyrant.getZ(), 1, 0.3, 0.6, 0.3, 0.0);
        }
    }

    void cancel() {
        charge.cancel();
        jumpIn = Math.max(jumpIn, 60);
        lashIn = Math.max(lashIn, 40);
    }

    void clear(ServerLevel level) {
        cancel();
        earthedFor = 0;
    }

    // ---- Ride the Arc ----

    private void ride(ServerLevel level, Player hunted) {
        int to = tyrant.nearestSpire(hunted.position()), was = tyrant.spire();
        Vec3 from = tyrant.position(), cap = tyrant.cap(to), foot = tyrant.foot(to);
        boolean sags = tyrant.phase() >= 2 && was != to;
        if (sags) { // the Sag: the leader drawn low along its chord, a lane 2 wide on the floor
            tyrant.windUp(TyrantRig.LEADER_TICKS, new GroundLane(tyrant.foot(was), foot, SAG_HALF, TyrantRig.ARC), () -> {});
        }
        tyrant.act(Act.LEADER);
        tyrant.spin(TyrantRig.SPIN_LEADER);
        TyrantRig.sound(level, from, TyrantRig.S_LEADER, 3.0F, 1.0F);
        Leader leader = new Leader(from.add(0.0, 1.0, 0.0), cap.add(0.0, 1.0, 0.0), tyrant.getRandom().nextLong());
        tyrant.windUp(TyrantRig.LEADER_TICKS, leader, () -> {});
        tyrant.windUp(TyrantRig.LEADER_TICKS, new GroundMark(foot, LANDFALL_RADIUS, TyrantRig.ARC), () -> {
            tyrant.setState(1); // gone into the arc: hidden for the stroke's blinding ticks
            tyrant.act(Act.RIDE);
            tyrant.windUp(TyrantRig.STROKE, null, () -> {
                tyrant.setState(0);
                stroke(level, to, sags ? was : -1);
            });
        });
    }

    /**
     * The return stroke: it is at spire {@code to}, earthed if someone holds its foot, else Landfall down it. From
     * phase 2 an unearthed stroke also sags along the chord from {@code sagFrom}'s foot (30%) and throws Arc Motes.
     */
    private void stroke(ServerLevel level, int to, int sagFrom) {
        Vec3 cap = tyrant.cap(to), foot = tyrant.foot(to);
        tyrant.setSpire(to);
        tyrant.setPos(cap.x, cap.y, cap.z);
        tyrant.spin(TyrantRig.SPIN_REST);
        TyrantRig.sound(level, cap, TyrantRig.S_STROKE, 5.0F, 1.0F);
        BossImpact.shake(level, foot, 24.0, 0.5F, 8);
        boolean held = tyrant.players(ArcTyrantEntity.PRESENT).stream()
                .anyMatch(p -> p.position().distanceTo(foot) <= EARTH_REACH);
        if (held) {
            earth(level, to);
            return;
        }
        if (sagFrom >= 0) sag(level, tyrant.foot(sagFrom), foot);
        tyrant.act(Act.LANDFALL);
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), foot.x, foot.y + 0.3, foot.z, 60, LANDFALL_RADIUS / 2, 0.2,
                LANDFALL_RADIUS / 2, 0.3);
        for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
            if (p.position().distanceTo(foot) <= LANDFALL_RADIUS && Math.abs(p.getY() - foot.y) < 3.0) {
                tyrant.strike(p, Blow.LANDFALL, LANDFALL, foot, 2.0);
            }
        }
        if (tyrant.phase() >= 2) { // a missed earthing throws ball lightning off the cap
            int room = moteCap() - ArcMote.count(level, tyrant, ArcTyrantEntity.PRESENT);
            for (int i = 0; i < Math.min(MOTES, room); i++) ArcMote.spark(level, tyrant, cap.add(i == 0 ? 0.8 : -0.8, 0.5, 0.0));
        }
    }

    /** The Sag: the stroke runs low along the floor from {@code a} to {@code b}, a lane 2 wide. */
    private void sag(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a).multiply(1.0, 0.0, 1.0);
        double len = d.length();
        if (len < 1.0E-3) return;
        Vec3 fwd = d.scale(1.0 / len);
        for (int i = 0; i <= (int) len; i++) {
            Vec3 s = a.add(fwd.scale(i));
            level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), s.x, s.y + 2.0, s.z, 2, 0.2, 0.2, 0.2, 0.05);
        }
        for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
            Vec3 o = p.position().subtract(a);
            double along = o.x * fwd.x + o.z * fwd.z, side = Math.abs(o.x * -fwd.z + o.z * fwd.x);
            if (along >= 0.0 && along <= len && side <= SAG_HALF && Math.abs(o.y) < 3.0) {
                tyrant.strike(p, Blow.SAG, SAG, p.position().subtract(fwd), 1.0);
            }
        }
    }

    private void earth(ServerLevel level, int at) {
        Vec3 foot = tyrant.foot(at);
        tyrant.act(Act.EARTHED_FALL);
        tyrant.spin(TyrantRig.SPIN_NONE);
        tyrant.setState(2);
        tyrant.setPos(foot.x, foot.y, foot.z);
        earthedFor = earthedTicks();
        swatIn = SWAT_EVERY;
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), foot.x, foot.y + 0.5, foot.z, 50, 1.0, 1.5, 1.0, 0.25);
    }

    // ---- earthed: the Spark Swat, then the Recoil ----

    private void tickEarthed(ServerLevel level) {
        Player hunted = tyrant.hunted();
        if (hunted != null) {
            float want = (float) (Math.atan2(hunted.getZ() - tyrant.getZ(), hunted.getX() - tyrant.getX()) * 57.29578) - 90.0F;
            float yaw = net.minecraft.util.Mth.approachDegrees(tyrant.getYRot(), want, SWAT_TURN);
            tyrant.setYRot(yaw);
            tyrant.setYBodyRot(yaw);
        }
        if (--earthedFor <= 0) {
            recoil(level);
            return;
        }
        if (--swatIn <= 0 && earthedFor > TyrantRig.SWAT_TELL + 6 && tyrant.limbs().can(tyrant.parts(), TyrantRig.SWAT)) {
            swatIn = SWAT_EVERY;
            swat(level);
        }
    }

    private void swat(ServerLevel level) {
        Vec3 at = tyrant.position();
        float yaw = tyrant.getYRot();
        tyrant.act(Act.SWAT);
        TyrantRig.sound(level, at, TyrantRig.S_SWAT, 2.5F, 1.2F);
        tyrant.windUp(TyrantRig.SWAT_TELL, new GroundArc(at, yaw, 0.0, SWAT_DEEP, 45.0, TyrantRig.ARC), () -> {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw);
            for (Player p : tyrant.players(SWAT_DEEP + 1.0)) {
                Vec3 d = p.position().subtract(at).multiply(1.0, 0.0, 1.0);
                if (d.length() <= SWAT_DEEP && d.normalize().dot(fwd) >= Math.cos(Math.toRadians(45.0))) {
                    tyrant.strike(p, Blow.SWAT, SWAT, at, 1.5);
                }
            }
        });
    }

    private void recoil(ServerLevel level) {
        Vec3 at = tyrant.position();
        tyrant.act(Act.RECOIL);
        TyrantRig.sound(level, at, TyrantRig.S_RECOIL, 3.0F, 0.8F);
        tyrant.windUp(TyrantRig.RECOIL_TELL, new GroundMark(at, RECOIL_RADIUS, TyrantRig.ARC), () -> {
            for (Player p : tyrant.players(RECOIL_RADIUS + 1.0)) {
                if (p.position().distanceTo(at) <= RECOIL_RADIUS) tyrant.strike(p, Blow.SWAT, RECOIL, at, 5.0);
            }
            level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), at.x, at.y + 1.0, at.z, 60, RECOIL_RADIUS / 2, 0.5,
                    RECOIL_RADIUS / 2, 0.35);
            rideHome();
        });
    }

    /** Back up its own spire to the cap, perched. */
    void rideHome() {
        Vec3 cap = tyrant.cap(tyrant.spire());
        tyrant.setState(0);
        tyrant.spin(TyrantRig.SPIN_REST);
        tyrant.setPos(cap.x, cap.y, cap.z);
        earthedFor = 0;
        jumpIn = Math.max(jumpIn, 80);
    }

    // ---- the Busbar Lash ----

    private void lash(ServerLevel level, Player hunted) {
        if (!tyrant.limbs().can(tyrant.parts(), TyrantRig.LASH)) return;
        if (!tyrant.director().admit(hunted.getUUID(), now(), TyrantRig.LASH_TELL + TyrantRig.LASH_RUN)) return;
        Vec3 from = tyrant.foot(tyrant.spire());
        Vec3 dir = hunted.position().subtract(from).multiply(1.0, 0.0, 1.0);
        Vec3 aim = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, tyrant.getYRot()) : dir.normalize();
        tyrant.act(Act.LASH);
        for (double turn : lanes()) laneLash(level, from, aim.yRot((float) Math.toRadians(turn)));
    }

    /** One busbar lane from {@code from} along {@code fwd}: drawn for the tell, then an arc runs it. */
    private void laneLash(ServerLevel level, Vec3 from, Vec3 fwd) {
        Vec3 to = from.add(fwd.scale(LASH_LONG));
        TyrantRig.sound(level, from, TyrantRig.S_BUSBAR, 3.0F, 1.0F);
        tyrant.windUp(TyrantRig.LASH_TELL, new GroundLane(from, to, LASH_HALF, TyrantRig.ARC), () -> {
            for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
                Vec3 d = p.position().subtract(from);
                double along = d.x * fwd.x + d.z * fwd.z, side = Math.abs(d.x * -fwd.z + d.z * fwd.x);
                if (along >= 0.0 && along <= LASH_LONG && side <= LASH_HALF && Math.abs(d.y) < 3.0) {
                    tyrant.strike(p, Blow.LASH, LASH, p.position().subtract(fwd), 1.0);
                }
            }
            for (int i = 0; i <= 18; i++) {
                Vec3 s = from.add(fwd.scale(LASH_LONG * i / 18.0));
                level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), s.x, s.y + 0.4, s.z, 2, 0.2, 0.3, 0.2, 0.05);
            }
        });
    }

    /**
     * The stepped leader: a crooked line from {@code from} to {@code to} that grows with the tell, the same steps on
     * every client (its seed), each step a little bright knot of sparks.
     */
    record Leader(Vec3 from, Vec3 to, long seed) implements GroundTell {
        private static final int STEPS = 24;

        @Override
        public void draw(ServerLevel level, double progress) {
            RandomSource random = RandomSource.create(seed);
            Vec3 at = from;
            int shown = (int) Math.ceil(STEPS * progress);
            for (int i = 1; i <= shown; i++) {
                Vec3 straight = from.add(to.subtract(from).scale(i / (double) STEPS));
                Vec3 kink = straight.add((random.nextDouble() - 0.5) * 1.6, (random.nextDouble() - 0.5) * 1.2,
                        (random.nextDouble() - 0.5) * 1.6);
                Vec3 next = i == STEPS ? to : kink;
                for (int k = 0; k < 3; k++) {
                    Vec3 p = at.add(next.subtract(at).scale(k / 3.0));
                    level.sendParticles(TyrantRig.ARC, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
                at = next;
            }
        }
    }
}
