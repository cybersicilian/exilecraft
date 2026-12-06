package com.cybersicilian.exile.rules.spellcraft;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Circles, stains, mastery, concentration, vessels and the small casting rules. */
class SpellcraftRulesTest {

    // ------------------------------------------------------------------ circles

    @Test
    void sentenceCircles() {
        assertEquals(1, Circles.ofSentence(1, 0));
        assertEquals(1, Circles.ofSentence(1, 1));
        assertEquals(2, Circles.ofSentence(1, 2));
        assertEquals(3, Circles.ofSentence(2, 0));
        assertEquals(5, Circles.ofSentence(3, 0));
        assertEquals(9, Circles.ofSentence(3, 20));
    }

    @Test
    void upperHalfOfARaritysLevels() {
        assertFalse(Circles.upperHalf(1, 1, 2));
        assertTrue(Circles.upperHalf(2, 1, 2));
        assertFalse(Circles.upperHalf(4, 3, 6));
        assertTrue(Circles.upperHalf(5, 3, 6));
        assertFalse(Circles.upperHalf(7, 7, 7));
        assertEquals(6, Circles.ofNamed(2, Circles.upperHalf(5, 4, 5)));
    }

    @Test
    void namedCirclesFollowRarity() {
        assertEquals(1, Circles.ofNamed(0, false));
        assertEquals(2, Circles.ofNamed(0, true));
        assertEquals(6, Circles.ofNamed(2, true));
        assertEquals(9, Circles.ofNamed(4, false));
        assertEquals(9, Circles.ofNamed(4, true));
    }

    @Test
    void skillCaps() {
        assertEquals(1, Circles.capAt(1));
        assertEquals(1, Circles.capAt(12));
        assertEquals(2, Circles.capAt(13));
        assertEquals(5, Circles.capAt(49));
        assertEquals(8, Circles.capAt(96));
        assertEquals(9, Circles.capAt(97));
        assertEquals(9, Circles.capAt(120));
        assertEquals(Circles.Reach.WITHIN, Circles.reach(3, 3));
        assertEquals(Circles.Reach.OVERREACH, Circles.reach(4, 3));
        assertEquals(Circles.Reach.BEYOND, Circles.reach(5, 3));
    }

    @Test
    void schoolsAndTheirStains() {
        assertEquals(Optional.of(School.FIRE), School.byId("irons_spellbooks:fire"));
        assertEquals(Optional.of(School.ENDER), School.byId("ender"));
        assertTrue(School.byId("aqua").isEmpty());
        assertEquals(Optional.of(Stain.CHILLED), School.ICE.leaves());
        assertTrue(School.EVOCATION.leaves().isEmpty());
    }

    // ------------------------------------------------------------------ stains

    @Test
    void bloodAndHolyReadersAskTheTable() {
        Reactions.Hit blood = new Reactions.Hit.Words(School.BLOOD), holy = new Reactions.Hit.Words(School.HOLY);
        assertTrue(Reactions.carries(Reactions.DEFAULT, Set.of(Stain.BLOODY), blood, Reactions.Effect.CHEAP_BLOOD));
        assertFalse(Reactions.carries(Reactions.DEFAULT, Set.of(), blood, Reactions.Effect.CHEAP_BLOOD));
        assertTrue(Reactions.carries(Reactions.DEFAULT, Set.of(Stain.CURSED), holy, Reactions.Effect.NO_HOLY_HEAL));
        assertFalse(Reactions.carries(Reactions.DEFAULT, Set.of(Stain.CURSED), blood, Reactions.Effect.NO_HOLY_HEAL));
    }

    static Reactions.Outcome hit(Set<Stain> on, School s, float dmg) {
        return Reactions.resolve(Reactions.DEFAULT, on, new Reactions.Hit.Words(s), dmg, false);
    }

    @Test
    void lightningChainsAndStunsTheWet() {
        Reactions.Outcome o = hit(Set.of(Stain.WET), School.LIGHTNING, 4);
        assertEquals(4f, o.damage());
        assertEquals(Set.of(Reactions.Effect.CHAIN, Reactions.Effect.STUN), o.effects());
        assertEquals(Set.of(Stain.WET, Stain.SHOCKED), o.stains());
    }

