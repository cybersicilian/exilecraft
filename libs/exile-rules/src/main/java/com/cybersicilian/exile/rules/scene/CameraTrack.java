package com.cybersicilian.exile.rules.scene;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * A scene's camera: keys in time, each a position and a point to look at (both in the scene's {@link Frame}) and a
 * field-of-view multiplier. Between keys the camera follows a Catmull-Rom curve through them, easing out of the first
 * key of a run and into its last; inside a run it keeps moving, so a dolly through several keys never stops at each.
 * <ul>
 *   <li>A key marked {@code cut} starts a new run: the camera jumps there instead of travelling.</li>
 *   <li>A key marked {@code eye} hands the view back to the player's own eyes until the next key (a scene can open
 *       in first person, as the Wake does inside the pod). The key after an eye key always starts a new run.</li>
 * </ul>
 * Before the first key, and after the last, the camera holds that key.
 */
public final class CameraTrack {
    /** One key. {@code pos} and {@code look} are ignored on an {@code eye} key. */
    public record Key(double t, V3 pos, V3 look, double fov, boolean cut, boolean eye) {
        public static Key eye(double t) { return new Key(t, V3.ZERO, V3.ZERO, 1.0, true, true); }

        public static Key at(double t, V3 pos, V3 look) { return new Key(t, pos, look, 1.0, false, false); }

        public Key asCut() { return new Key(t, pos, look, fov, true, eye); }

        public Key withFov(double f) { return new Key(t, pos, look, f, cut, eye); }
    }

    /** Where the camera is and what it looks at, in the frame's axes; {@code fov} multiplies the player's own. */
    public record Pose(V3 pos, V3 look, double fov) {}

    private final List<Key> keys;

    public CameraTrack(List<Key> keys) {
        List<Key> sorted = new ArrayList<>(keys);
        sorted.sort(Comparator.comparingDouble(Key::t));
        this.keys = List.copyOf(sorted);
    }

    public List<Key> keys() { return keys; }

    public boolean isEmpty() { return keys.isEmpty(); }

    /** The pose at time {@code t}, or empty while the player's own eyes have the view (or there are no keys). */
    public Optional<Pose> at(double t) {
        if (keys.isEmpty()) return Optional.empty();
        int i = segment(t);
        Key k1 = keys.get(i);
        if (k1.eye()) return Optional.empty();
        if (i == keys.size() - 1 || t <= k1.t()) return Optional.of(pose(k1));
        Key k2 = keys.get(i + 1);
        if (k2.eye() || k2.cut()) return Optional.of(pose(k1));
        double u = (t - k1.t()) / Math.max(1e-9, k2.t() - k1.t());
        boolean runStarts = runStart(i), runEnds = runEnd(i + 1);
        u = ease(u, runStarts, runEnds);
        // At a run's ends the missing neighbour is the next key reflected, so the curve leaves and arrives straight
        // and only ease() shapes the speed there.
        V3 p0 = runStarts ? reflect(k1.pos(), k2.pos()) : keys.get(i - 1).pos();
        V3 p3 = runEnds ? reflect(k2.pos(), k1.pos()) : keys.get(i + 2).pos();
        V3 l0 = runStarts ? reflect(k1.look(), k2.look()) : keys.get(i - 1).look();
        V3 l3 = runEnds ? reflect(k2.look(), k1.look()) : keys.get(i + 2).look();
        V3 pos = V3.catmullRom(p0, k1.pos(), k2.pos(), p3, u);
        V3 look = V3.catmullRom(l0, k1.look(), k2.look(), l3, u);
        return Optional.of(new Pose(pos, look, k1.fov() + (k2.fov() - k1.fov()) * u));
    }

    /** The index of the last key at or before {@code t} (0 before the first key). */
    private int segment(double t) {
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1).t() <= t) i++;
        return i;
    }

    /** Whether the run the camera travels in starts at key {@code i}. */
    private boolean runStart(int i) {
        Key k = keys.get(i);
        return i == 0 || k.cut() || keys.get(i - 1).eye();
    }

    /** Whether key {@code i} ends its run (nothing after it, or the next key cuts or hands back the view). */
    private boolean runEnd(int i) {
        if (i == keys.size() - 1) return true;
        Key next = keys.get(i + 1);
        return next.cut() || next.eye();
    }

    private static Pose pose(Key k) { return new Pose(k.pos(), k.look(), k.fov()); }

    /** {@code away} mirrored through {@code at}. */
    private static V3 reflect(V3 at, V3 away) { return at.scale(2).sub(away); }

    /**
     * Eases a segment's progress: a run's first segment starts at rest and leaves at full speed, its last arrives at
     * full speed and ends at rest, a one-segment run is a smoothstep, and the segments between are linear. Speeds
     * match where segments meet, so the camera never jerks inside a run.
     */
    static double ease(double u, boolean in, boolean out) {
        if (in && out) return u * u * (3 - 2 * u);
        if (in) return u * u * (2 - u);          // starts at rest, ends at speed 1 (derivative 1 at u = 1)
        if (out) return u * (1 + u - u * u);     // starts at speed 1, ends at rest
        return u;
    }
}
