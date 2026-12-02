package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The ball a layer's noise is read on (docs/globe.md § Generated on the sphere): its radius and its orientation in
 * noise space. The sphere point a map column stands for ({@link SphereField#point}) has the Foundry's pole along +Y;
 * the ball turns it so that pole points along {@code (px, py, pz)}, the shortest turn that does. A turn is an isometry,
 * so every field stays as uniform on the ball as before: the orientation only chooses which part of the noise the world
 * reads, as a seed does (#1673: BallOrientation picks it per seed so each ring keeps the flat map's share of sea).
 * The map's own geometry (rings, distances, drainage) never sees it. (px, py, pz) is the unit direction the Foundry's
 * pole points along; (0, 1, 0) reads the ball unturned.
 */
public record Ball(double radius, double px, double py, double pz) {
    /** The fields as data, so a moved router can be written out: the radius and, when turned, the pole. */
    public static final MapCodec<Ball> MAP = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.DOUBLE.fieldOf("sphere_radius").forGetter(Ball::radius),
            Codec.DOUBLE.optionalFieldOf("pole_x", 0.0).forGetter(Ball::px),
            Codec.DOUBLE.optionalFieldOf("pole_y", 1.0).forGetter(Ball::py),
            Codec.DOUBLE.optionalFieldOf("pole_z", 0.0).forGetter(Ball::pz)
    ).apply(i, Ball::new));

    public Ball {
        double n = Math.sqrt(px * px + py * py + pz * pz);
        if (!(n > 0)) {
            throw new IllegalArgumentException("a ball's pole needs a direction");
        }
        px /= n;
        py /= n;
        pz /= n;
    }

    /** The ball of this radius, unturned. */
    public static Ball of(double radius) {
        return new Ball(radius, 0, 1, 0);
    }

    /** The same ball turned so the Foundry's pole points along (x, y, z). */
    public Ball pointing(double x, double y, double z) {
        return new Ball(radius, x, y, z);
    }

    /** True when the ball reads unturned. */
    public boolean unturned() {
        return px == 0 && pz == 0 && py > 0;
    }

    /** The turned sphere point a map column stands for ({@link SphereField#point}, then {@link #turn}). */
    public double[] point(double x, double z) {
        return turn(SphereField.point(x, z, radius));
    }

    /** Where a surface noise read lands on this ball ({@link SphereField#read}, turned). */
    public double[] read(double x, double y, double z, double scale) {
        return SphereField.lift(point(x / scale, z / scale), radius, scale, y);
    }

    /**
     * Turns a point by the shortest rotation taking +Y to the pole: R = I + [w]x + [w]x^2 / (1 + py), w = Y x pole.
     * Its length is kept, so {@link SphereField#lift} and {@link SphereField#sample} read along the turned direction.
     */
    public double[] turn(double[] p) {
        if (unturned()) {
            return p;
        }
        if (py <= -1 + 1e-12) { // the pole turned right round: half a turn about X
            return new double[] {p[0], -p[1], -p[2]};
        }
        double f = 1 / (1 + py);
        double x = p[0];
        double y = p[1];
        double z = p[2];
        return new double[] {
                (1 - px * px * f) * x + px * y - px * pz * f * z,
                -px * x + py * y - pz * z,
                -px * pz * f * x + pz * y + (1 - pz * pz * f) * z};
    }
}
