package com.cybersicilian.exile.rules.character;

import com.cybersicilian.exile.rules.body.Sickness;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a species, a flaw or a feat does to a character, as levers the game applies (docs/characters.md). Each lever is
 * general, so new species and traits are data: attribute modifiers, how fast each sickness sets in, how hard kinds of
 * damage land, named verbs that have their own code, and trait points for the creation budget.
 *
 * @param attributes  attribute modifiers held while the character has this
 * @param sickness    each sickness's exposure scale (0 = never sickens, 2 = twice as fast); absent means 1
 * @param damage      damage scales by damage type id or {@code #tag} (0 = immune)
 * @param verbs       named verbs with code of their own (e.g. {@code sinks}, {@code sun_fed})
 * @param traitPoints trait points this adds to the creation budget
 */
public record Effects(List<AttributeMod> attributes, Map<Sickness, Double> sickness, List<DamageScale> damage,
                      Set<String> verbs, int traitPoints) {
    /** How an attribute modifier adds up, named as the game's operations are. */
    public enum Operation { ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL }

    /** An attribute modifier: {@code attribute} is a registry id such as {@code minecraft:generic.scale}. */
    public record AttributeMod(String attribute, double amount, Operation operation) {}

    /** A damage scale: {@code damage} is a damage type id, or a damage type tag written {@code #ns:path}. */
    public record DamageScale(String damage, double scale) {
        public boolean isTag() { return damage.startsWith("#"); }

        /** The id or tag without its {@code #}. */
        public String id() { return isTag() ? damage.substring(1) : damage; }
    }

    public static final Effects NONE = new Effects(List.of(), Map.of(), List.of(), Set.of(), 0);

    public Effects {
        attributes = List.copyOf(attributes);
        sickness = sickness.isEmpty() ? Map.of() : Map.copyOf(new EnumMap<>(sickness));
        damage = List.copyOf(damage);
        verbs = Set.copyOf(verbs);
        for (Map.Entry<Sickness, Double> e : sickness.entrySet()) {
            if (e.getValue() < 0) throw new IllegalArgumentException("sickness scale below 0: " + e.getKey());
        }
        for (DamageScale d : damage) {
            if (d.scale() < 0) throw new IllegalArgumentException("damage scale below 0: " + d.damage());
        }
    }

    public boolean isEmpty() {
        return attributes.isEmpty() && sickness.isEmpty() && damage.isEmpty() && verbs.isEmpty() && traitPoints == 0;
    }

    /** Whether anything here acts in play (trait points only count at creation). */
    public boolean acts() {
        return !attributes.isEmpty() || !sickness.isEmpty() || !damage.isEmpty() || !verbs.isEmpty();
    }

    public boolean has(String verb) { return verbs.contains(verb); }

    /** The scale on exposure to {@code s}: 1 when nothing here names it. */
    public double sicknessScale(Sickness s) { return sickness.getOrDefault(s, 1.0); }

    /**
     * The scale on a hit, the product of every damage scale that matches: {@code isType} answers whether the hit's
     * damage type is the given id, {@code inTag} whether it is in the given tag.
     */
    public double damageScale(Predicate<String> isType, Predicate<String> inTag) {
        double scale = 1;
        for (DamageScale d : damage) {
            if (d.isTag() ? inTag.test(d.id()) : isType.test(d.id())) scale *= d.scale();
        }
        return scale;
    }

    /** Everything in {@code parts} at once: modifiers and damage scales listed, sickness scales multiplied, verbs joined. */
    public static Effects combine(Collection<Effects> parts) {
        List<AttributeMod> attrs = new ArrayList<>();
        Map<Sickness, Double> sick = new EnumMap<>(Sickness.class);
        List<DamageScale> dmg = new ArrayList<>();
        Set<String> verbs = new LinkedHashSet<>();
        int points = 0;
        for (Effects e : parts) {
            attrs.addAll(e.attributes);
            e.sickness.forEach((s, v) -> sick.merge(s, v, (a, b) -> a * b));
            dmg.addAll(e.damage);
            verbs.addAll(e.verbs);
            points += e.traitPoints;
        }
        return new Effects(attrs, sick, dmg, verbs, points);
    }
}
