package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * How a hit reacts with the stains already on its target (docs/progression/spellcraft.md, Stains and liquids). A
 * reaction is a stain on the target plus what hits it (a school's words, or a stain being applied), and what happens.
 * The table is data: Exile Core reads {@code data/<ns>/exile/spellcraft/reactions/*.json} (Exile Core ships {@code exile_core:stains}) into {@link Rule}s, and
 * {@link #DEFAULT} is the table that file starts from (and what the tests check).
 */
public final class Reactions {
    private Reactions() {}

    /** Something extra the hit does, which Exile Core carries out in the world. */
    public enum Effect {
        /** Lightning jumps to the nearest other foe within a few blocks. */
        CHAIN,
        /** The target is stopped for a moment. */
        STUN,
        /** Steam: the target is blinded for a moment. */
        STEAM,
        /** A burst of fire around the target. */
        BURST,
        /** The fire spreads to creatures next to the target. */
        SPREAD,
        /** The target's freeze meter fills twice as fast from this hit. */
        DEEP_CHILL,
        /** Blood words cost the caster less against this target. */
        CHEAP_BLOOD,
        /** Holy words don't heal this target. */
        NO_HOLY_HEAL
    }

    /** What hits: a school's words, or a stain being put on (by a liquid, the weather, a coating). */
    public sealed interface Hit permits Hit.Words, Hit.Applied {
        record Words(School school) implements Hit {}

        record Applied(Stain stain) implements Hit {}
    }

    /**
     * One row of the table. When {@code on} is on the target and {@code hit} lands: damage is multiplied by
     * {@code damage}, the target loses {@code removes}, the hit's own stain is {@code blocked} or not, and
     * {@code effects} happen.
     */
    public record Rule(Stain on, Hit hit, float damage, Set<Stain> removes, boolean blocked, Set<Effect> effects) {
        public Rule {
            if (damage < 0) throw new IllegalArgumentException("damage multiplier can't be negative");
            removes = removes.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(removes));
            effects = effects.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(effects));
        }

        boolean matches(Set<Stain> stains, Hit h) {
            return stains.contains(on) && hit.equals(h);
        }
    }

    private static Rule words(Stain on, School s, float dmg, Set<Stain> removes, boolean blocked, Set<Effect> fx) {
        return new Rule(on, new Hit.Words(s), dmg, removes, blocked, fx);
    }

    private static Rule applied(Stain on, Stain s, Set<Stain> removes, boolean blocked, Set<Effect> fx) {
        return new Rule(on, new Hit.Applied(s), 1f, removes, blocked, fx);
    }

    /** The starting table (the design's Stains table). */
    public static final List<Rule> DEFAULT = List.of(
            words(Stain.WET, School.LIGHTNING, 1f, Set.of(), false, Set.of(Effect.CHAIN, Effect.STUN)),
            words(Stain.WET, School.FIRE, 0.5f, Set.of(Stain.WET), true, Set.of(Effect.STEAM)),
            words(Stain.WET, School.ICE, 1f, Set.of(), false, Set.of(Effect.DEEP_CHILL)),
            words(Stain.OILED, School.FIRE, 1.5f, Set.of(Stain.OILED), false, Set.of(Effect.BURST)),
            words(Stain.BURNING, School.EVOCATION, 1f, Set.of(), false, Set.of(Effect.SPREAD)),
            words(Stain.BURNING, School.ICE, 1f, Set.of(Stain.BURNING), true, Set.of(Effect.STEAM)),
            words(Stain.CHILLED, School.FIRE, 1f, Set.of(Stain.CHILLED), false, Set.of()),
            words(Stain.SHOCKED, School.LIGHTNING, 1f, Set.of(), false, Set.of(Effect.CHAIN)),
            words(Stain.BLOODY, School.BLOOD, 1f, Set.of(), false, Set.of(Effect.CHEAP_BLOOD)),
            words(Stain.CURSED, School.HOLY, 1f, Set.of(), false, Set.of(Effect.NO_HOLY_HEAL)),
            applied(Stain.BURNING, Stain.WET, Set.of(Stain.BURNING, Stain.OILED), false, Set.of(Effect.STEAM)),
            applied(Stain.OILED, Stain.WET, Set.of(Stain.OILED), false, Set.of()),
            applied(Stain.OILED, Stain.BURNING, Set.of(Stain.OILED), false, Set.of(Effect.BURST)),
            applied(Stain.WET, Stain.BURNING, Set.of(Stain.WET), true, Set.of(Effect.STEAM)));

    /** What one hit did: the damage after reactions, the stains the target has now, and the effects to carry out. */
    public record Outcome(float damage, Set<Stain> stains, Set<Effect> effects) {}

    /**
     * Resolve a hit on a target wearing {@code stains}. {@code undead}: hallowed undead take double from everything.
     * The hit's own stain (its school's, or the applied one) goes on unless a rule blocks it. Every matching rule
     * applies, in table order.
     */
    public static Outcome resolve(List<Rule> table, Set<Stain> stains, Hit hit, float damage, boolean undead) {
        EnumSet<Stain> now = stains.isEmpty() ? EnumSet.noneOf(Stain.class) : EnumSet.copyOf(stains);
        EnumSet<Effect> fx = EnumSet.noneOf(Effect.class);
        float dmg = damage;
        boolean blocked = false;
        for (Rule r : table) {
            if (!r.matches(stains, hit)) continue;
            dmg *= r.damage();
            now.removeAll(r.removes());
            blocked |= r.blocked();
            fx.addAll(r.effects());
        }
        if (undead && stains.contains(Stain.HALLOWED)) dmg *= 2f;
        if (!blocked) leaves(hit).ifPresent(now::add);
        return new Outcome(dmg, Set.copyOf(now), Set.copyOf(fx));
    }

    /** What a Bloody target's {@link Effect#CHEAP_BLOOD} does to a blood spell's Resonance cost. */
    public static final float CHEAP_BLOOD_COST = 0.5f;

    /**
     * Whether a hit would carry {@code fx}, without applying it: the readers that act before the hit lands (a cast's
     * cost, a heal) ask this of the target's stains.
     */
    public static boolean carries(List<Rule> table, Set<Stain> stains, Hit hit, Effect fx) {
        for (Rule r : table) if (r.matches(stains, hit) && r.effects().contains(fx)) return true;
        return false;
    }

    /** The stain a hit puts on. */
    public static Optional<Stain> leaves(Hit hit) {
        return switch (hit) {
            case Hit.Words w -> w.school().leaves();
            case Hit.Applied a -> Optional.of(a.stain());
        };
    }

    /** A heavy enough hit on a frozen creature shatters it: a quarter of its health or more in one blow. */
    public static boolean shatters(boolean frozen, float damage, float maxHealth) {
        return frozen && maxHealth > 0 && damage >= maxHealth / 4f;
    }
}
