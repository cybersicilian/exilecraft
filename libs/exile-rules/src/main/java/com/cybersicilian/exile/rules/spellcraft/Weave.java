package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.JudgeService;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Ordered strands. Each nested ward encloses everything below it up to the next strand.
 * Only leaves can point at a book slot. No recursive calls or unbounded repetitions. */
public record Weave(int source, List<Strand> strands) {
    public enum Ward { MONSTER, GROUND, RAIN, NIGHT, BURNING, WOUNDED, LIVING, SKY }
    public enum Vessel { AMBER, RAIN, BLOOD }
    public record Signs(boolean monster, boolean ground, boolean rain, boolean night, boolean burning,
                        boolean wounded, boolean living, boolean sky, int drops, int wounds) {
        boolean admits(Ward ward) {
            return switch (ward) {
                case MONSTER -> monster;
                case GROUND -> ground;
                case RAIN -> rain;
                case NIGHT -> night;
                case BURNING -> burning;
                case WOUNDED -> wounded;
                case LIVING -> living;
                case SKY -> sky;
            };
        }
    }
    public record Strand(List<Ward> wards, Vessel vessel, int limit, int seal) {
        public Strand {
            wards = List.copyOf(wards);
            Objects.requireNonNull(vessel);
            if (wards.size() > 3 || new HashSet<>(wards).size() != wards.size() ||
                    limit < 1 || limit > 3 || seal < 0 || seal >= 10) throw new IllegalArgumentException();
        }
        public int count(Signs signs) {
            int stored = switch (vessel) {
                case AMBER -> limit;
                case RAIN -> signs.drops();
                case BLOOD -> signs.wounds();
            };
            return Math.clamp(stored, 0, limit);
        }
        public boolean impossible() {
            return wards.contains(Ward.GROUND) && (wards.contains(Ward.MONSTER) || wards.contains(Ward.LIVING)
                    || wards.contains(Ward.BURNING) || wards.contains(Ward.WOUNDED));
        }
    }
    public Weave {
        strands = List.copyOf(strands);
        if (source < 0 || source >= 10 || strands.isEmpty() || strands.size() > 3
                || strands.stream().anyMatch(s -> s.seal == source)) throw new IllegalArgumentException();
    }
    public int match(Signs signs) {
        for (int i = 0; i < strands.size(); i++)
            if (strands.get(i).wards.stream().allMatch(signs::admits)) return i;
        return -1;
    }
    public boolean shadowed(int i) {
        for (int n = 0; n < i; n++) if (strands.get(i).wards.containsAll(strands.get(n).wards)) return true;
        return false;
    }
    /** Each option and potential repetition multiplies the premium. Restrictive wards are free.
     * 50 more base Resonance or four extra circles doubles the premium. Bounded before conversion. */
    public int fee(int index, int appraisal, int carrier, int seal, int circle) {
        double power = (Math.max(0L, (long)carrier + seal - 50) / 50.0) + Math.max(0, circle - 1) / 4.0;
        double flexibility = (strands.size()-1) * 0.75 + (strands.get(index).limit-1) * 0.5;
        return (int)Math.ceil(4 * StrictMath.pow(2, Math.min(16, power + flexibility))) + Math.clamp(appraisal,-1,1);
    }
    /** Stable versioned form for item data and the network. */
    public String encode() {
        var b = new StringBuilder("1" + source);
        for (var s : strands) {
            b.append('/').append(s.seal).append(s.limit).append(s.vessel.name().charAt(0));
            for (var w : s.wards) b.append((char)('a' + w.ordinal()));
        }
        return b.toString();
    }
    public static Optional<Weave> decode(String raw) {
        if (!raw.matches("1[0-9](/[0-9][1-3][ARB][a-h]{0,3}){1,3}")) return Optional.empty();
        var rows = new ArrayList<Strand>();
        try {
            for (var s : raw.substring(3).split("/")) {
                var wards = s.substring(3).chars().mapToObj(c -> Ward.values()[c-'a']).toList();
                var vessel = switch (s.charAt(2)) {case 'R' -> Vessel.RAIN; case 'B' -> Vessel.BLOOD; default -> Vessel.AMBER;};
                rows.add(new Strand(wards, vessel, s.charAt(1)-'0', s.charAt(0)-'0'));
            }
            return Optional.of(new Weave(raw.charAt(1)-'0', rows));
        } catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
    /** Only bounded server-generated spell facts. Empty means the rules stand. */
    public static CompletableFuture<Optional<Integer>> appraise(JudgeService judge, String facts) {
        try {
            return judge.ask("spellforge_resonance", facts, Map.of("surcharge", Set.of("lower", "fair", "raise")))
                .thenApply(result -> result.flatMap(map -> Optional.ofNullable(
                    Map.of("lower", -1, "fair", 0, "raise", 1).get(map.getOrDefault("surcharge", "")))))
                .exceptionally(failure -> Optional.empty());
        } catch (RuntimeException unavailable) { return CompletableFuture.completedFuture(Optional.empty()); }
    }
}