    @Test
    void fireOnTheWetSteamsForHalf() {
        Reactions.Outcome o = hit(Set.of(Stain.WET), School.FIRE, 6);
        assertEquals(3f, o.damage());
        assertEquals(Set.of(), o.stains(), "the water boils off and the fire doesn't catch");
        assertEquals(Set.of(Reactions.Effect.STEAM), o.effects());
    }

    @Test
    void oilBurstsUnderFire() {
        Reactions.Outcome o = hit(Set.of(Stain.OILED), School.FIRE, 4);
        assertEquals(6f, o.damage());
        assertEquals(Set.of(Stain.BURNING), o.stains());
        assertTrue(o.effects().contains(Reactions.Effect.BURST));
    }

    @Test
    void waterWashesOffFireAndOil() {
        Reactions.Outcome o = Reactions.resolve(Reactions.DEFAULT, Set.of(Stain.BURNING, Stain.OILED),
                new Reactions.Hit.Applied(Stain.WET), 0, false);
        assertEquals(Set.of(Stain.WET), o.stains());
        assertTrue(o.effects().contains(Reactions.Effect.STEAM));
    }

    @Test
    void hallowedUndeadTakeDouble() {
        Reactions.Outcome o = Reactions.resolve(Reactions.DEFAULT, Set.of(Stain.HALLOWED),
                new Reactions.Hit.Words(School.NATURE), 5, true);
        assertEquals(10f, o.damage());
        assertEquals(5f, hit(Set.of(Stain.HALLOWED), School.NATURE, 5).damage(), "only the undead");
    }

    @Test
    void aCleanTargetJustTakesTheSchoolsStain() {
        Reactions.Outcome o = hit(Set.of(), School.ICE, 2);
        assertEquals(2f, o.damage());
        assertEquals(Set.of(Stain.CHILLED), o.stains());
        assertEquals(Set.of(), o.effects());
    }

    @Test
    void shatter() {
        assertTrue(Reactions.shatters(true, 5, 20));
        assertFalse(Reactions.shatters(true, 4.9f, 20));
        assertFalse(Reactions.shatters(false, 20, 20));
    }

    // ------------------------------------------------------------------ mastery

    @Test
    void marksMakeRanks() {
        Mastery m = Mastery.none();
        assertEquals(Mastery.Rank.NOVICE, m.rank(School.FIRE));
        m = m.add(School.FIRE, 100);
        assertEquals(Mastery.Rank.APPRENTICE, m.rank(School.FIRE));
        m = m.add(School.FIRE, 2900);
        assertEquals(Mastery.Rank.MASTER, m.rank(School.FIRE));
        assertEquals(1, m.masterUses(School.FIRE));
        assertEquals(0, m.masterUses(School.ICE));
    }

    @Test
    void castingBanksTheCircleInEverySchool() {
        Card.Sentence steam = new Card.Sentence(2, 0, Set.of(School.FIRE, School.ICE));
        Mastery m = Mastery.none().cast(steam);
        assertEquals(3, m.marks(School.FIRE));
        assertEquals(3, m.marks(School.ICE));
        assertEquals(0, Mastery.none().cast(new Card.Flask()).allMarks().size());
    }

    @Test
    void traditionHalvesThresholdsAndSwearingAgainCostsTheTopRanks() {
        Mastery m = Mastery.of(Map.of(School.FIRE, 1500), Optional.empty());
        assertEquals(Mastery.Rank.EXPERT, m.rank(School.FIRE));
        m = m.swear(School.FIRE, 50);
        assertEquals(Mastery.Rank.MASTER, m.rank(School.FIRE));
        assertEquals(2, m.masterUses(School.FIRE));
        m = m.swear(School.ICE, 60);
        assertEquals(400, m.marks(School.FIRE));
        assertEquals(Mastery.Rank.ADEPT, m.rank(School.FIRE));
        Mastery early = Mastery.none();
        assertThrows(IllegalStateException.class, () -> early.swear(School.FIRE, 49));
    }

    // ------------------------------------------------------------------ concentration

    @Test
    void oneSustainedSpellAtATime() {
        var sigil = new Concentration.Sustained(Concentration.Kind.SIGIL, "neovitae:sigil_of_magnetism");
        var wall = new Concentration.Sustained(Concentration.Kind.ZONE, "wall#12");
        assertTrue(Concentration.begin(Optional.empty(), sigil).ended().isEmpty());
        Concentration.Change c = Concentration.begin(Optional.of(sigil), wall);
        assertEquals(wall, c.held());
        assertEquals(Optional.of(sigil), c.ended());
        assertTrue(Concentration.begin(Optional.of(wall), wall).ended().isEmpty());
    }

