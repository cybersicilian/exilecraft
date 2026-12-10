package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class DraftTest {
    static final List<String> FEAT_IDS = List.of("second_wind", "night_eyes", "iron_stomach");
    static final Perks.Constellation MINING = ProgressTest.mining();

    static Progress atLevel(int characterLevel) {
        Progress p = new Progress();
        p.pinCharacterXp(CharacterLevel.xpForLevel(characterLevel));
        return p;
    }

    static String perk(String id) { return new Draft.Card(Draft.Kind.PERK, id).key(); }

    @Test
    void branchNodesGateOnLevelAndTheNodeBeforeAndTheRootIsNeverDealt() {
        int[] levels = Perks.FIVE;   // five-node branches sit at 5, 25, 40, 65, 90
        for (String b : List.of("p", "d", "h")) {
            for (int i = 0; i < 5; i++) {
                Perks.Node n = MINING.node("mining." + b + (i + 1)).orElseThrow();
                assertEquals(levels[i], n.level());
                assertEquals(i == 4, n.capstone());
            }
        }
        Perks.Node root = MINING.root().orElseThrow();
        Perks.Node p1 = MINING.node("mining.p1").orElseThrow(), p2 = MINING.node("mining.p2").orElseThrow();
        assertFalse(Perks.eligible(root, 99, Set.of()));
        assertFalse(Perks.eligible(p1, 4, Set.of()));
        assertTrue(Perks.eligible(p1, 5, Set.of()), "a branch's first node needs only the level");
        assertFalse(Perks.eligible(p2, 99, Set.of()));
        assertFalse(Perks.eligible(p2, 24, Set.of("mining.p1")));
        assertTrue(Perks.eligible(p2, 25, Set.of("mining.p1")));
        assertFalse(Perks.eligible(p1, 99, Set.of("mining.p1")), "taken");
    }

    @Test
    void anOfferIsUpToThreeEligibleCardsAndNoStats() {
        Progress p = atLevel(2);
        p.restoreXp(Skill.MINING, XpCurve.xpForLevel(15));
        p.pinCharacterXp(CharacterLevel.xpForLevel(2));
        assertEquals(1, p.draftsPending());
        assertTrue(p.needsDeal());
        List<String> offer = p.deal(List.of(MINING), List.of(), Set.of(), new SplittableRandom(1));
        assertEquals(3, offer.size(), "the three first nodes; levels raise no stat");
        assertTrue(offer.stream().noneMatch(Draft::isStat));
        assertTrue(offer.containsAll(List.of(perk("mining.p1"), perk("mining.d1"), perk("mining.h1"))));
        assertEquals(Set.of(perk("mining.p1"), perk("mining.d1"), perk("mining.h1")), p.seen());
        assertEquals(offer, p.deal(List.of(MINING), List.of(), Set.of(), new SplittableRandom(2)), "no re-deal");
    }

    @Test
    void nothingEligibleDealsAnEmptyOffer() {
        Progress p = atLevel(2);
        assertTrue(p.deal(List.of(MINING), List.of(), Set.of(), new SplittableRandom(1)).isEmpty());
    }

    @Test
    void keepingOneTakesItAndClearsTheTable() {
        Progress p = atLevel(3);
        p.restoreXp(Skill.MINING, XpCurve.xpForLevel(15));
        p.pinCharacterXp(CharacterLevel.xpForLevel(3));
        p.deal(List.of(MINING), List.of(), Set.of(), new SplittableRandom(1));
        String vit = Draft.Card.of(Attribute.VITALITY).key();
        assertEquals(Draft.ChooseResult.WRONG_COUNT, p.choose(List.of(perk("mining.p1"), perk("mining.d1"))));
        assertEquals(Draft.ChooseResult.NOT_OFFERED, p.choose(List.of(vit)), "no stat card is dealt");
        assertEquals(Draft.ChooseResult.NOT_OFFERED, p.choose(List.of(perk("mining.p2"))));
        assertEquals(Draft.ChooseResult.OK, p.choose(List.of(perk("mining.p1"))));
        assertEquals(0, p.attribute(Attribute.VITALITY), "a level raises no stat");
        assertTrue(p.has("mining.p1"));
        assertTrue(p.offer().isEmpty());
        assertEquals(1, p.draftsPending(), "level 3 earned two offers");
        List<String> next = p.deal(List.of(MINING), List.of(), Set.of(), new SplittableRandom(3));
        assertFalse(next.contains(perk("mining.p1")));
        assertFalse(next.contains(perk("mining.p2")), "Mining 15 is too low for p2");
        assertEquals(Draft.ChooseResult.OK, p.choose(List.of(next.get(0))));
        assertEquals(Draft.ChooseResult.NOTHING_PENDING, p.choose(List.of(perk("mining.h1"))));
        assertEquals(0, p.draftsPending());
    }

    @Test
    void featsAreDealtOnlyWhileTheLevelHasRoomForAnother() {
        Progress p = atLevel(10);
        assertTrue(p.eligible(List.of(), FEAT_IDS).size() == 3);
        p.restoreFeat("second_wind");
        p.restoreFeat("night_eyes");
        assertTrue(p.eligible(List.of(), FEAT_IDS).isEmpty(), "two feats by level 10");
        Progress early = atLevel(2);
        assertEquals(3, early.eligible(List.of(), FEAT_IDS).size(), "the first feat opens at level 2");
        early.restoreFeat("second_wind");
        assertTrue(early.eligible(List.of(), FEAT_IDS).isEmpty());
        assertTrue(atLevel(1).eligible(List.of(), FEAT_IDS).isEmpty());
    }

    @Test
    void knacksFillTheSlotsPerksAndFeatsLeaveAndNeverUseTheAllowance() {
        List<String> all = List.of("second_wind", "night_eyes", "iron_stomach", "ember_soles", "mudlark");
        Set<String> knacks = Set.of("ember_soles", "mudlark");
        Progress p = atLevel(2);
        p.restoreFeat("second_wind");
        p.restoreFeat("ember_soles");
        assertTrue(p.eligible(List.of(), all, knacks).isEmpty(), "the feat allowance is spent; the knack didn't count");
        assertEquals(List.of(new Draft.Card(Draft.Kind.FEAT, "mudlark")), p.knacks(knacks), "untaken knacks");
        Progress q = atLevel(3);
        List<String> offer = q.deal(List.of(), all, knacks, Set.of(), new SplittableRandom(4));
        assertEquals(3, offer.size(), "three feats; no knack while feats fill the slots");
        assertTrue(offer.stream().noneMatch(k -> k.endsWith("ember_soles") || k.endsWith("mudlark")));
        Progress r = atLevel(3);
        r.restoreFeat("night_eyes");
        List<String> filled = r.deal(List.of(), all, knacks, Set.of(), new SplittableRandom(4));
        assertEquals(2, filled.size(), "both knacks");
        assertTrue(filled.contains("feat:ember_soles") && filled.contains("feat:mudlark"));
    }

    @Test
    void theDrawLeansToCardsNobodyPickedThenToCardsThisPlayerNeverSaw() {
        Draft.Card fresh = new Draft.Card(Draft.Kind.PERK, "a.fresh"), unseen = new Draft.Card(Draft.Kind.PERK, "a.unseen"),
                stale = new Draft.Card(Draft.Kind.PERK, "a.stale");
        Set<String> picked = Set.of(unseen.key(), stale.key()), seen = Set.of(stale.key());
        assertEquals(Draft.WORLD_NEW_WEIGHT * Draft.UNSEEN_WEIGHT, Draft.weight(fresh, picked, seen));
        assertEquals(Draft.UNSEEN_WEIGHT, Draft.weight(unseen, picked, seen));
        assertEquals(1.0, Draft.weight(stale, picked, seen));
        int[] firsts = new int[3];
        List<Draft.Card> pool = List.of(fresh, unseen, stale);
        SplittableRandom rng = new SplittableRandom(7);
        for (int i = 0; i < 6000; i++) {
            Draft.Card first = Draft.deal(List.of(), pool, picked, seen, rng).get(0);
            firsts[pool.indexOf(first)]++;
        }
        assertTrue(firsts[0] > firsts[1] && firsts[1] > firsts[2], java.util.Arrays.toString(firsts));
        assertEquals(6000 * 8 / 11.0, firsts[0], 250);
    }

    @Test
    void cardKeysRoundTrip() {
        for (Draft.Card c : List.of(new Draft.Card(Draft.Kind.PERK, "mining.p1"), new Draft.Card(Draft.Kind.FEAT, "night_eyes"),
                Draft.Card.of(Attribute.FOCUS))) {
            assertEquals(c, Draft.Card.parse(c.key()).orElseThrow());
        }
        assertTrue(Draft.Card.parse("nonsense").isEmpty());
        assertTrue(Draft.Card.parse("perk:").isEmpty());
        assertTrue(Draft.Card.parse("spell:x").isEmpty());
    }

    @Test
    void legendaryRefundsPerksAsOffersAndKeepsFeats() {
        Progress p = new Progress();
        p.addXp(Skill.MINING, XpCurve.xpForLevel(99));
        p.restorePerk("mining.p1");
        p.restorePerk("mining.p2");
        p.restorePerk("mining.h1");
        p.restoreFeat("iron_stomach");
        p.restoreDrafts(p.draftsEarned(), 0);
        double charXp = p.characterXp();
        assertTrue(p.makeLegendary(Skill.MINING, MINING));
        assertEquals(15, p.level(Skill.MINING));
        assertEquals(3, p.draftsPending(), "three perks back as three offers");
        assertTrue(p.hasFeat("iron_stomach"));
        assertEquals(charXp, p.characterXp());
        assertFalse(p.makeLegendary(Skill.MINING, MINING));
    }

    @Test
    void teachersPetRestartsAtTwentyAndEncoreKeepsTheHighestPerk() {
        Progress p = new Progress();
        p.addXp(Skill.MINING, XpCurve.xpForLevel(99));
        p.restorePerk("mining.p1");
        p.restorePerk("mining.p2");
        p.restorePerk("mining.h1");
        p.restoreDrafts(p.draftsEarned(), 0);
        assertEquals("mining.p2", p.encorePerk(MINING), "p2 sits at 25, above p1 and h1 at 5");
        assertTrue(p.makeLegendary(Skill.MINING, MINING, 20, true));
        assertEquals(20, p.level(Skill.MINING));
        assertTrue(p.has("mining.p2"), "Encore keeps it");
        assertFalse(p.has("mining.p1"));
        assertEquals(2, p.draftsPending(), "the two others back as two offers; the kept one is not refunded");
    }

    @Test
    void theFlawCostsAWholeOffer() {
        Progress p = atLevel(2);
        Background smith = new Background("smiths_apprentice", "Smith's apprentice", Background.Group.TRADE,
                List.of(Skill.SMITHING, Skill.MINING), "", "burn_scarred", "");
        assertFalse(p.canBuyOffFlaw(), "no background");
        p.chooseBackground(smith);
        p.pinCharacterXp(CharacterLevel.xpForLevel(2));
        assertTrue(p.discovered(Skill.SMITHING), "a head start counts as found");
        assertFalse(p.discovered(Skill.COOKING));
        p.deal(List.of(MINING), FEAT_IDS, Set.of(), new SplittableRandom(1));
        assertTrue(p.buyOffFlaw());
        assertTrue(p.flawBoughtOff());
        assertEquals(0, p.draftsPending());
        assertTrue(p.offer().isEmpty());
    }

    @Test
    void oldSavesTurnSpentPointsIntoOffers() {
        Progress p = atLevel(12);
        p.restorePerk("mining.root");
        p.restorePerk("mining.p1");
        p.restorePerk("mining.d1");
        p.restoreAttribute(Attribute.VITALITY, 3);
        p.restoreFeat("night_eyes");
        p.restoreDraftsFromPoints();
        assertFalse(p.has("mining.root"), "roots are gone");
        assertEquals(0, p.attribute(Attribute.VITALITY), "attribute points came from levels and go");
        assertEquals(3, p.draftsDone(), "three picks spent: three offers");
        assertEquals(8, p.draftsPending());
        assertEquals(new HashSet<>(List.of(perk("mining.p1"), perk("mining.d1"), "feat:night_eyes")), p.seen());
    }

    @Test
    void oneCardIsKeptAndOldStatCardsAreDroppedFromASavedOffer() {
        List<String> offer = List.of(perk("mining.p1"), perk("mining.p2"), "feat:night_eyes");
        assertEquals(Draft.ChooseResult.OK, Draft.check(offer, List.of(perk("mining.p2"))));
        assertEquals(Draft.ChooseResult.WRONG_COUNT, Draft.check(offer, List.of(perk("mining.p1"), "feat:night_eyes")));
        assertTrue(Draft.isStat("attribute:focus") && !Draft.isStat("feat:night_eyes") && !Draft.isStat("junk"));
        Progress p = atLevel(2);
        p.restoreOffer(List.of("attribute:vitality", "attribute:focus", perk("mining.p1")));
        assertEquals(List.of(perk("mining.p1")), p.offer());
    }

    @Test
    void levelRaisesFromAnOldSaveGoAndTheirOffersComeBack() {
        Progress p = atLevel(6);
        p.restoreAttribute(Attribute.VITALITY, 6);
        p.restoreAttribute(Attribute.STAMINA, 2);
        p.restorePerk("mining.p1");
        p.restoreFeat("night_eyes");
        p.restoreDrafts(5, 0);
        assertEquals(0, p.draftsPending());
        assertEquals(3, p.dropLevelRaises(), "five offers, two of them gave a perk or feat");
        assertEquals(0, p.attribute(Attribute.VITALITY));
        assertEquals(0, p.attribute(Attribute.STAMINA));
        assertEquals(3, p.draftsPending());
    }

    @Test
    void itemsRaiseAPoolUpToTheMost() {
        Progress p = new Progress();
        for (int i = 0; i < Attribute.MOST; i++) assertTrue(p.raise(Attribute.FOCUS));
        assertFalse(p.raise(Attribute.FOCUS), "the crystal is kept at the most");
        assertEquals(Attribute.MOST, p.attribute(Attribute.FOCUS));
        assertEquals(0, p.attribute(Attribute.VITALITY));
    }

    @Test
    void raisesTellLessAsTheyStackButAlwaysCount() {
        assertEquals(0, Attribute.worth(0));
        assertEquals(1, Attribute.worth(1), 0.01);
        assertEquals(82.8, Attribute.worth(100), 0.1);
        assertEquals(168.8, Attribute.worth(240), 0.1, "the old cap's 240 raises");
        assertEquals(0.5, Attribute.worth(301) - Attribute.worth(300), 0.01, "the 300th raise is worth half the first");
        assertEquals(0.3, Attribute.worth(1001) - Attribute.worth(1000), 0.01, "the 1,000th still counts");
        assertEquals(3, Attribute.points(3, 1));
        assertEquals(463, Attribute.points(998, 1));
    }
}
