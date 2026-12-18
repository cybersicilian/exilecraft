package com.cybersicilian.exile.rules.gadget;

/** A vector in blocks, for the gadgets' motion rules ({@link Wings}, {@link Jetpacks}, {@link Hooks}). */
public record V(double x, double y, double z) {
    public static final V ZERO = new V(0, 0, 0);

    public V add(V o) { return new V(x + o.x, y + o.y, z + o.z); }

    public V sub(V o) { return new V(x - o.x, y - o.y, z - o.z); }

    public V scale(double k) { return new V(x * k, y * k, z * k); }

    public double dot(V o) { return x * o.x + y * o.y + z * o.z; }

    public double length() { return Math.sqrt(dot(this)); }

    /** This vector at length 1, or zero when it has none. */
    public V unit() {
        double l = length();
        return l < 1e-9 ? ZERO : scale(1 / l);
    }
}
