package com.cybersicilian.exile.rules.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Grapevine.Closeness;
import com.cybersicilian.exile.rules.folk.Grapevine.Heard;
import com.cybersicilian.exile.rules.folk.Grapevine.Link;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Word gets around: who hears a deed, when, how far it goes and what it does to regard. */
class GrapevineTest {
    static final UUID PLAYER = new UUID(0, 1), OTHER_PLAYER = new UUID(0, 2);
    static final UUID MARA = new UUID(1, 1), BREN = new UUID(1, 2), CASS = new UUID(1, 3), DOV = new UUID(1, 4);

    static Word gift(UUID to, long day) {
        return Word.firstHand(PLAYER, "liked_gift", 5, to, "Mara", "Saltmarsh", day);
    }

    /** Applies a day's spread the way the glue does: each hearer keeps the word. */
    static List<Heard> step(Map<UUID, List<Word>> known, Map<UUID, List<Link>> links, long day) {
        List<Heard> heard = Grapevine.spread(known, links, day);
        for (Heard h : heard) known.put(h.hearer(), Grapevine.remember(known.getOrDefault(h.hearer(), List.of()), h.word(), day));
        return heard;
    }

    static List<UUID> hearers(List<Heard> heard) {
        return heard.stream().map(Heard::hearer).toList();
    }

    @Test
    void aDeedReachesKinAndFriendsTheNextDayButNeverARival() {
        Map<UUID, List<Word>> known = new HashMap<>(Map.of(MARA, List.of(gift(MARA, 10))));
        Map<UUID, List<Link>> links = Map.of(MARA, List.of(new Link(BREN, Closeness.KIN), new Link(CASS, Closeness.FRIEND),
                new Link(DOV, Closeness.RIVAL)));
        List<Heard> heard = Grapevine.spread(known, links, 11);
        assertEquals(List.of(BREN, CASS), hearers(heard));
        assertEquals(3, heard.get(0).regard(), "kin carry half of 5, rounded up");
        assertEquals(2, heard.get(1).regard(), "friends a third");
        assertEquals(1, heard.get(0).word().hops());
        assertEquals(MARA, heard.get(0).word().teller());
        assertEquals("Mara", heard.get(0).word().subjectName(), "the word still names who it was done to");
    }

    @Test
    void wordGoesOneStepADayAndNoFurtherThanWordOfWord() {
        Map<UUID, List<Word>> known = new HashMap<>(Map.of(MARA, List.of(gift(MARA, 10))));
        Map<UUID, List<Link>> links = Map.of(MARA, List.of(new Link(BREN, Closeness.KIN)),
                BREN, List.of(new Link(CASS, Closeness.KIN)), CASS, List.of(new Link(DOV, Closeness.KIN)));
        assertEquals(List.of(BREN), hearers(step(known, links, 11)), "Cass hears nothing on the first day");
        List<Heard> second = step(known, links, 12);
        assertEquals(List.of(CASS), hearers(second));
        assertEquals(1, second.get(0).regard(), "a quarter of 5, word of word");
        assertEquals(2, second.get(0).word().hops());
        assertTrue(step(known, links, 13).isEmpty(), "word of word goes no further");
    }

    @Test
    void oldNewsIsKnownButNotPassedOn() {
        Map<UUID, List<Word>> known = Map.of(MARA, List.of(gift(MARA, 0)));
        Map<UUID, List<Link>> links = Map.of(MARA, List.of(new Link(BREN, Closeness.KIN)));
        assertEquals(1, Grapevine.spread(known, links, Grapevine.FRESH_DAYS).size());
        assertTrue(Grapevine.spread(known, links, Grapevine.FRESH_DAYS + 1).isEmpty());
    }

    @Test
    void aWholeTownsDeedIsToldOnlyToThoseWhoWerentThere() {
        Word maraSaw = Word.firstHand(PLAYER, "defended_town", 10, MARA, "Mara", "Saltmarsh", 4);
        Word brenSaw = Word.firstHand(PLAYER, "defended_town", 10, BREN, "Bren", "Saltmarsh", 4);
        Map<UUID, List<Word>> known = Map.of(MARA, List.of(maraSaw), BREN, List.of(brenSaw));
        Map<UUID, List<Link>> links = Map.of(MARA, List.of(new Link(BREN, Closeness.KIN), new Link(CASS, Closeness.KIN)),
                BREN, List.of(new Link(MARA, Closeness.KIN)));
        List<Heard> heard = Grapevine.spread(known, links, 5);
        assertEquals(List.of(CASS), hearers(heard), "Mara's cousin in another town hears; Bren was there");
        assertEquals(5, heard.get(0).regard());
        assertEquals("Saltmarsh", heard.get(0).word().place());
    }

