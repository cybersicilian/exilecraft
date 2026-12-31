package com.cybersicilian.exile.rules.spellcraft;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Logic cards: reading, circles, acts and checks (docs/progression/spellcraft.md, § 2a; #1477). */
class LogicCardTest {
    static final Card.Sentence HOLY = new Card.Sentence(1, 0, Set.of(School.HOLY));
    static final Card.Sentence IGNITE = new Card.Sentence(1, 0, Set.of(School.FIRE));
    static final Card.Sentence BOLT = new Card.Sentence(1, 0, Set.of());
    static final LogicCard BRANCH_UNDEAD = new LogicCard(LogicCard.Kind.BRANCH, Check.UNDEAD, false, 1);

    static Subject creature(boolean foe, boolean undead, float health, Set<Stain> stains) {
        return Subject.of(new Subject.Creature(foe, false, false, undead, false, health, stains));
    }

    static Shot only(List<Card> cards) {
        return Deck.of(cards, 1, Optional.empty(), false, 0).cast().shot().orElseThrow();
    }

    @Test
    void branchTakesTwoUnits() {
        Shot s = only(List.of(BRANCH_UNDEAD, HOLY, IGNITE));
        assertEquals(new Shot.Branch(BRANCH_UNDEAD, new Shot.Leaf(HOLY), Optional.of(new Shot.Leaf(IGNITE))), s);
    }

    @Test
    void aBranchAtTheEndWrapsToTheTopForItsOtherwise() {
        Shot s = Deck.of(List.of(IGNITE, BRANCH_UNDEAD, HOLY), 1, Optional.empty(), false, 0).at(1, 0)
                .cast().shot().orElseThrow();
        assertEquals(new Shot.Branch(BRANCH_UNDEAD, new Shot.Leaf(HOLY), Optional.of(new Shot.Leaf(IGNITE))), s);
    }

    @Test
    void theDemoDeckReadsAsTriggerThenBranch() {
        Shot s = only(List.of(DeckCard.TRIGGER, BOLT, BRANCH_UNDEAD, HOLY, IGNITE));
        Shot.Follow f = assertInstanceOf(Shot.Follow.class, s);
        assertEquals(new Shot.Leaf(BOLT), f.carrier());
        assertInstanceOf(Shot.Branch.class, f.then());
        assertEquals(List.of(BOLT, HOLY, IGNITE), s.payloads());
    }

    @Test
    void seekAndRepeatTakeOneUnit() {
        LogicCard seek = LogicCard.blank(LogicCard.Kind.SEEK);
        LogicCard rep = LogicCard.blank(LogicCard.Kind.REPEAT);
        assertEquals(new Shot.Seek(seek, new Shot.Leaf(BOLT)), only(List.of(seek, BOLT)));
        assertEquals(new Shot.Repeat(rep, new Shot.Leaf(BOLT)), only(List.of(rep, BOLT)));
    }

    @Test
    void aLogicCardWithNothingAfterItWrapsOrComesToNothing() {
        assertTrue(Deck.of(List.of(LogicCard.blank(LogicCard.Kind.SEEK)), 1, Optional.empty(), false, 0)
                .cast().shot().isEmpty());
    }

    @Test
    void eachLogicCardRaisesTheCircleAndRepeatMorePerRepetition() {
        assertEquals(1 + 1, Circles.ofShot(only(List.of(BRANCH_UNDEAD, HOLY, IGNITE))));
        assertEquals(1 + 1, Circles.ofShot(only(List.of(LogicCard.blank(LogicCard.Kind.SEEK), BOLT))));
        LogicCard five = new LogicCard(LogicCard.Kind.REPEAT, Check.FOE, false, 5);
        assertEquals(1 + 4, Circles.ofShot(only(List.of(five, BOLT))));
        assertEquals(1 + 1 + 1, Circles.ofShot(only(List.of(DeckCard.TRIGGER, BOLT, BRANCH_UNDEAD, HOLY, IGNITE))));
    }

    @Test
    void logicCardsOpenAtActsSixAndSeven() {
        Vessel.Stats wand = new Vessel.Stats(new Vessel.Crystal(6, 1, java.util.Set.of()),
                new Vessel.Shaft(8, 0), new Vessel.Binding(20, 1f), false, false);
        assertEquals(Optional.of(Vessel.Refusal.NOT_YET), Vessel.accepts(wand, List.of(), BRANCH_UNDEAD, 5, false));
        assertEquals(Optional.empty(), Vessel.accepts(wand, List.of(), BRANCH_UNDEAD, 6, false));
        LogicCard rep = LogicCard.blank(LogicCard.Kind.REPEAT);
        assertEquals(Optional.of(Vessel.Refusal.NOT_YET), Vessel.accepts(wand, List.of(), rep, 6, false));
        assertEquals(Optional.empty(), Vessel.accepts(wand, List.of(), rep, 7, false));
    }

    @Test
    void checksReadCreatures() {
        Subject zombie = creature(true, true, 1f, Set.of());
        Subject pig = creature(false, false, 0.3f, Set.of(Stain.WET));
        assertTrue(Check.UNDEAD.passes(zombie, false));
        assertFalse(Check.UNDEAD.passes(pig, false));
        assertTrue(Check.UNDEAD.passes(pig, true));
        assertTrue(Check.FOE.passes(zombie, false));
        assertTrue(Check.WOUNDED.passes(pig, false));
        assertFalse(Check.WOUNDED.passes(zombie, false));
        assertTrue(Check.STAINED.passes(pig, false));
        assertFalse(Check.STAINED.passes(zombie, false));
        Subject friend = Subject.of(new Subject.Creature(false, true, true, false, true, 1f, Set.of()));
        assertTrue(Check.ALLY.passes(friend, false));
        assertTrue(Check.PLAYER.passes(friend, false));
        assertTrue(Check.ARTHROPOD.passes(friend, false));
    }

    @Test
    void checksReadBlocksAndOnlyTheirOwnKind() {
        Subject ore = Subject.of(Set.of(Subject.Ground.ORE));
        assertTrue(Check.ORE.passes(ore, false));
        assertFalse(Check.LOG.passes(ore, false));
        assertTrue(Check.LOG.passes(ore, true));
        assertFalse(Check.FOE.passes(ore, true), "a creature check fails on a block, inverted or not");
        assertFalse(Check.ORE.passes(creature(true, false, 1f, Set.of()), true));
        assertTrue(Check.RIPE_CROP.passes(Subject.of(Set.of(Subject.Ground.RIPE_CROP)), false));
        assertTrue(Check.LIQUID.passes(Subject.of(Set.of(Subject.Ground.LIQUID)), false));
    }

    @Test
    void airFailsEveryCheckEitherWay() {
        for (Check c : Check.values()) {
            assertFalse(c.passes(Subject.NOTHING, false), c.name());
            assertFalse(c.passes(Subject.NOTHING, true), c.name());
        }
    }

    @Test
    void writingACardTurnsItsCheckAndSetting() {
        LogicCard b = LogicCard.blank(LogicCard.Kind.BRANCH);
        assertEquals(Check.ALLY, b.nextCheck().check());
        assertTrue(b.nextSetting().inverted());
        assertFalse(b.nextSetting().nextSetting().inverted());
        LogicCard r = LogicCard.blank(LogicCard.Kind.REPEAT);
        assertEquals(3, r.nextSetting().count());
        LogicCard r5 = new LogicCard(LogicCard.Kind.REPEAT, Check.FOE, false, 5);
        assertEquals(new LogicCard(LogicCard.Kind.REPEAT, Check.FOE, true, 2), r5.nextSetting());
        LogicCard last = b;
        for (int i = 1; i < Check.values().length; i++) {
            last = last.nextCheck();
            assertEquals(Check.values()[i], last.check());
        }
        assertEquals(Check.FOE, last.nextCheck().check());
    }

    @Test
    void repeatCountIsTwoToFive() {
        assertThrows(IllegalArgumentException.class, () -> new LogicCard(LogicCard.Kind.REPEAT, Check.FOE, false, 1));
        assertThrows(IllegalArgumentException.class, () -> new LogicCard(LogicCard.Kind.REPEAT, Check.FOE, false, 6));
        assertThrows(IllegalArgumentException.class, () -> new LogicCard(LogicCard.Kind.SEEK, Check.FOE, false, 2));
    }
}
