package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.List;
import java.util.Set;

/**
 * One implant definition (Design tab: Body, movement and implants): the item that is the implant, the part kinds
 * that take it, the act it arrives in, and the attribute modifiers it writes while installed. The same record serves
 * Core's own implants, CelesTech's fork and Oritech's augments: they differ only in data.
 *
 * @param item      registry id of the item that installs it, e.g. {@code exile_core:servo}
 * @param parts     the part kinds that accept it
 * @param act       the act it arrives in (information for progression and the audits; not enforced here)
 * @param modifiers what it writes to the wearer
 */
public record ImplantSpec(String item, Set<BodyPart.Kind> parts, int act, List<Modifier> modifiers) {
    public ImplantSpec {
        parts = Set.copyOf(parts);
        modifiers = List.copyOf(modifiers);
    }

    /** How a modifier combines with the attribute (the same three as Minecraft's attribute operations). */
    public enum Op { ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL }

    /**
     * One attribute modifier: {@code attribute} is an attribute registry id. When {@code only} is not empty the
     * modifier applies only in parts of those kinds (a servo adds grip to an arm and stride to a leg).
     */
    public record Modifier(String attribute, double amount, Op op, Set<BodyPart.Kind> only) {
        public Modifier {
            only = Set.copyOf(only);
        }

        public boolean appliesTo(BodyPart part) { return only.isEmpty() || only.contains(part.kind); }
    }

    public boolean accepts(BodyPart part) { return parts.contains(part.kind); }

    /** The modifiers this implant writes when sitting in {@code part}. */
    public List<Modifier> modifiersFor(BodyPart part) {
        return modifiers.stream().filter(m -> m.appliesTo(part)).toList();
    }
}