    @Test
    void theOneWhoCarriesMoreIsTheOneHeard() {
        Word maraSaw = Word.firstHand(PLAYER, "relief", 12, MARA, "Mara", "Saltmarsh", 4);
        Word brenSaw = Word.firstHand(PLAYER, "relief", 12, BREN, "Bren", "Saltmarsh", 4);
        Map<UUID, List<Word>> known = Map.of(MARA, List.of(maraSaw), BREN, List.of(brenSaw));
        Map<UUID, List<Link>> links = Map.of(MARA, List.of(new Link(CASS, Closeness.FRIEND)),
                BREN, List.of(new Link(CASS, Closeness.KIN)));
        List<Heard> heard = Grapevine.spread(known, links, 5);
        assertEquals(1, heard.size(), "one deed, heard once");
        assertEquals(6, heard.get(0).regard(), "from Bren, her brother, not Mara, a friend (4)");
        assertEquals(BREN, heard.get(0).word().teller());
    }

    @Test
    void theOneItWasDoneToIsNeverToldOfIt() {
        Map<UUID, List<Word>> known = Map.of(BREN, List.of(gift(MARA, 1).passedOn(MARA)));
        Map<UUID, List<Link>> links = Map.of(BREN, List.of(new Link(MARA, Closeness.KIN)));
        assertTrue(Grapevine.spread(known, links, 2).isEmpty());
    }

    @Test
    void hearsayNeverCarriesRegardPastItsCap() {
        assertEquals(10, Grapevine.hearsay(0, 0, 10));
        assertEquals(25, Grapevine.hearsay(20, 0, 10), "stops at the cap");
        assertEquals(30, Grapevine.hearsay(30, 0, 10), "never pulls back what deeds earned");
        assertEquals(-25, Grapevine.hearsay(-20, 0, -10));
        assertEquals(-30, Grapevine.hearsay(-40, -40, 10), "the cap is counted from the first impression");
        assertEquals(-100, Grapevine.hearsay(-90, -90, -20), "and regard stays within -100");
        assertEquals(7, Grapevine.hearsay(7, 0, 0));
    }

    @Test
    void sharesAndWhatIsWorthTelling() {
        assertFalse(Grapevine.worthTelling(1), "a sale isn't news");
        assertTrue(Grapevine.worthTelling(3));
        assertTrue(Grapevine.worthTelling(-40));
        assertEquals(1, Grapevine.share(Closeness.KIN, 0));
        assertEquals(0.5, Grapevine.share(Closeness.KIN, 1));
        assertEquals(0.25, Grapevine.share(Closeness.KIN, 2));
        assertEquals(0, Grapevine.share(Closeness.KIN, 3));
        assertEquals(0, Grapevine.share(Closeness.RIVAL, 1));
        assertEquals(Closeness.RIVAL, Closeness.of(Closeness.KIN, Closeness.RIVAL), "a rival sister tells you nothing");
        assertEquals(Closeness.KIN, Closeness.of(Closeness.FRIEND, Closeness.KIN));
    }

    @Test
    void aPersonHoldsSixteenWordsAndForgetsAfterFourWeeks() {
        List<Word> held = List.of();
        for (int d = 0; d < 20; d++) held = Grapevine.remember(held, gift(MARA, d), 20);
        assertEquals(Grapevine.HELD, held.size());
        assertEquals(4, held.stream().mapToLong(Word::day).min().orElseThrow(), "the four oldest went first");
        List<Word> later = Grapevine.forget(held, 4 + Grapevine.KEEP_DAYS + 1);
        assertFalse(later.stream().anyMatch(w -> w.day() == 4));
        assertEquals(held.size() - 1, later.size());
    }

    @Test
    void aDeedIsHeldOnceTheFewestHopsKept() {
        Word heard = gift(MARA, 3).passedOn(MARA);
        List<Word> held = Grapevine.remember(List.of(), heard, 3);
        held = Grapevine.remember(held, heard.passedOn(BREN), 4);
        assertEquals(List.of(heard), held, "word of word adds nothing to what was heard");
        held = Grapevine.remember(held, gift(MARA, 3), 4);
        assertEquals(List.of(gift(MARA, 3)), held, "first-hand replaces hearsay");
    }

    @Test
    void eachCharacterHearsOnlyTheirOwnDeedsAndEachOnce() {
        Word gift = gift(MARA, 5);
        Word theft = Word.firstHand(PLAYER, "theft", -25, BREN, "Bren", "Saltmarsh", 3).passedOn(BREN);
        Word others = Word.firstHand(OTHER_PLAYER, "defended_town", 10, MARA, "Mara", "Saltmarsh", 6);
        List<Word> held = new ArrayList<>(List.of(gift, theft, others));
        Optional<Word> first = Grapevine.toSay(held, PLAYER, 6);
        assertEquals(Optional.of(theft), first, "a theft heard (12.5) weighs more than a gift had (5)");
        held = new ArrayList<>(Grapevine.said(held, first.orElseThrow()));
        assertEquals(Optional.of(gift), Grapevine.toSay(held, PLAYER, 6));
        held = new ArrayList<>(Grapevine.said(held, gift));
        assertEquals(Optional.empty(), Grapevine.toSay(held, PLAYER, 6), "each word is said once");
        assertEquals(Optional.of(others), Grapevine.toSay(held, OTHER_PLAYER, 6));
        assertEquals(Optional.empty(), Grapevine.toSay(held, OTHER_PLAYER, 6 + Grapevine.KEEP_DAYS + 1), "forgotten");
    }

