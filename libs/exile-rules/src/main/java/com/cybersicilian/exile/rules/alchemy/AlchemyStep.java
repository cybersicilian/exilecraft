package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One action at the cauldron (Alchemy tab, the rig): add a ground ingredient, stir with the paddle, ladle water,
 * pinch a salt, pump the bellows. A brew is its list of steps, which is also what a recipe card holds, so a brew
 * can always be rebuilt by replaying them. Steps encode to short strings for item data and save files.
 */
public sealed interface AlchemyStep {
    String encode();

    record Add(String ingredient, double grind) implements AlchemyStep {
        public String encode() { return "add:" + ingredient + ":" + num(grind); }
    }

    /** Distilled essence (#1819, alchemy.essences): moves straight along the ingredient's net vector without side drift. */
    record AddEssence(String ingredient) implements AlchemyStep {
        public String encode() { return "essence:" + ingredient; }
    }

    record Stir(double distance) implements AlchemyStep {
        public String encode() { return "stir:" + num(distance); }
    }

    /** Counter-stir (#1819, alchemy.counter_stir): stirs along the queued path's reversed legs. */
    record CounterStir(double distance) implements AlchemyStep {
        public String encode() { return "counter_stir:" + num(distance); }
    }

    record Ladle() implements AlchemyStep {
        public String encode() { return "ladle"; }
    }

    /** A salt carries its turn with it, so a replay never needs the salt table. */
    record Salt(String salt, double degrees) implements AlchemyStep {
        public String encode() { return "salt:" + salt + ":" + num(degrees); }
    }

    record Heat() implements AlchemyStep {
        public String encode() { return "heat"; }
    }

    /**
     * Parses an encoded step. Ingredient and salt ids may contain one colon (a namespace); the number is always
     * the last field.
     */
    static AlchemyStep decode(String s) {
        String t = s.trim();
        if (t.equals("ladle")) return new Ladle();
        if (t.equals("heat")) return new Heat();
        if (t.startsWith("stir:")) return new Stir(Double.parseDouble(t.substring(5)));
        if (t.startsWith("counter_stir:")) return new CounterStir(Double.parseDouble(t.substring(13)));
        if (t.startsWith("essence:")) return new AddEssence(t.substring(8));
        if (t.startsWith("add:") || t.startsWith("salt:")) {
            int first = t.indexOf(':');
            int last = t.lastIndexOf(':');
            if (last <= first) throw new IllegalArgumentException("bad step: " + s);
            String id = t.substring(first + 1, last);
            double v = Double.parseDouble(t.substring(last + 1));
            return t.startsWith("add:") ? new Add(id, v) : new Salt(id, v);
        }
        throw new IllegalArgumentException("bad step: " + s);
    }

    static List<String> encodeAll(List<AlchemyStep> steps) {
        List<String> out = new ArrayList<>(steps.size());
        for (AlchemyStep st : steps) out.add(st.encode());
        return out;
    }

    static List<AlchemyStep> decodeAll(List<String> encoded) {
        List<AlchemyStep> out = new ArrayList<>(encoded.size());
        for (String s : encoded) out.add(decode(s));
        return out;
    }

    private static String num(double v) {
        // Round-trips exactly: Double.toString is the shortest decimal that parses back to the same double.
        return Double.toString(v).toLowerCase(Locale.ROOT);
    }
}
