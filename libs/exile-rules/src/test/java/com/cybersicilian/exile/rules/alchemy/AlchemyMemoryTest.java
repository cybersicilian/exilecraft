package com.cybersicilian.exile.rules.alchemy;

import static com.cybersicilian.exile.rules.alchemy.AlchemyCauldronTest.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** #1220: brews are remembered by base and effects, a better one replaces the old, bookmarks pick what to repeat. */
class AlchemyMemoryTest {
    private static AlchemyRecipeCard card(String map, String... effects) {
        return new AlchemyRecipeCard(map, List.of(new AlchemyStep.Add("north5", 1), new AlchemyStep.Heat()),
                BrewKind.DRAUGHT, List.of(effects));
    }

    private static AlchemyCauldron northDraught() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        stirAll(c);
        heatFull(c);
        return c;
    }

    @Test
    void aBrewIsRememberedOnceAndRepeatsTheSame() {
        AlchemyMemory m = new AlchemyMemory();
        AlchemyCauldron c = northDraught();
        assertEquals(AlchemyMemory.Outcome.NEW, m.remember(c));
        assertEquals(AlchemyMemory.Outcome.KEPT, m.remember(c), "the same brew again changes nothing");
        AlchemyMemory.Recipe r = m.get(AlchemyMemory.key("water", List.of("north_draught"))).orElseThrow();
        assertEquals(1.0, r.accuracy(), 1e-9);
        assertFalse(r.bookmarked());
        assertEquals(c.result(), r.card().repeat(WATER, CFG, AlchemySkill.Brewer.of(1), ALL::get).result(),
                "the remembered card repeats to the same brew");
    }

    @Test
    void sludgeAndEmptyCauldronsAreNotRemembered() {
        AlchemyMemory m = new AlchemyMemory();
        AlchemyCauldron c = fresh(1);
        assertEquals(AlchemyMemory.Outcome.NOT_A_RECIPE, m.remember(c));
        c.add(SOUTHWEST, 1);
        stirAll(c);
        assertEquals(AlchemyMemory.Outcome.NOT_A_RECIPE, m.remember(c));
        assertTrue(m.isEmpty());
    }

    @Test
    void aBetterBrewReplacesTheOldAndKeepsItsBookmark() {
        AlchemyMemory m = new AlchemyMemory();
        AlchemyRecipeCard rough = card("water", "north_draught");
        assertEquals(AlchemyMemory.Outcome.NEW, m.remember(rough, 0.4));
        String key = AlchemyMemory.key("water", List.of("north_draught"));
        assertTrue(m.bookmark(key, true));
        AlchemyRecipeCard fine = new AlchemyRecipeCard("water", List.of(new AlchemyStep.Add("north5", 0.5)), BrewKind.DRAUGHT,
                List.of("north_draught"));
        assertEquals(AlchemyMemory.Outcome.KEPT, m.remember(fine, 0.3), "a worse brew is not remembered");
        assertEquals(AlchemyMemory.Outcome.KEPT, m.remember(fine, 0.4), "nor an equal one");
        assertEquals(AlchemyMemory.Outcome.BETTER, m.remember(fine, 0.9));
        AlchemyMemory.Recipe r = m.get(key).orElseThrow();
        assertEquals(fine, r.card());
        assertTrue(r.bookmarked(), "the ribbon stays on the better recipe");
        assertEquals(1, m.all().size());
    }

    @Test
    void keysAreByBaseAndEffectSetSoCompoundsAndOtherBasesAreTheirOwn() {
        AlchemyMemory m = new AlchemyMemory();
        m.remember(card("water", "a"), 0.5);
        m.remember(card("water", "b", "a"), 0.5);
        m.remember(card("oil", "a"), 0.5);
        assertEquals(3, m.all().size());
        assertEquals(AlchemyMemory.key("water", List.of("a", "b")), AlchemyMemory.key("water", List.of("b", "a")));
        assertEquals(Set.of("a", "b"), m.effectsOn("water"));
        assertEquals(Set.of("a"), m.effectsOn("oil"));
        assertTrue(m.effectsOn("milk").isEmpty());
    }

    @Test
    void bookmarksAreForTheirBaseOnlyAndTheFirstMakeableIsChosen() {
        AlchemyMemory m = new AlchemyMemory();
        AlchemyRecipeCard a = card("water", "a"), b = card("water", "b"), oil = card("oil", "c");
        m.remember(a, 0.5);
        m.remember(b, 0.5);
        m.remember(oil, 0.5);
        assertFalse(m.bookmark("water/zzz", true), "no such recipe");
        assertTrue(m.bookmarks("water").isEmpty());
        m.bookmark(a.mapId() + "/a", true);
        m.bookmark("water/b", true);
        m.bookmark("oil/c", true);
        assertEquals(List.of(a, b), m.bookmarks("water").stream().map(AlchemyMemory.Recipe::card).toList());
        assertEquals(List.of(oil), m.bookmarks("oil").stream().map(AlchemyMemory.Recipe::card).toList());
        assertEquals(a, m.firstMakeable("water", x -> true).orElseThrow().card());
        assertEquals(b, m.firstMakeable("water", x -> x != a).orElseThrow().card(), "the first you carry the makings for");
        assertTrue(m.firstMakeable("water", x -> false).isEmpty());
        m.bookmark("water/a", false);
        assertEquals(List.of(b), m.bookmarks("water").stream().map(AlchemyMemory.Recipe::card).toList());
    }

    @Test
    void restoringPutsSavedRecipesBack() {
        AlchemyMemory m = new AlchemyMemory();
        AlchemyMemory.Recipe r = new AlchemyMemory.Recipe(card("water", "a"), 0.7, true);
        m.restore(r);
        assertEquals(r, m.get("water/a").orElseThrow());
        assertEquals(List.of(r), m.bookmarks("water"));
    }
}