    static final UUID MERCHANT = new UUID(2, 1), ELL = new UUID(3, 1), FENN = new UUID(3, 2);

    @Test
    void aMerchantCarriesATownsFreshWordsEachDeedOnceTheFewestHopsKept() {
        Word gift = gift(MARA, 10);
        Word stale = Word.firstHand(PLAYER, "defended_town", 10, BREN, "Bren", "Saltmarsh", 1);
        Word wordOfWord = Word.firstHand(PLAYER, "theft", -20, CASS, "Cass", "Saltmarsh", 9).passedOn(CASS).passedOn(BREN);
        List<Word> carried = Grapevine.carried(List.of(List.of(gift, stale), List.of(gift.passedOn(MARA), wordOfWord)), 11);
        assertEquals(List.of(gift), carried, "the deed once, first-hand; a stale word and word of word stay behind");
    }

    @Test
    void aMerchantCarriesTheWeightiestWordsFirst() {
        List<Word> many = new ArrayList<>();
        for (int i = 0; i < Grapevine.CARRIED + 3; i++) {
            many.add(Word.firstHand(PLAYER, "deed_" + i, 3 + i, MARA, "Mara", "Saltmarsh", 10));
        }
        List<Word> carried = Grapevine.carried(List.of(many), 11);
        assertEquals(Grapevine.CARRIED, carried.size());
        assertEquals("deed_" + (Grapevine.CARRIED + 2), carried.get(0).deed(), "the weightiest first");
        assertFalse(carried.stream().anyMatch(w -> w.deed().equals("deed_0")), "the faintest are left behind");
    }

    @Test
    void theNextTownHearsAMerchantsWordAsAFriendsThird() {
        Word gift = Word.firstHand(PLAYER, "liked_gift", 9, MARA, "Mara", "Saltmarsh", 10);
        Map<UUID, List<Word>> known = Map.of(ELL, List.of(), FENN, List.of(gift.passedOn(MARA)), MARA, List.of());
        List<Heard> heard = Grapevine.handOver(List.of(gift), known, MERCHANT, 12);
        assertEquals(List.of(ELL), hearers(heard), "Fenn knew it already, and Mara is never told her own deed");
        assertEquals(3, heard.get(0).regard(), "a friend's third of 9");
        assertEquals(1, heard.get(0).word().hops());
        assertEquals(MERCHANT, heard.get(0).word().teller());
        assertEquals("Saltmarsh", heard.get(0).word().place(), "the word still names the town it was done in");
        assertTrue(Grapevine.handOver(List.of(gift), known, MERCHANT, 10 + Grapevine.FRESH_DAYS + 1).isEmpty(),
                "a word gone stale on the road is not passed on");
    }

    @Test
    void wordHeardFromAMerchantGoesOneStepFurtherInItsNewTown() {
        Word gift = gift(MARA, 10);
        Map<UUID, List<Word>> known = new HashMap<>(Map.of(ELL, List.of()));
        for (Heard h : Grapevine.handOver(List.of(gift), known, MERCHANT, 11)) {
            known.put(h.hearer(), Grapevine.remember(known.get(h.hearer()), h.word(), 11));
        }
        Map<UUID, List<Link>> links = Map.of(ELL, List.of(new Link(FENN, Closeness.KIN)), FENN, List.of(new Link(DOV, Closeness.KIN)));
        assertEquals(List.of(FENN), hearers(step(known, links, 12)));
        assertTrue(step(known, links, 13).isEmpty(), "and no further than word of word");
    }

    @Test
    void spinDoctorFindsTheTownsWorstWordAndTalksEveryoneOutOfIt() {
        Word theft = Word.firstHand(PLAYER, "theft", -25, MARA, "Mara", "Saltmarsh", 10);
        Word broken = Word.firstHand(PLAYER, "broken_order", -10, BREN, "Bren", "Saltmarsh", 11);
        Word others = Word.firstHand(OTHER_PLAYER, "harmed", -40, CASS, "Cass", "Saltmarsh", 11);
        List<List<Word>> town = List.of(List.of(theft, gift(MARA, 9)), List.of(theft.passedOn(MARA), broken), List.of(others));
        assertEquals(Optional.of(theft), Grapevine.worst(town, PLAYER, 12), "the worst of this character's, never another's");
        assertTrue(Grapevine.worst(List.of(List.of(gift(MARA, 9))), PLAYER, 12).isEmpty(), "nothing bad, nothing to spin");
        assertTrue(Grapevine.worst(town, PLAYER, 11 + Grapevine.KEEP_DAYS + 1).isEmpty(), "forgotten already");
        assertEquals(List.of(broken), Grapevine.dropped(List.of(theft.passedOn(MARA), broken), theft),
                "dropped however it was heard");
    }
}