    @Test
    void heavyHitsBreakConcentrationUnlessHeld() {
        assertFalse(Concentration.breaks(4.9f, 20, 0, false, 0.99));
        assertTrue(Concentration.breaks(5, 20, 0, false, 0.0));
        assertFalse(Concentration.breaks(5, 20, 99, false, 0.5));
        assertTrue(Concentration.breaks(5, 20, 99, false, 0.95));
        assertFalse(Concentration.breaks(20, 20, 0, true, 0.99));
    }

    // ------------------------------------------------------------------ vessels

    static final Vessel.Stats FIRE_WAND = new Vessel.Stats(new Vessel.Crystal(3, 1, java.util.Set.of(School.FIRE)),
            new Vessel.Shaft(10, 2f), new Vessel.Binding(30, 0.8f), false, false);

    @Test
    void aSchoolCrystalTakesItsSchoolAndSchoolLessCards() {
        Card.Sentence fire = new Card.Sentence(1, 0, Set.of(School.FIRE));
        Card.Sentence ice = new Card.Sentence(1, 0, Set.of(School.ICE));
        Card.Sentence blink = new Card.Sentence(1, 0, Set.of());
        assertTrue(Vessel.accepts(FIRE_WAND, List.of(), fire, 4, false).isEmpty());
        assertTrue(Vessel.accepts(FIRE_WAND, List.of(), blink, 4, false).isEmpty());
        assertEquals(Optional.of(Vessel.Refusal.WRONG_SCHOOL), Vessel.accepts(FIRE_WAND, List.of(), ice, 4, false));
        assertTrue(Vessel.accepts(FIRE_WAND, List.of(), ice, 4, true).isEmpty(), "the Hollow seal");
        assertEquals(Optional.of(Vessel.Refusal.FULL), Vessel.accepts(FIRE_WAND, List.of(fire, fire, fire), fire, 4, false));
        assertEquals(Optional.of(Vessel.Refusal.NOT_YET), Vessel.accepts(FIRE_WAND, List.of(), DeckCard.TRIPLE, 4, false));
    }

    @Test
    void costsAndCharge() {
        assertEquals(8, Vessel.cost(FIRE_WAND, 10));
        assertEquals(1, Vessel.cost(FIRE_WAND, 1));
        assertEquals(0, Vessel.chargeLevels(FIRE_WAND, 100, 3));
        Vessel.Stats staff = new Vessel.Stats(FIRE_WAND.crystal(), FIRE_WAND.shaft(), FIRE_WAND.binding(), true, false);
        assertEquals(2, Vessel.chargeLevels(staff, 45, 3));
        assertEquals(3, Vessel.chargeLevels(staff, 400, 3));
        assertThrows(IllegalArgumentException.class, () -> new Vessel.Crystal(2, 3, java.util.Set.of()));
    }

    @Test
    void chargeCapOpensAtChannelingFortyFive() {
        assertEquals(0, Vessel.chargeCap(44));
        assertEquals(1, Vessel.chargeCap(45));
        assertEquals(1, Vessel.chargeCap(64));
        assertEquals(2, Vessel.chargeCap(65));
        assertEquals(3, Vessel.chargeCap(85));
        assertEquals(3, Vessel.chargeCap(99));
        Vessel.Stats staff = new Vessel.Stats(FIRE_WAND.crystal(), FIRE_WAND.shaft(), FIRE_WAND.binding(), true, false);
        assertEquals(0, Vessel.chargeLevels(staff, 200, Vessel.chargeCap(30)));   // held long, but not yet able
        assertEquals(0, Vessel.chargeLevels(staff, 19, Vessel.chargeCap(99)));    // a tap casts plain
        assertEquals(2, Vessel.chargeLevels(staff, 40, Vessel.chargeCap(70)));
    }

