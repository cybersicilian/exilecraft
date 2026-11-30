package com.cybersicilian.exile.rules.scene;

/**
 * Where a scene stands: an origin and a facing (yaw in degrees, Minecraft's convention: 0 faces +z, 90 faces -x).
 * A scene's points are written in the frame's own axes, so one scene plays anywhere and facing any way:
 * {@code x} is to the right, {@code y} up and {@code z} forward.
 */
public record Frame(V3 origin, double yaw) {
    public V3 forward() {
        double r = Math.toRadians(yaw);
        return new V3(-Math.sin(r), 0, Math.cos(r));
    }

    public V3 right() {
        double r = Math.toRadians(yaw);
        return new V3(-Math.cos(r), 0, -Math.sin(r));
    }

    /** A point in the frame's axes, in the world's. */
    public V3 toWorld(V3 local) {
        return origin.add(right().scale(local.x())).add(new V3(0, local.y(), 0)).add(forward().scale(local.z()));
    }

    /** The same frame moved to a new origin (an anchor that walks), keeping its facing. */
    public Frame at(V3 newOrigin) { return new Frame(newOrigin, yaw); }
}
