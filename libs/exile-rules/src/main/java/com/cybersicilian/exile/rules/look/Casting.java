package com.cybersicilian.exile.rules.look;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * How a crowd is cast from a {@link LookKit}: how often each skin tone, eye, part and colour is met among people nobody
 * built (townsfolk, travellers). One person's look is drawn from their seed alone, and each choice from its own roll,
 * so they always look the same and a new slot or part of another slot changes nothing else about them.
 *
 * <p>A map weighs what it names and leaves out the rest; where it names nothing a person could have (another species'
 * tones, a slot it doesn't speak of), everything they could have is as likely as anything else. Tables merge, the later
 * entry winning. Pure: ids only.
 *
 * @param tones weights by skin tone
 * @param eyes  weights by eye colour
 * @param slots weights within a slot
 * @param grown what only grown people have: a slot ("beard"), a part ("hair/receding") or a colour ("hair#grey")
 */
public record Casting(Map<String, Integer> tones, Map<String, Integer> eyes, Map<String, Slot> slots, Set<String> grown) {
    public static final Casting EMPTY = new Casting(Map.of(), Map.of(), Map.of(), Set.of());

    /** A weight for each body. */
    public record Weight(int slender, int broad) {
        int on(boolean slenderBody) { return slenderBody ? slender : broad; }
    }

    /** How often a slot is filled (0 to 100) on each body, with which parts, in which colours. */
    public record Slot(Weight chance, Map<String, Weight> parts, Map<String, Integer> colours) {
        public Slot {
            parts = Map.copyOf(parts);
            colours = Map.copyOf(colours);
        }
    }

    public Casting {
        tones = Map.copyOf(tones);
        eyes = Map.copyOf(eyes);
        slots = Map.copyOf(slots);
        grown = Set.copyOf(grown);
    }

    public Casting merge(Casting o) {
        Set<String> all = new HashSet<>(grown);
        all.addAll(o.grown);
        return new Casting(joined(tones, o.tones), joined(eyes, o.eyes), joined(slots, o.slots), all);
    }

    /** The look of a person of a species, from their seed; the own skin when the kit has nothing for the species. */
    public Appearance cast(LookKit kit, String species, boolean slender, boolean child, long seed) {
        LookKit.Tone tone = choose(kit.tones(species), t -> tones.getOrDefault(t.id(), 0), mix(seed, "tone"));
        if (tone == null) return Appearance.OWN;
        LookKit.Swatch eye = choose(kit.eyes(tone), s -> eyes.getOrDefault(s.id(), 0), mix(seed, "eyes"));
        Appearance a = new Appearance(false, slender, tone.id(), eye == null ? "" : eye.id(), Map.of());
        for (LookKit.Slot slot : kit.slots()) {
            if (child && grown.contains(slot.id())) continue;
            Pick pick = pick(kit, slot, species, slender, child, tone, seed);
            if (!pick.isNone()) a = a.with(slot.id(), pick);
        }
        return a;
    }

    private Pick pick(LookKit kit, LookKit.Slot slot, String species, boolean slender, boolean child, LookKit.Tone tone, long seed) {
        Slot cast = slots.get(slot.id());
        int chance = cast != null ? cast.chance.on(slender) : slot.required() ? 100 : slender ? slot.slender() : slot.broad();
        if (mix(seed, slot.id()) % 100 >= chance) return Pick.NONE;
        LookKit.Part part = choose(allowed(kit.parts(slot.id(), species), child, p -> slot.id() + "/" + p.id()),
                p -> cast == null ? 0 : cast.parts.getOrDefault(p.id(), NEVER).on(slender), mix(seed, slot.id() + "/part"));
        if (part == null) return Pick.NONE;
        boolean follows = !slot.follows().isEmpty() && (cast == null || cast.colours.isEmpty());
        if (follows || !part.coloured()) return new Pick(part.id(), "");
        LookKit.Swatch colour = choose(allowed(kit.colours(slot, tone), child, s -> slot.id() + "#" + s.id()),
                s -> cast == null ? 0 : cast.colours.getOrDefault(s.id(), 0), mix(seed, slot.id() + "/colour"));
        return new Pick(part.id(), colour == null ? "" : colour.id());
    }

    private <T> List<T> allowed(List<T> from, boolean child, Function<T, String> id) {
        return child ? from.stream().filter(t -> !grown.contains(id.apply(t))).toList() : from;
    }

    private static final Weight NEVER = new Weight(0, 0);

    /** A weighted choice: all alike when none of them weighs anything; null from nothing. */
    public static <T> T choose(List<T> from, ToIntFunction<T> weight, long roll) {
        if (from.isEmpty()) return null;
        long total = 0;
        for (T t : from) total += Math.max(0, weight.applyAsInt(t));
        if (total == 0) return from.get((int) (roll % from.size()));
        long left = roll % total;
        for (T t : from) {
            left -= Math.max(0, weight.applyAsInt(t));
            if (left < 0) return t;
        }
        throw new AssertionError("weights changed while they were added up");
    }

    /** A well-mixed number, never negative, from a seed and what it is for (SplitMix64's finaliser). */
    public static long mix(long seed, String what) {
        long z = seed + what.hashCode() * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return (z ^ (z >>> 31)) >>> 1;
    }

    private static <V> Map<String, V> joined(Map<String, V> a, Map<String, V> b) {
        Map<String, V> out = new HashMap<>(a);
        out.putAll(b);
        return out;
    }
}
