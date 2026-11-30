package com.cybersicilian.exile.rules.scene;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A value a scene moves over time, such as a fade to black or frost on the glass: a list of steps, each starting at
 * a time and going from one value to another over a length. The value at any time is the latest step's, so a
 * later step takes over from where it says, not from where the last one was. Before the first step the value is 0.
 */
public final class Ramp {
    /** From {@code from} to {@code to} over {@code length} ticks starting at {@code t}; a length of 0 jumps. */
    public record Step(double t, double from, double to, double length) {}

    public static final Ramp NONE = new Ramp(List.of());

    private final List<Step> steps;

    public Ramp(List<Step> steps) {
        List<Step> sorted = new ArrayList<>(steps);
        sorted.sort(Comparator.comparingDouble(Step::t));
        this.steps = List.copyOf(sorted);
    }

    public boolean isEmpty() { return steps.isEmpty(); }

    public double at(double t) {
        Step now = null;
        for (Step s : steps) {
            if (s.t() > t) break;
            now = s;
        }
        if (now == null) return 0.0;
        if (now.length() <= 0) return now.to();
        double u = Math.min(1.0, (t - now.t()) / now.length());
        u = u * u * (3 - 2 * u);
        return now.from() + (now.to() - now.from()) * u;
    }
}
