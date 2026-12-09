package com.cybersicilian.exile.rules.world;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongToDoubleFunction;

/**
 * What a chunk's air is made of (#977): the {@link AirModel}'s one number split into compounds, each with its own
 * consequence elsewhere (soot slows crops, sulphur dioxide feeds acid rain, mercury and arsenic build up in food). A
 * source emits its {@link Mix}; each compound is then stepped as its own {@link AirModel} map with the same spread and
 * decay, the land under a cell taking from each compound in proportion to its share, and a scrubber taking from each
 * the same way. So the compounds always add up to about the total air, and a chunk's {@link #shares} say what it is
 * made of. Plain data in, plain data out.
 */
public final class AirMix {
    private AirMix() {}

    /** The compounds smoke carries. */
    public enum Compound {
        SULPHUR_DIOXIDE, CARBON_DIOXIDE, SOOT, MERCURY, ARSENIC;

        /** Its id in data files: {@code sulphur_dioxide}. */
        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Compound> byId(String id) {
            for (Compound c : values()) if (c.id().equals(id)) return Optional.of(c);
            return Optional.empty();
        }
    }

    /** A source's makeup: each compound's share of what it emits, summing to 1. */
    public record Mix(Map<Compound, Double> shares) {
        /** Burning with no row of its own: wood-like smoke, mostly carbon dioxide with some soot. */
        public static final Mix DEFAULT = of(Map.of(Compound.CARBON_DIOXIDE, 0.7, Compound.SOOT, 0.3));

        public Mix {
            shares = Map.copyOf(shares);
        }

        /** Weights normalised to shares; negative weights count as 0, and all-zero weights give {@link #DEFAULT}. */
        public static Mix of(Map<Compound, Double> weights) {
            double sum = 0;
            for (double w : weights.values()) sum += Math.max(0, w);
            if (sum <= 0) return DEFAULT;
            Map<Compound, Double> out = new EnumMap<>(Compound.class);
            for (Map.Entry<Compound, Double> e : weights.entrySet()) if (e.getValue() > 0) out.put(e.getKey(), e.getValue() / sum);
            return new Mix(out);
        }

        public double share(Compound c) { return shares.getOrDefault(c, 0.0); }
    }

    /** An emission split by its source's mix (an amount of 0 or less splits into nothing). */
    public static Map<Compound, Double> split(double amount, Mix mix) {
        Map<Compound, Double> out = new EnumMap<>(Compound.class);
        if (amount <= 0) return out;
        mix.shares().forEach((c, s) -> out.put(c, amount * s));
        return out;
    }

    /** Each compound's share of a cell's air (empty when the cell holds none). */
    public static Map<Compound, Double> shares(Map<Compound, Map<Long, Double>> air, long cell) {
        Map<Compound, Double> out = new EnumMap<>(Compound.class);
        double sum = 0;
        for (Map.Entry<Compound, Map<Long, Double>> e : air.entrySet()) {
            double v = e.getValue().getOrDefault(cell, 0.0);
            if (v > 0) { out.put(e.getKey(), v); sum += v; }
        }
        if (sum <= 0) return Map.of();
        final double total = sum;
        out.replaceAll((c, v) -> v / total);
        return out;
    }

    /**
     * One step of every compound. {@code emitted} is each compound's emission per step per cell (positive only);
     * {@code scrubbed} is the air scrubbers take per step per cell (positive), shared over the compounds by their
     * shares in the cell before the step; {@code absorbed} is the land's per step, shared by the compounds' shares once
     * the air has spread. Neither input map is modified; a compound with no air left anywhere is dropped.
     */
    public static Map<Compound, Map<Long, Double>> step(Map<Compound, Map<Long, Double>> air,
            Map<Compound, Map<Long, Double>> emitted, Map<Long, Double> scrubbed, LongToDoubleFunction absorbed,
            AirModel.Params p) {
        Map<Compound, Map<Long, Double>> in = new EnumMap<>(Compound.class);
        for (Compound c : Compound.values()) {
            Map<Long, Double> e = new HashMap<>(emitted.getOrDefault(c, Map.of()));
            for (Map.Entry<Long, Double> s : scrubbed.entrySet()) {
                double share = shares(air, s.getKey()).getOrDefault(c, 0.0);
                if (share > 0) e.merge(s.getKey(), -s.getValue() * share, Double::sum);
            }
            if (!e.isEmpty()) in.put(c, e);
        }
        Map<Compound, Map<Long, Double>> moved = new EnumMap<>(Compound.class);
        for (Compound c : Compound.values()) {
            Map<Long, Double> cur = air.getOrDefault(c, Map.of()), e = in.getOrDefault(c, Map.of());
            if (!cur.isEmpty() || !e.isEmpty()) moved.put(c, AirModel.step(cur, e, k -> 0, new AirModel.Params(p.halfLifeSeconds(), p.stepSeconds(), p.spread(), 0)));
        }
        // The land takes its share after spreading and before decay, as AirModel does: (x - a) * r = x * r - a * r.
        double r = p.retained();
        Map<Compound, Map<Long, Double>> out = new EnumMap<>(Compound.class);
        Map<Long, Map<Compound, Double>> after = new HashMap<>();
        for (Map.Entry<Compound, Map<Long, Double>> m : moved.entrySet()) {
            Map<Long, Double> next = new HashMap<>();
            for (Map.Entry<Long, Double> v : m.getValue().entrySet()) {
                double share = after.computeIfAbsent(v.getKey(), k -> shares(moved, k)).getOrDefault(m.getKey(), 0.0);
                double left = v.getValue() - Math.max(0, absorbed.applyAsDouble(v.getKey())) * r * share;
                if (left > p.prune() && left > 0) next.put(v.getKey(), left);
            }
            if (!next.isEmpty()) out.put(m.getKey(), next);
        }
        return out;
    }
}
