package com.cybersicilian.exile_wilderness.entity.drift;

/** Pure route state for one Drift household. The caller checks the entire swept house volume before moving. */
public final class DriftRoute {
    public static final double MAX_STEP = 0.1;
    public static final double MAX_RANGE = 256;

    public enum Phase { HOME, OUTBOUND, VISITING, RETURNING }
    public record Point(double x, double y, double z) {
        public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
        public double distance(Point other) { return Math.hypot(Math.hypot(x - other.x, y - other.y), z - other.z); }
    }
    public record State(Point home, Point stop, Point position, Phase phase) {
        public State {
            if (home == null || stop == null || position == null || phase == null
                    || !home.finite() || !stop.finite() || !position.finite()
                    || home.distance(stop) > MAX_RANGE || home.distance(position) > MAX_RANGE + MAX_STEP) {
                throw new IllegalArgumentException("invalid Drift route");
            }
        }
    }

    private DriftRoute() {}

    public static State depart(State state) {
        return state.phase == Phase.HOME ? new State(state.home, state.stop, state.position, Phase.OUTBOUND) : state;
    }

    public static State returnHome(State state) {
        return state.phase == Phase.VISITING ? new State(state.home, state.stop, state.position, Phase.RETURNING) : state;
    }

    /** Unsafe or unloaded volume must be passed as false; a stopped route never advances. */
    public static State advance(State state, boolean clear) {
        if (!clear || (state.phase != Phase.OUTBOUND && state.phase != Phase.RETURNING)) return state;
        Point target = state.phase == Phase.OUTBOUND ? state.stop : state.home;
        double distance = state.position.distance(target);
        Phase arrived = state.phase == Phase.OUTBOUND ? Phase.VISITING : Phase.HOME;
        if (distance <= MAX_STEP) return new State(state.home, state.stop, target, arrived);
        double fraction = MAX_STEP / distance;
        Point p = new Point(state.position.x + (target.x - state.position.x) * fraction,
                state.position.y + (target.y - state.position.y) * fraction,
                state.position.z + (target.z - state.position.z) * fraction);
        return new State(state.home, state.stop, p, state.phase);
    }
}
