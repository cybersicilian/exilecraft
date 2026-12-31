package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.JudgeService;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static com.cybersicilian.exile.rules.spellcraft.School.*;
import static com.cybersicilian.exile.rules.spellcraft.SchoolTree.Gift.*;
import static org.junit.jupiter.api.Assertions.*;

class SchoolTreeTest {
    private static final SpellTags.Recipe FIREBALL =
            new SpellTags.Recipe(List.of("irons_spellbooks:fireball"), Set.of(FIRE));

    @Test void everySchoolHasTwoCompletePaths() {
        assertEquals(10, School.values().length);
        for (School s : School.values()) {
            var tree = SchoolTree.of(s);
            assertNotEquals(tree.first().name(), tree.second().name());
            var tags = new SpellTags(Set.of(s), "ward");
            for (boolean second : List.of(false, true)) {
                var path = second ? tree.second() : tree.first();
                var ordered = List.of(tree.root(), path.adept(), path.expert(), tree.crown());
                for (var rank : Mastery.Rank.values()) {
                    var m = Mastery.none().add(s, rank.marks());
                    var gifts = SchoolTree.active(m, tags, second ? Set.of(s) : Set.of());
                    assertEquals(rank.ordinal(), gifts.size());
                    assertEquals(Set.copyOf(ordered.subList(0, rank.ordinal())), gifts);
                }
            }
        }
    }

    @Test void allLinksRequireTwoTrainedTagsAndSupplyAnExtraPerk() {
        assertEquals(10, SchoolTree.LINKS.size());
        Set<Set<School>> pairs = new HashSet<>();
        for (var link : SchoolTree.LINKS) {
            var pair = Set.of(link.left(), link.right());
            assertTrue(pairs.add(pair));
            var partial = Mastery.none().add(link.left(), 400).add(link.right(), 399);
            assertFalse(link.matches(partial, pair));
            var trained = partial.add(link.right(), 1);
            assertFalse(link.matches(trained, Set.of(link.left())));
            assertFalse(link.matches(trained, Set.of(link.right())));
            assertTrue(link.matches(trained, pair));
            for (var choice : List.of(pair, Set.of(link.left()), Set.of(link.right()), Set.<School>of())) {
                for (School s : pair) assertFalse(SchoolTree.of(s).unlocked(Mastery.Rank.MASTER, choice.contains(s))
                        .contains(link.gift()), link.name());
                assertTrue(SchoolTree.active(trained, new SpellTags(pair, "control"), choice).contains(link.gift()));
            }
        }
        for (School s : School.values()) assertEquals(2, pairs.stream().filter(pair -> pair.contains(s)).count());
    }

    @Test void jevTagsDriveThermalShockAndItsDuration() {
        JudgeService judge = (question, facts, schema) -> {
            assertEquals("spell_tags", question);
            assertTrue(facts.contains("irons_spellbooks:fireball"));
            assertEquals(10, schema.get("school").size());
            return CompletableFuture.completedFuture(Optional.of(Map.of("school", "ice", "function", "control")));
        };
        var tagged = FIREBALL.appraise(judge).join().orElseThrow();
        assertEquals(Set.of(FIRE, ICE), tagged.schools());
        var trained = Mastery.none().add(FIRE, 400).add(ICE, 400);
        assertFalse(SchoolTree.active(trained, FIREBALL.local(), Set.of()).contains(DRAIN));
        assertTrue(SchoolTree.active(trained, tagged, Set.of()).contains(DRAIN));
        assertEquals(120, SchoolTree.duration(DRAIN, tagged));
        assertEquals(80, SchoolTree.duration(DRAIN, FIREBALL.local()));
    }

    @Test void fallbackIncludesNeutralSpellsWithoutChangingFocusOrFlasks() {
        var sentence = new Card.Sentence(1, 0, Set.of());
        assertTrue(sentence.schools().isEmpty());
        assertEquals(Set.of(ARTIFICE), sentence.schoolTags());
        assertEquals(sentence.circle(), Mastery.none().cast(sentence).marks(ARTIFICE));
        assertTrue(new Card.Flask().schoolTags().isEmpty());
        var recipe = new SpellTags.Recipe(List.of("addon:build"), Set.of());
        for (JudgeService judge : List.<JudgeService>of(JudgeService.NONE,
                (q, f, s) -> { throw new IllegalStateException(); },
                (q, f, s) -> CompletableFuture.failedFuture(new RuntimeException()),
                (q, f, s) -> CompletableFuture.completedFuture(Optional.of(Map.of("school","bogus","function","ward")))))
            assertEquals(Set.of(ARTIFICE), recipe.appraise(judge).join().orElseGet(recipe::local).schools());
        assertTrue(recipe.resolve(Map.of("school", "ice")).isEmpty());
        assertTrue(recipe.resolve(Map.of("school", "ice", "function", "execute")).isEmpty());
        assertEquals(Set.of(ARTIFICE, ICE), recipe.resolve(Map.of("school","ice","function","ward")).orElseThrow().schools());
    }

    @Test void mixedToolSpellsKeepTheirArtificeTagWhenAppraised() {
        var recipe = new SpellTags.Recipe(List.of("ars_nouveau:glyph_break", "ars_nouveau:glyph_freeze"), Set.of(ICE));
        assertEquals(Set.of(ARTIFICE, ICE), recipe.local().schools());
        var tags = recipe.resolve(Map.of("school", "fire", "function", "attack")).orElseThrow();
        assertEquals(Set.of(ARTIFICE, ICE, FIRE), tags.schools());
        assertEquals(Set.of(ICE), recipe.nativeSchools());
    }

    @Test void keysDependOnOrderAndNativeSchoolsAndRejectFreeText() {
        var a = new SpellTags.Recipe(List.of("ars:a","ars:b"), Set.of(FIRE, ICE));
        var b = new SpellTags.Recipe(List.of("ars:b","ars:a"), Set.of(FIRE, ICE));
        assertNotEquals(a.key(), b.key());
        assertNotEquals(a.key(), new SpellTags.Recipe(a.parts(), Set.of(ICE)).key());
        assertEquals(a.key(), new SpellTags.Recipe(a.parts(), Set.of(ICE, FIRE)).key());
        for (var parts : List.of(List.of("user spell!"), Collections.nCopies(65, "x"))) {
            var bad = new SpellTags.Recipe(parts, Set.of());
            assertTrue(bad.appraise((q, f, s) -> fail("Invalid recipe sent")).join().isEmpty());
            assertFalse(bad.local().schools().isEmpty());
        }
    }

    @Test void traditionThresholdsAndChoiceAreIndependent() {
        var m = Mastery.none().swear(ARTIFICE, 50).add(ARTIFICE, 200).add(ICE, 200);
        var tags = new SpellTags(Set.of(ARTIFICE, ICE), "utility");
        assertEquals(Set.of(HASTE, GLIDE, THAW), SchoolTree.active(m, tags, Set.of(ARTIFICE)));
        assertEquals(Set.of(HASTE, SIGHT, THAW), SchoolTree.active(m, tags, Set.of(ICE)));
    }
}
