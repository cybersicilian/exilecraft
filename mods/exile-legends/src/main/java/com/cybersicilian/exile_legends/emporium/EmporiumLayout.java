package com.cybersicilian.exile_legends.emporium;

/** Three pairs flank the till. Four wider bays line each side gallery. Coordinates are in world space. */
final class EmporiumLayout {
    private EmporiumLayout() {}
    static final int PADS = 14, FRONT = 6, CASES = 5;
    static final double CENTRE = .5, STEP = 1.61, FIRST = 1.43;
    static int side(int i) { return i % 2 == 0 ? -1 : 1; }
    static double x(int i) {
        return CENTRE + side(i) * (i < FRONT ? FIRST + i / 2 * STEP : 10.94);
    }
    static double z(int i) { return i < FRONT ? -1.47 : -.25 + (i - FRONT) / 2 * 1.50; }
    static float yaw(int i) { return i < FRONT ? 0 : 90 * side(i); }
    static int nearest(double x, double z) {
        if (Math.abs(x-CENTRE) >= 10) {
            int bay = (int)Math.round((z + .25) / 1.5);
            return bay < 0 || bay >= 4 ? -1 : FRONT + bay * 2 + (x < CENTRE ? 0 : 1);
        }
        double d = x - CENTRE;
        int pair = (int)Math.round((Math.abs(d) - FIRST) / STEP);
        return pair < 0 || pair >= FRONT / 2 ? -1 : pair * 2 + (d < 0 ? 0 : 1);
    }
    static double frame(int index) { return CENTRE + (index - CASES / 2) * 1.62; }
}
