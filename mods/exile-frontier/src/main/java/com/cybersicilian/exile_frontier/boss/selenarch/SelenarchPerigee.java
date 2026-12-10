package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Perigee, the set piece at 30% (docs/bosses/26-selenarch.md § The memorable moment): it climbs the observatory's half
 * dome and stands on the great telescope's gimbal, every horn ring blazing. The telescope tips under it, a beam of
 * starlight from the Lodestar strikes the dome, and it launches: one Bound across the Shelf whose shadow covers a
 * third of the mesa, drawn for {@link #TELL} ticks. The landing breaks the centre into a bowl that tilts toward the
 * Lip ({@link SelenarchShelf#bowl}), and from then on the bowl slides everything in it outward.
 *
 * <p>Off the Shelf (an Air Lure opened elsewhere) there is no dome: it gathers where it stands and comes down on the
 * centre in the same Bound, as slice 1 did.
 */
final class SelenarchPerigee {
    /** The climb onto the gimbal, the Bound's whole tell from the gimbal, and its time in the air. */
    static final int CLIMB = 30, TELL = 80, FLIGHT = 36;
    /** The landing's shadow (a third of the mesa's area), the climb's and the Bound's rise. */
    static final double RADIUS = 16.0, CLIMB_RISE = 6.0, RISE = 14.0;

    private final SelenarchEntity ram;

    SelenarchPerigee(SelenarchEntity ram) {
        this.ram = ram;
    }

    /** Starts the set piece. */
    void start(ServerLevel level) {
        ram.charge().stop();
        SelenarchShelf shelf = ram.shelf();
        if (!shelf.present()) {
            ram.director().admit(null, level.getGameTime(), TELL);
            ram.attacks().leap(level, ram.ground(ram.centre()), TELL - FLIGHT, FLIGHT, RISE, RADIUS, 1.0F);
            return;
        }
        ram.director().admit(null, level.getGameTime(), CLIMB + TELL);
        Vec3 gimbal = shelf.gimbal();
        ram.face(gimbal);
        ram.act(Act.BOUND_WINDUP);
        ram.fly(new Leap(ram.position(), gimbal, CLIMB, CLIMB_RISE), () -> onGimbal(level));
    }

    /** On the gimbal: the rings blaze, the telescope tips, the starlight strikes, and the Bound is drawn. */
    private void onGimbal(ServerLevel level) {
        SelenarchShelf shelf = ram.shelf();
        Vec3 land = ram.ground(ram.centre());
        ram.face(land);
        ram.act(Act.FLARE); // the rear and the blazing horns (#2426: a longer gimbal clip)
        Vec3 horns = ram.position().add(0.0, ram.getBbHeight(), 0.0);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), horns.x, horns.y, horns.z, 80, 1.6, 0.8, 1.6, 0.06);
        SelenarchRig.sound(level, horns, SelenarchRig.S_RING, 5.0F, 0.6F);
        beam(level, shelf.star(), horns);
        BossImpact.shake(level, ram.position(), 56.0, 0.5F, 30);
        ram.windUp(TELL, new GroundMark(land, RADIUS, SelenarchRig.DUST), () -> {});
        ram.windUp(TELL - FLIGHT, null, () -> ram.fly(new Leap(ram.position(), land, FLIGHT, RISE), () -> {
            ram.attacks().slam(level, ram.position(), RADIUS, 1.0F, true);
            shelf.bowl(level);
        }));
    }

    /** The Lodestar's starlight, from the crater floor to the dome. */
    private static void beam(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 run = to.subtract(from);
        int steps = (int) Math.ceil(run.length() / 0.8);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.add(run.scale(i / (double) steps));
            level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
    }
}
