package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumSet;
import java.util.Set;

/**
 * One slot's worth of magic in a deck (docs/progression/spellcraft.md, Cards and decks). A card is either a
 * {@link Payload}, which makes a spell go off, a {@link DeckCard}, which changes how the payloads after it go off, or a
 * {@link LogicCard}, which decides whether and from where they go off.
 * Cards carry only what the rules need; the spell itself (an Ars sentence, an Iron's spell id) stays with Exile Core.
 */
public sealed interface Card permits Card.Payload, DeckCard, LogicCard {

    /** A card that makes something go off when it's played. */
    sealed interface Payload extends Card permits Sentence, Named, Flask {
        /** This card's circle, 1 to 9 ({@link Circles}). */
        int circle();

        /** Native focus requirements. Utility spells and flasks can require no focus. */
        Set<School> schools();

        /** Local skill tags before appraisal. A flask is an item, not a spell. */
        default Set<School> schoolTags() {
            return this instanceof Sentence && schools().isEmpty() ? Set.of(School.ARTIFICE) : schools();
        }
    }

    /**
     * An Ars Nouveau sentence written onto a card: its highest glyph tier (1 to 3), how many inflections (augments)
     * it carries, and the schools of its words.
     */
    record Sentence(int highestTier, int inflections, Set<School> schools) implements Payload {
        public Sentence {
            if (highestTier < 1 || highestTier > 3) throw new IllegalArgumentException("glyph tier is 1 to 3");
            if (inflections < 0) throw new IllegalArgumentException("inflections can't be negative");
            schools = schools.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(schools));
        }

        @Override public int circle() { return Circles.ofSentence(highestTier, inflections); }
    }

    /**
     * An Iron's Spells spell written whole onto a card: its id, its school, the rarity at the level it's written
     * (0 common to 4 legendary) and whether that level is in the upper half of the rarity's levels.
     */
    record Named(String spellId, School school, int rarity, boolean upperHalf) implements Payload {
        public Named {
            if (rarity < 0 || rarity > 4) throw new IllegalArgumentException("rarity is 0 (common) to 4 (legendary)");
        }

        @Override public int circle() { return Circles.ofNamed(rarity, upperHalf); }

        @Override public Set<School> schools() { return Set.of(school); }
    }

    /** The Flask card: throws one charge of the caster's belt flask. Circle 1, no school (the liquid decides). */
    record Flask() implements Payload {
        @Override public int circle() { return 1; }

        @Override public Set<School> schools() { return Set.of(); }
    }
}
