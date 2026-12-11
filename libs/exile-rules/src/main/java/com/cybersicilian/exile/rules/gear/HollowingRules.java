package com.cybersicilian.exile.rules.gear;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure rules for Gear Hollowing (#3244; docs/progression/design-calls-endgame-1211.md § 1): an irreversible gamble on
 * an Apotheosis-affixed item done at a Haunt's heart. Outcomes and weights come from a data table
 * ({@code data/exile_tinkers/exile_tinkers/hollowing.json}).
 *
 * <p>Pure: no Minecraft classes.
 */
public final class HollowingRules {
    public static final float DEFAULT_OVERCAP_BONUS = 0.25f;
    public static final int DEFAULT_MAX_SOCKETS = 4;

    private HollowingRules() {}

    /** The four irreversible outcomes of Hollowing an affixed item. */
    public enum Outcome {
        /** One existing affix is pushed past its normal rarity cap. */
        OVERCAP,
        /** One extra gem socket is opened on the item (even past the normal sigil cap). */
        ADD_SOCKET,
        /** One existing affix is torn away from the item. */
        STRIP_AFFIX,
        /** The item is hollowed dry and sealed: no further changes ever. */
        SEALED;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Outcome> byId(String id) {
            if (id == null) return Optional.empty();
            String k = id.trim().toLowerCase(Locale.ROOT);
            for (Outcome o : values()) if (o.id().equals(k)) return Optional.of(o);
            return Optional.empty();
        }
    }

    /**
     * Weighted outcome table loaded from data.
     *
     * @param weights      non-negative weight per outcome
     * @param overcapBonus fractional boost past cap applied by {@link Outcome#OVERCAP} (e.g. {@code 0.25} = +25%)
     * @param maxSockets   hard socket cap beyond which {@link Outcome#ADD_SOCKET} will not roll
     */
    public record Table(Map<Outcome, Integer> weights, float overcapBonus, int maxSockets) {
        public static final Table DEFAULT = new Table(
                Map.of(Outcome.OVERCAP, 25, Outcome.ADD_SOCKET, 25, Outcome.STRIP_AFFIX, 25, Outcome.SEALED, 25),
                DEFAULT_OVERCAP_BONUS, DEFAULT_MAX_SOCKETS);

        public Table {
            EnumMap<Outcome, Integer> copy = new EnumMap<>(Outcome.class);
            for (Outcome o : Outcome.values()) copy.put(o, Math.max(0, weights.getOrDefault(o, 0)));
            weights = Map.copyOf(copy);
            overcapBonus = Math.max(0.0f, overcapBonus);
            maxSockets = Math.max(1, maxSockets);
        }

        public int weight(Outcome outcome) { return weights.getOrDefault(outcome, 0); }

        /**
         * Rolls one outcome for an item given a uniform roll in {@code [0, 1)}, whether it has affixes, and its
         * current socket count. Outcomes that cannot apply ({@code OVERCAP}/{@code STRIP_AFFIX} with no affixes, or
         * {@code ADD_SOCKET} at or above {@code maxSockets}) are excluded from the weight sum; if no positive weight
         * remains, falls back to {@link Outcome#SEALED}.
         */
        public Outcome roll(double unitRoll, boolean hasAffixes, int currentSockets) {
            int total = 0;
            int[] eligible = new int[Outcome.values().length];
            for (Outcome o : Outcome.values()) {
                int w = eligible(o, hasAffixes, currentSockets) ? weight(o) : 0;
                eligible[o.ordinal()] = w;
                total += w;
            }
            if (total <= 0) return Outcome.SEALED;
            double target = Math.max(0.0, Math.min(0.999999999, unitRoll)) * total;
            double acc = 0.0;
            for (Outcome o : Outcome.values()) {
                int w = eligible[o.ordinal()];
                if (w <= 0) continue;
                acc += w;
                if (target < acc) return o;
            }
            return Outcome.SEALED;
        }

        public boolean eligible(Outcome o, boolean hasAffixes, int currentSockets) {
            return switch (o) {
                case OVERCAP, STRIP_AFFIX -> hasAffixes;
                case ADD_SOCKET -> currentSockets < maxSockets;
                case SEALED -> true;
            };
        }
    }

    /** Parses a hollowing table JSON object; missing fields fall back to {@link Table#DEFAULT}. */
    public static Table parse(String json) {
        Object root = Json.parse(json);
        if (!(root instanceof Map<?, ?> m)) throw new IllegalArgumentException("hollowing table: not an object");
        float bonus = num(m.get("overcap_bonus"), DEFAULT_OVERCAP_BONUS);
        int maxSockets = Math.max(1, Math.round(num(m.get("max_sockets"), DEFAULT_MAX_SOCKETS)));
        EnumMap<Outcome, Integer> weights = new EnumMap<>(Outcome.class);
        for (Outcome o : Outcome.values()) weights.put(o, Table.DEFAULT.weight(o));
        Object rawOutcomes = m.get("outcomes");
        if (rawOutcomes instanceof Map<?, ?> om) {
            for (Map.Entry<?, ?> entry : om.entrySet()) {
                Outcome.byId(String.valueOf(entry.getKey())).ifPresent(o ->
                        weights.put(o, Math.max(0, Math.round(num(entry.getValue(), 0)))));
            }
        }
        return new Table(weights, bonus, maxSockets);
    }

    private static float num(Object v, float fallback) {
        return v instanceof Number n ? n.floatValue() : fallback;
    }
}
