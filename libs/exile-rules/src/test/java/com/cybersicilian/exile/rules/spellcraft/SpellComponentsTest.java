package com.cybersicilian.exile.rules.spellcraft;

import static com.cybersicilian.exile.rules.spellcraft.LogicCard.Kind.*;
import static com.cybersicilian.exile.rules.spellcraft.Subject.Ground;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SpellComponentsTest {
    private static final Card.Sentence TOUCH = new Card.Sentence(1, 0, Set.of());
    private static final Card.Sentence LEAP = new Card.Sentence(1, 0, Set.of());
    private static final LogicCard CROP = new LogicCard(WHEN, Check.RIPE_CROP, false, 1);

    private static Subject animal(Stain... stains) {
        return Subject.of(new Subject.Creature(false, false, false, false, false, 0.4f, Set.of(stains), true));
    }

    private static Deck deck(Card... cards) { return Deck.of(List.of(cards), 1, Optional.empty(), false, 31); }

    @Test void whenConsumesOneWholeUnitAndLeavesTheNextDrawAlone() {
        var first = deck(CROP, DeckCard.TWIN, TOUCH, TOUCH, LEAP).cast();
        var branch = assertInstanceOf(Shot.Branch.class, first.shot().orElseThrow());
        assertTrue(branch.otherwise().isEmpty());
        assertInstanceOf(Shot.Together.class, branch.then());
        assertEquals(List.of(TOUCH, TOUCH), branch.payloads());
        assertEquals(3, Circles.ofShot(branch));
        assertFalse(first.recharge());
        assertEquals(4, first.after().cursor());
        assertSame(LEAP, first.after().cast().shot().orElseThrow().payloads().getFirst());
        assertTrue(deck(CROP).cast().shot().isEmpty());
        assertTrue(deck(CROP, TOUCH).cast().recharge());
        var wrapped = deck(TOUCH, CROP).at(1, 0).cast();
        assertTrue(wrapped.recharge());
        assertEquals(new Shot.Branch(CROP, new Shot.Leaf(TOUCH), Optional.empty()), wrapped.shot().orElseThrow());
    }

    @Test void seekThenWhenKeepsTheSoughtSubjectAndHasNoFallback() {
        var seek = new LogicCard(SEEK, Check.ANIMAL, false, 1);
        var when = CROP.withCheck(Check.WOUNDED);
        var shot = deck(seek, when, TOUCH).cast().shot().orElseThrow();
        assertEquals(new Shot.Seek(seek, new Shot.Branch(when, new Shot.Leaf(TOUCH), Optional.empty())), shot);
        assertEquals(3, Circles.ofShot(shot));
        assertTrue(seek.passes(animal()) && when.passes(animal()));
        assertFalse(Check.ANIMAL.passes(Subject.of(new Subject.Creature(false, false, true,
                false, false, 0.3f, Set.of())), false));
    }

    @Test void testsDistinguishEveryStainEvenWhenSeveralArePresent() {
        for (var stain : Stain.values()) {
            var c = Check.valueOf(stain.name());
            assertEquals(Check.Group.STAIN, c.group());
            for (var actual : Stain.values()) {
                var target = animal(actual);
                assertTrue(Check.STAINED.passes(target, false));
                assertEquals(stain == actual, c.passes(target, false));
                assertEquals(stain != actual, c.passes(target, true));
            }
            assertTrue(c.passes(animal(), true));
            assertFalse(c.passes(Subject.of(Set.of(Ground.ORE)), true));
        }
        assertTrue(Check.WET.passes(animal(Stain.WET, Stain.OILED), false));
        assertTrue(Check.OILED.passes(animal(Stain.WET, Stain.OILED), false));
        assertFalse(Check.STAINED.passes(animal(), false));
    }

    @Test void cropFluidAndPowerHaveDistinctMeanings() {
        var growing = Subject.of(Set.of(Ground.GROWING_CROP));
        assertTrue(Check.GROWING_CROP.passes(growing, false));
        assertFalse(Check.RIPE_CROP.passes(growing, false));
        assertFalse(Check.GROWING_CROP.passes(Subject.of(Set.of(Ground.RIPE_CROP)), false));
        var water = Subject.of(Set.of(Ground.LIQUID, Ground.WATER, Ground.LOG));
        assertTrue(Check.WATER.passes(water, false));
        assertTrue(Check.LOG.passes(water, false));
        assertTrue(Check.LIQUID.passes(water, false));
        assertFalse(Check.LAVA.passes(water, false));
        assertTrue(Check.LAVA.passes(Subject.of(Set.of(Ground.LAVA, Ground.LIQUID)), false));
        assertTrue(Check.POWERED.passes(Subject.of(Set.of(Ground.POWERED)), false));
        assertTrue(Check.POWERED.passes(Subject.of(Set.of(Ground.UNPOWERED)), true));
        assertFalse(Check.POWERED.passes(water, true));
        for (var check : Check.values()) {
            var wrong = check.ofGround() ? animal() : water;
            assertFalse(check.passes(wrong, true));
            assertFalse(check.passes(wrong, false));
        }
    }

    @Test void thePickerCannotChangeACardFamilyOrSkipAnAct() {
        var branch = LogicCard.blank(BRANCH);
        assertTrue(branch.canWrite(CROP));
        assertTrue(CROP.canWrite(branch));
        assertEquals(6, CROP.openAct());
        for (var k : LogicCard.Kind.values()) {
            var original = LogicCard.blank(k);
            for (var check : Check.values()) {
                assertTrue(original.canWrite(original.withCheck(check).nextSetting()));
                assertEquals(k == BRANCH || k == WHEN, original.canWrite(CROP.withCheck(check)));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new LogicCard(WHEN, Check.WET, false, 2));
        var stats = new Vessel.Stats(new Vessel.Crystal(4, 1, Set.of()), new Vessel.Shaft(8, 0),
                new Vessel.Binding(20, 1), false, false);
        assertEquals(Optional.of(Vessel.Refusal.NOT_YET), Vessel.accepts(stats, List.of(), CROP, 5, false));
        assertTrue(Vessel.accepts(stats, List.of(), CROP, 6, false).isEmpty());
    }

    @Test void oldWireOrdinalsStayPutAndEveryConditionHasOnePlace() {
        assertEquals(List.of(BRANCH, SEEK, REPEAT), List.of(LogicCard.Kind.values()).subList(0, 3));
        assertEquals(List.of("FOE", "ALLY", "PLAYER", "UNDEAD", "ARTHROPOD", "WOUNDED", "STAINED", "ORE",
                "LOG", "RIPE_CROP", "LIQUID"), Arrays.stream(Check.values()).limit(11).map(Check::name).toList());
        for (Check.Group group : Check.Group.values()) {
            assertEquals(8, Arrays.stream(Check.values()).filter(c -> c.group() == group).count());
        }
    }
}
