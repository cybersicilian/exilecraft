package com.cybersicilian.exile.rules.keys;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The pack's key rules, in file order. A rule names bindings (exact names, or globs such as
 * {@code key.parcool.*}), says when they apply and how strongly they claim their key. The first rule naming a
 * binding is its rule; a binding no rule names keeps its mod's behaviour at priority 0.
 *
 * <p>Priorities by convention (the checker, not this class, enforces that no two live claims tie): 1 gear worn
 * all the time, 2 in the air, 3 falling, 4 holding a tool, 5 a tool's sub-mode, 6 riding a vehicle, 7 riding and
 * wearing that vehicle's gear.
 */
public record KeyRules(List<Rule> rules) {
    public static final KeyRules EMPTY = new KeyRules(List.of());

    public record Rule(List<String> bindings, KeyCondition when, int priority, String why) {
        public Rule {
            bindings = List.copyOf(bindings);
            if (priority < 1) throw new IllegalArgumentException("a rule's priority must be at least 1: " + bindings);
        }

        boolean names(String binding) {
            for (String b : bindings) {
                if (b.equals(binding)) return true;
                if (b.contains("*") && Pattern.matches(Pattern.quote(b).replace("*", "\\E.*\\Q"), binding)) return true;
            }
            return false;
        }
    }

    public KeyRules {
        rules = List.copyOf(rules);
    }

    /** The rule for a binding, or null when none names it. */
    public Rule forBinding(String binding) {
        for (Rule r : rules) if (r.names(binding)) return r;
        return null;
    }
}
