package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.scene.V3;

import java.util.List;

/** Only these queries separate the practice range from the live world. Coordinates are in blocks, Y up. */
public interface FlightField {
    record Body(int id, V3 center, V3 velocity, double halfWidth, double halfHeight,
                double health, boolean hostile, boolean ally) {
        /** Swept point against an expanded body. A fast needle must not skip a narrow target. */
        double entry(V3 start, V3 end, double radius) {
            var offset = start.sub(center);
            var delta = end.sub(start);
            double near = 0, far = 1;
            for (int i = 0; i < 3; i++) {
                double p = i == 0 ? offset.x() : i == 1 ? offset.y() : offset.z();
                double d = i == 0 ? delta.x() : i == 1 ? delta.y() : delta.z();
                double half = radius + (i == 1 ? halfHeight : halfWidth);
                if (Math.abs(d) < 1e-8) {
                    if (Math.abs(p) > half) return Double.POSITIVE_INFINITY;
                    continue;
                }
                double a = (-half - p) / d, b = (half - p) / d;
                near = Math.max(near, Math.min(a,b));
                far = Math.min(far, Math.max(a,b));
                if (near > far) return Double.POSITIVE_INFINITY;
            }
            return near;
        }
    }

    /** A negative body id denotes a surface, with outward unit normal. */
    record Contact(int id, V3 point, V3 normal) {
        public boolean solid() { return id < 0; }
    }
    /** First solid contact along the segment, or null. Never load terrain to answer. */
    Contact wall(V3 from, V3 to);
    /** A bounded list of living, eligible bodies. The caller excludes its own caster. */
    List<Body> nearby(V3 at, double radius);
    /** False stops this path, including any secondary effects of the denied impact. */
    boolean resolve(Contact contact);
    default void pull(Body body, V3 impulse) {}
    default boolean loaded(V3 point) { return true; }
}
