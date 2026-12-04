package com.cybersicilian.exile.rules.keys;

import com.cybersicilian.exile.rules.keys.KeyWorld.Hand;
import com.cybersicilian.exile.rules.keys.KeyWorld.Slot;
import java.util.List;

/**
 * When a key binding applies: holding a tool, wearing a piece of gear, riding a vehicle, in the air, with a screen
 * open, while another key is held, or any combination. Conditions are values (records), so two rules can be compared
 * and {@link #disjoint} can prove that two bindings sharing a key are never live together.
 */
public sealed interface KeyCondition {
    boolean test(KeyWorld w);

    record Always() implements KeyCondition {
        public boolean test(KeyWorld w) { return true; }
    }

    record Holding(Hand hand, IdPattern items) implements KeyCondition {
        public boolean test(KeyWorld w) { return w.holding(hand, items); }
    }

    record Wearing(Slot slot, IdPattern items) implements KeyCondition {
        public boolean test(KeyWorld w) { return w.wearing(slot, items); }
    }

    record Riding(IdPattern vehicles) implements KeyCondition {
        public boolean test(KeyWorld w) { return w.riding(vehicles); }
    }

    record Airborne() implements KeyCondition {
        public boolean test(KeyWorld w) { return w.airborne(); }
    }

    record Falling() implements KeyCondition {
        public boolean test(KeyWorld w) { return w.falling(); }
    }

    record InScreen() implements KeyCondition {
        public boolean test(KeyWorld w) { return w.inScreen(); }
    }

    record Held(String binding) implements KeyCondition {
        public boolean test(KeyWorld w) { return w.held(binding); }
    }

    record Not(KeyCondition of) implements KeyCondition {
        public boolean test(KeyWorld w) { return !of.test(w); }
    }

    record All(List<KeyCondition> of) implements KeyCondition {
        public All { of = List.copyOf(of); }

        public boolean test(KeyWorld w) {
            for (KeyCondition c : of) if (!c.test(w)) return false;
            return true;
        }
    }

    record Any(List<KeyCondition> of) implements KeyCondition {
        public Any { of = List.copyOf(of); }

        public boolean test(KeyWorld w) {
            for (KeyCondition c : of) if (c.test(w)) return true;
            return false;
        }
    }

    KeyCondition ALWAYS = new Always();

    /**
     * True when no moment can satisfy both. Conservative: false means "might overlap". Proven cases: a condition and
     * its negation; falling and not airborne; the same hand (or armour slot) holding two literal item sets with no
     * id in common (or in mods that differ); two vehicles of different mods; and any conjunction containing one such pair.
     */
    static boolean disjoint(KeyCondition a, KeyCondition b) {
        if (a instanceof All all) return all.of().stream().anyMatch(c -> disjoint(c, b));
        if (b instanceof All) return disjoint(b, a);
        if (a instanceof Any any) return any.of().stream().allMatch(c -> disjoint(c, b));
        if (b instanceof Any) return disjoint(b, a);
        if (a instanceof Not n && n.of().equals(b) || b instanceof Not m && m.of().equals(a)) return true;
        if (a instanceof Falling && b instanceof Not n && n.of() instanceof Airborne) return true;
        if (b instanceof Falling && a instanceof Not n && n.of() instanceof Airborne) return true;
        if (a instanceof Holding h && b instanceof Holding g)
            return h.hand() == g.hand() && h.hand() != Hand.EITHER && h.items().disjointFrom(g.items());
        if (a instanceof Riding h && b instanceof Riding g) return h.vehicles().disjointFrom(g.vehicles());
        if (a instanceof Wearing h && b instanceof Wearing g)
            return h.slot() == g.slot() && h.slot() != Slot.ANY && h.items().disjointFrom(g.items());
        return false;
    }
}