    @Test
    void aStarglassCrystalTakesBothOfActOnesSchools() {
        Vessel.Stats spark = new Vessel.Stats(new Vessel.Crystal(3, 1, Set.of(School.LIGHTNING, School.EVOCATION)),
                FIRE_WAND.shaft(), FIRE_WAND.binding(), false, false);
        assertTrue(Vessel.accepts(spark, List.of(), new Card.Sentence(1, 0, Set.of(School.LIGHTNING)), 1, false).isEmpty());
        assertTrue(Vessel.accepts(spark, List.of(), new Card.Sentence(1, 0, Set.of(School.EVOCATION)), 1, false).isEmpty());
        assertEquals(Optional.of(Vessel.Refusal.WRONG_SCHOOL),
                Vessel.accepts(spark, List.of(), new Card.Sentence(1, 0, Set.of(School.FIRE)), 4, false));
    }

    @Test
    void aStaffHoldsTwiceTheDeckAndCastsSlower() {
        Vessel.Stats staff = Vessel.assemble(FIRE_WAND.crystal(), FIRE_WAND.shaft(), FIRE_WAND.binding(), true, false);
        assertEquals(6, staff.crystal().capacity());
        assertEquals(1, staff.crystal().draw());
        assertEquals(15, staff.shaft().castDelay());
        assertTrue(staff.staff());
        assertEquals(FIRE_WAND, Vessel.assemble(FIRE_WAND.crystal(), FIRE_WAND.shaft(), FIRE_WAND.binding(), false, false));
    }

    @Test
    void aHalfBurnHalvesTheCostRoundedUp() {
        assertEquals(5, Vessel.burned(0.5f, 10));
        assertEquals(4, Vessel.burned(0.5f, 7.5));
        assertEquals(10, Vessel.burned(1f, 10));
        assertEquals(0, Vessel.burned(0.5f, -3));
    }

    // ------------------------------------------------------------------ casting

    @Test
    void dualCastNeedsOneSharedSchool() {
        assertEquals(Optional.of(Casting.DUAL), Casting.dual(Set.of(School.ICE), Set.of(School.ICE)));
        assertTrue(Casting.dual(Set.of(School.ICE), Set.of(School.FIRE)).isEmpty());
        assertTrue(Casting.dual(Set.of(), Set.of()).isEmpty());
        assertTrue(Casting.dual(Set.of(School.ICE, School.FIRE), Set.of(School.ICE, School.FIRE)).isEmpty());
    }

    @Test
    void overreachSurgesAThirdOfTheTime() {
        assertEquals(Casting.Surge.NONE, Casting.surge(0.34, 0.0));
        assertEquals(Casting.Surge.FIZZLE, Casting.surge(0.1, 0.0));
        assertEquals(Casting.Surge.SHEEP, Casting.surge(0.1, 0.6));
        assertEquals(Casting.Surge.TWICE, Casting.surge(0.1, 0.999));
    }

    @Test
    void starsAndSickness() {
        assertTrue(Casting.starChancePerMinute(true, true, true) > 0);
        assertEquals(0, Casting.starChancePerMinute(false, true, true));
        assertEquals(0, Casting.starChancePerMinute(true, false, true));
        assertEquals(7.5f, Casting.sickDamage(10, true));
        assertEquals(10f, Casting.sickDamage(10, false));
    }

    @Test
    void foundCardsHaveChargesThatResonanceRefills() {
        Casting.Charges c = Casting.foundCharges(1);
        assertEquals(10, c.max());
        assertEquals(2, Casting.foundCharges(9).max());
        Casting.Charges used = c.use().use();
        assertEquals(8, used.left());
        assertEquals(2 * 1 * 25, Casting.refillCost(used, 1));
        assertEquals(10, used.refilled().left());
        Casting.Charges empty = new Casting.Charges(0, 2);
        assertThrows(IllegalStateException.class, empty::use);
    }

    @Test
    void foundWandsRollByAct() {
        assertEquals(0, Vessel.foundRarity(1));
        assertEquals(1, Vessel.foundRarity(2));
        assertEquals(2, Vessel.foundRarity(5));
        assertEquals(3, Vessel.foundRarity(8));
        assertEquals(4, Vessel.foundRarity(11));
        Vessel.Stats wand = new Vessel.Stats(new Vessel.Crystal(3, 1, java.util.Set.of()), new Vessel.Shaft(10, 2f),
                new Vessel.Binding(35, 1f), false, false);
        for (int r = -5; r < 20; r++) {
            int n = Vessel.foundCount(wand, r);
            assertTrue(n >= 1 && n <= 3, "count " + n + " for roll " + r);
        }
    }
}
