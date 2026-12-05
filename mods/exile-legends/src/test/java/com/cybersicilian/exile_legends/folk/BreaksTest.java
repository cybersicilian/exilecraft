package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.Breaks.How;
import com.cybersicilian.exile_legends.folk.Breaks.Step;
import com.cybersicilian.exile_legends.folk.FolkRules.BlackMood;
import com.cybersicilian.exile_legends.roads.Traveler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** #1720: walking out, coming to blows, drinking the stores: the sign a day before, the break, what heads it off. */
class BreaksTest {
    static final TraitBook BOOK = new TraitBook(List.of(
            new Trait("solitary", Map.of(), "", "", "walk_out", 0, Set.of()),
            new Trait("hot_tempered", Map.of(), "", "", "come_to_blows", 0, Set.of()),
            new Trait("night_owl", Map.of(), "", "", "drink", 0, Set.of()),
            new Trait("plain", Map.of(), "", "", "", 0, Set.of())),
            List.of(), List.of(), List.of(), (sex, r) -> "Name");

    final Settlement town = new Settlement(UUID.randomUUID(), "Here", 0);
    final UUID away = UUID.randomUUID();
    final UUID player = UUID.randomUUID();
    final Map<UUID, Folk> folk = new HashMap<>();
    final Breaks.Around roads = new Breaks.Around(p -> Optional.of(away), (a, b) -> false);

    Townsperson live(String name, double mood, String trait) {
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        mood(p, mood);
        town.people.add(p);
        Folk f = new Folk(p.id, town.id, name);
        f.traits.add(trait);
        folk.put(p.id, f);
        return p;
    }

    static void mood(Townsperson p, double v) {
        p.needs.food = p.needs.home = p.needs.work = p.needs.safety = p.needs.community = v;
    }

    Folk of(Townsperson p) {
        return folk.get(p.id);
    }

    List<Breaks.Event> day(long day) {
        return day(day, roads, new Random(day));
    }

    List<Breaks.Event> day(long day, Breaks.Around around, Random r) {
        return FolkRules.day(town, folk, BOOK, Map.of(), day, r, 1.0, around).breaks();
    }

    static boolean has(List<Breaks.Event> events, Townsperson who, Step step) {
        return events.stream().anyMatch(e -> e.who().equals(who.id) && e.step() == step);
    }

    // --- walk out ---

    @Test
    void walkingOutIsSaidADayBeforeAndThenDone() {
        Townsperson p = live("Wren", 10, "solitary");
        live("Other", 70, "plain");
        of(p).remember(new Memory("quarrel", -12, 4, 10, null, "Hal"), 4);
        List<Breaks.Event> first = day(5);
        assertTrue(has(first, p, Step.SIGN), "a sign first");
        assertFalse(has(first, p, Step.BREAK), "and nothing else that day");
        assertEquals("looming.walk_out", FolkRules.onMind(of(p), p.needs, 5).key(), "their talk and the Census Board say it");
        Breaks.Event went = day(6).stream().filter(e -> e.step() == Step.BREAK).findFirst().orElseThrow();
        assertEquals(p.id, went.who());
        assertEquals(away, went.other());
        assertEquals("memory.quarrel", went.why().key(), "the letter gives the strongest bad memory");
        assertEquals("Hal", went.why().detail());
    }

    @Test
    void aWalkerWithNothingHeldAgainstAnyoneGivesTheWorstNeed() {
        Townsperson p = live("Wren", 10, "solitary");
        p.needs.home = 2;
        of(p).remember(new Memory("gift", 9, 5, 9, player, "copper"), 5);
        assertEquals("need.home", Breaks.why(of(p), p.needs, 5).key(), "a good memory is no reason to go");
    }

    @Test
    void talkAndGiftsHeadOffAWalkOut() {
        for (How how : List.of(How.TALK, How.GIFT)) {
            Townsperson p = live("Wren", 10, "solitary");
            live("Other", 70, "plain");
            assertTrue(has(day(5), p, Step.SIGN));
            assertEquals(Optional.of(BlackMood.WALK_OUT), Breaks.headOff(of(p), how, player, "Ian", 5), how.name());
            assertFalse(has(day(6), p, Step.BREAK));
            assertEquals(how == How.TALK, of(p).memory("heard_out", player).isPresent());
            town.people.clear();
            folk.clear();
        }
    }

    @Test
    void theNeedMetTheRoomBuiltOrTheMoodLiftedHeadOffAWalkOut() {
        Townsperson p = live("Wren", 10, "solitary");
        live("Other", 70, "plain");
        p.needs.food = 1;
        assertTrue(has(day(5), p, Step.SIGN));
        p.needs.food = 45; // the worst of it was food; the rest is as it was
        assertTrue(p.needs.mood() < 30);
        assertEquals(How.NEED, day(6).get(0).how());

        mood(p, 10);
        of(p).likes = new Likes("", "", "", "", "", "study");
        assertTrue(has(day(9), p, Step.SIGN));
        town.rooms.put(RoomType.STUDY, 1);
        assertEquals(How.ROOM, day(10).get(0).how());

        mood(p, 10);
        assertTrue(has(day(13), p, Step.SIGN), "the study stood already: no longer news");
        mood(p, 40);
        assertEquals(How.MOOD, day(14).get(0).how());
    }

    @Test
    void whatDoesNotSuitABreakDoesNotStopIt() {
        assertFalse(Breaks.stops(BlackMood.WALK_OUT, false, How.FOOD));
        assertFalse(Breaks.stops(BlackMood.WALK_OUT, false, How.GUARD));
        assertFalse(Breaks.stops(BlackMood.COME_TO_BLOWS, false, How.HIT), "a hit stops a fight, not the thought of one");
        assertTrue(Breaks.stops(BlackMood.COME_TO_BLOWS, true, How.HIT));
        assertFalse(Breaks.stops(BlackMood.DRINK, true, How.HIT));
    }

    @Test
    void nobodyWalksOutToNowhereNorAChild() {
        Townsperson p = live("Wren", 10, "solitary");
        live("Other", 70, "plain");
        FolkRules.DayResult r = FolkRules.day(town, folk, BOOK, Map.of(), 5, new Random(1), 1.0);
        assertTrue(r.breaks().isEmpty());
        assertEquals(BlackMood.SULK, r.blackMoods().get(0).what());
        of(p).lastBlackDay = -100;
        p.grownOn = town.day + 10;
        assertTrue(day(6).isEmpty());
    }

    @Test
    void theRoadClosingLeavesASulk() {
        Townsperson p = live("Wren", 10, "solitary");
        live("Other", 70, "plain");
        day(5);
        assertTrue(day(6, Breaks.Around.NOWHERE, new Random(1)).isEmpty());
        assertTrue(of(p).sulking(6));
        assertNull(of(p).looming);
    }

    @Test
    void atMostOneBreakATownADay() {
        Townsperson a = live("A", 10, "solitary"), b = live("B", 10, "solitary");
        live("Other", 70, "plain");
        List<Breaks.Event> signs = day(5);
        assertTrue(has(signs, a, Step.SIGN) && has(signs, b, Step.SIGN));
        List<Breaks.Event> first = day(6);
        assertEquals(1, first.stream().filter(e -> e.step() == Step.BREAK).count());
        town.remove(first.get(0).who()); // they go
        assertEquals(1, day(7).stream().filter(e -> e.step() == Step.BREAK).count(), "the other waited a day");
    }

    /** A walked-out person arrives in the other town with their memories, skills and regard: the same person. */
    @Test
    void theyArriveTheSamePerson() {
        Townsperson p = live("Wren", 10, "solitary");
        Townsperson other = live("Other", 70, "plain");
        p.addXp("smithing", 500);
        p.relationships.put(player, 12);
        Folk f = of(p);
        f.remember(new Memory("grief", -18, 5, 30, UUID.randomUUID(), "Mara"), 5);
        FolkRules.tie(f, of(other), Tie.Kind.FRIEND, Tie.Kind.FRIEND, 5);
        Settlement there = new Settlement(away, "There", 0);
        there.freeBedrooms = 1;

        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.REFUGEE, town.id, away, "Here", "There", "d", 0, 0, 100, 0, 6, 1);
        t.carry(town, p);
        f.town = null; // what FolkHooks.tookTheRoad does
        assertTrue(town.person(p.id).isEmpty());
        FolkRules.forgetGone(folk, town.id, Set.of(other.id));
        FolkRules.forgetGone(folk, away, new HashSet<>());
        assertSame(f, folk.get(p.id), "neither town forgets someone on the road");

        Townsperson came = t.settle(there, p.id);
        assertSame(p, came);
        assertTrue(there.person(p.id).isPresent());
        assertEquals(500, came.skillXp.get("smithing"));
        assertEquals(12, came.relationships.get(player));
        assertTrue(came.spawnPending, "given a body there");
        assertEquals(0, there.freeBedrooms);
        assertTrue(f.memory("grief", f.memories().get(0).about()).isPresent());
        assertTrue(f.tie(other.id).isPresent(), "a friend in another town is still a friend");
    }

    @Test
    void nobodyOnTheRoadIsLostForWantOfABed() {
        Townsperson p = live("Wren", 10, "solitary");
        Settlement there = new Settlement(away, "There", 0);
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.REFUGEE, town.id, away, "Here", "There", "d", 0, 0, 100, 0, 6, 1);
        t.carry(town, p);
        assertFalse(t.settle(there, p.id).housed);
        assertTrue(there.person(p.id).isPresent());
        assertEquals(0, there.freeBedrooms);
    }

    /** Commons' clock no longer moves anyone Legends knows: they say so, and go a day later with a letter. */
    @Test
    void theClockAsksForASignInstead() {
        Townsperson p = live("Wren", 25, "plain");
        live("Other", 70, "plain");
        assertTrue(Breaks.clock(town, p, folk, roads, 5));
        assertEquals(BlackMood.WALK_OUT, of(p).looming.what());
        assertTrue(Breaks.clock(town, p, folk, roads, 5), "asked again, still answered for");
        assertTrue(day(5).isEmpty(), "not the day they say it");
        Breaks.Event went = day(6).get(0);
        assertEquals(Step.BREAK, went.step());
        assertNotNull(went.why(), "the letter has its reason");

        Townsperson stranger = new Townsperson(UUID.randomUUID(), null);
        assertFalse(Breaks.clock(town, stranger, folk, roads, 5), "someone Legends doesn't know is Commons' to move");
        Townsperson stuck = live("Stuck", 25, "plain");
        assertTrue(Breaks.clock(town, stuck, folk, Breaks.Around.NOWHERE, 5));
        assertNull(of(stuck).looming, "with nowhere to go, nothing is said");
    }

    @Test
    void theClockHookKeepsCommonsFromMovingThem() {
        Migration.Clock before = Migration.clock;
        try {
            Set<UUID> asked = new HashSet<>();
            Migration.clock = (s, p) -> s == town && asked.add(p.id) || s == town;
            Townsperson p = live("Wren", 1, "plain");
            for (int i = 0; i < 12; i++) {
                assertNotEquals(Optional.of(p.id), town.step(com.cybersicilian.exile_commons.economy.CommodityRegistry.defaults(),
                        com.cybersicilian.exile_commons.town.Profession.defaults(), UUID::randomUUID).migrant());
            }
            assertTrue(asked.contains(p.id));
        } finally {
            Migration.clock = before;
        }
    }

    @Test
    void lettersComeDownAfterAWhile() {
        Breaks.Letter l = new Breaks.Letter(town.id, player, "Wren", "There", new FolkRules.Thought("need.food", ""), 5);
        assertTrue(l.posted(5 + Breaks.LETTER_DAYS - 1));
        assertFalse(l.posted(5 + Breaks.LETTER_DAYS));
    }

    // --- come to blows ---

    Townsperson[] rivals() {
        Townsperson a = live("Hal", 10, "hot_tempered"), b = live("Bryn", 60, "plain");
        FolkRules.tie(of(a), of(b), Tie.Kind.RIVAL, Tie.Kind.RIVAL, 1);
        return new Townsperson[] {a, b};
    }

    @Test
    void blowsAreSaidADayBeforeAndNobodyDies() {
        Townsperson[] t = rivals();
        assertTrue(has(day(5), t[0], Step.SIGN));
        assertEquals("looming.come_to_blows", FolkRules.onMind(of(t[0]), t[0].needs, 5).key());
        List<Breaks.Event> broke = day(6);
        assertTrue(has(broke, t[0], Step.BREAK));
        assertEquals(t[1].id, of(t[0]).breaking.other);
        assertEquals("breaking.come_to_blows", FolkRules.onMind(of(t[0]), t[0].needs, 6).key());
        Breaks.Event fought = day(7).stream().filter(e -> e.step() == Step.FOUGHT).findFirst().orElseThrow(); // nobody saw it
        assertNull(of(t[0]).breaking);
        assertEquals(2, town.population(), "nobody dies of it");
        Folk winner = folk.get(fought.blows().winner()), loser = folk.get(fought.blows().loser());
        assertTrue(loser.memory("beaten", winner.id).isPresent());
        assertTrue(winner.memory("fist_fight", loser.id).isPresent());
    }

    @Test
    void woundsStopWellShortOfDeath() {
        float h = 40;
        for (int i = 0; i < 100; i++) h = Breaks.wounded(h);
        assertEquals(Breaks.SAFE_HEALTH, h);
        assertEquals(6, Breaks.wounded(6), "someone already hurt is not hurt further, nor healed");
    }

    @Test
    void aHitATalkOrTheWatchPartsThem() {
        for (How how : List.of(How.HIT, How.TALK, How.GUARD)) {
            Townsperson[] t = rivals();
            day(5);
            day(6);
            assertEquals(of(t[0]), Breaks.fight(folk.values(), t[1].id).orElseThrow(), "either of the two is in it");
            assertEquals(of(t[0]), Breaks.over(folk, t[1].id).orElseThrow());
            assertTrue(Breaks.headOff(of(t[0]), how, how == How.GUARD ? null : player, "Ian", 6).isPresent(), how.name());
            assertTrue(day(7).stream().noneMatch(e -> e.step() == Step.FOUGHT));
            assertTrue(of(t[1]).memory("beaten", t[0].id).isEmpty() && of(t[0]).memory("beaten", t[1].id).isEmpty());
            town.people.clear();
            folk.clear();
        }
    }

    @Test
    void talkTheDayBeforeOrABetterMoodHeadsItOff() {
        Townsperson[] t = rivals();
        day(5);
        assertTrue(Breaks.headOff(of(t[0]), How.TALK, player, "Ian", 5).isPresent());
        assertTrue(day(6).isEmpty());
        assertTrue(has(day(8), t[0], Step.SIGN));
        mood(t[0], 50);
        assertEquals(How.MOOD, day(9).get(0).how());
    }

    @Test
    void theWatchMayPartAFightNobodySaw() {
        int parted = 0;
        for (int i = 0; i < 60; i++) {
            town.people.clear();
            folk.clear();
            rivals();
            for (int g = 0; g < 4; g++) live("Guard", 60, "plain").profession = Duties.GUARD;
            day(5);
            day(6);
            if (day(7, roads, new Random(i * 7919L)).stream().anyMatch(e -> e.how() == How.GUARD)) parted++;
        }
        assertTrue(parted > 15 && parted < 55, "often, not always: " + parted);
    }

    @Test
    void theLosersKinMayTakeTheirSide() {
        Folk winner = FolkRulesTest.folk(), loser = FolkRulesTest.folk(), kin = FolkRulesTest.folk(), both = FolkRulesTest.folk(),
                stranger = FolkRulesTest.folk();
        Set<Set<UUID>> related = Set.of(Set.of(loser.id, kin.id), Set.of(loser.id, both.id), Set.of(winner.id, both.id));
        Set<UUID> took = new HashSet<>();
        Random r = new Random(5);
        for (int i = 0; i < 20; i++) {
            took.addAll(Breaks.blows(winner, loser, List.of(winner, loser, kin, both, stranger),
                    (a, b) -> related.contains(Set.of(a, b)), 5, r).sides());
        }
        assertEquals(Set.of(kin.id), took, "kin to both, and no kin, keep out of it");
        assertTrue(kin.memory("kin_beaten", winner.id).isPresent());
        assertEquals(Tie.Kind.RIVAL, kin.tie(winner.id).orElseThrow().kind());
    }

    @Test
    void hotTempersWithNoRivalOnlyQuarrel() {
        live("Hal", 10, "hot_tempered");
        live("Bryn", 60, "plain");
        FolkRules.DayResult r = FolkRules.day(town, folk, BOOK, Map.of(), 5, new Random(1), 1.0, roads);
        assertTrue(r.breaks().isEmpty());
        assertEquals(BlackMood.QUARREL, r.blackMoods().get(0).what());
    }

    // --- drink the stores ---

    Townsperson drinker(double stock) {
        town.rooms.put(RoomType.TAVERN, 1);
        town.market.setStock(Breaks.DRINK, stock);
        Townsperson p = live("Osk", 10, "night_owl");
        live("Other", 60, "plain");
        return p;
    }

    @Test
    void drinkingIsSaidADayBeforeAndStopsAtHalfTheStores() {
        Townsperson p = drinker(30);
        assertTrue(has(day(5), p, Step.SIGN));
        assertEquals("looming.drink", FolkRules.onMind(of(p), p.needs, 5).key());
        assertEquals(30, town.market.stock(Breaks.DRINK), 1e-9, "not a drop that day");
        assertTrue(has(day(6), p, Step.BREAK));
        Random r = new Random(1);
        Breaks.Hour first = Breaks.drinkHour(town, of(p), folk, r);
        assertEquals(Breaks.DRINK_AN_HOUR, first.drunk(), 1e-9);
        for (int hour = 0; hour < 100; hour++) Breaks.drinkHour(town, of(p), folk, r);
        assertEquals(15, town.market.stock(Breaks.DRINK), 1e-9, "never past half");
        assertEquals(0, Breaks.drinkHour(town, of(p), folk, r).drunk(), 1e-9);
        assertNotNull(of(p).breaking, "and they sit on until stopped");
    }

    @Test
    void talkFoodCompanyOrAGuardStopsTheDrinking() {
        for (How how : List.of(How.TALK, How.FOOD, How.COMPANY, How.GUARD)) {
            Townsperson p = drinker(30);
            day(5);
            day(6);
            assertNotNull(of(p).breaking);
            assertEquals(Optional.of(BlackMood.DRINK), Breaks.headOff(of(p), how, how == How.GUARD ? null : player, "Ian", 6), how.name());
            assertNull(of(p).breaking);
            town.people.clear();
            folk.clear();
        }
    }

    @Test
    void theWatchOrAFriendComesInTime() {
        Townsperson p = drinker(1000);
        for (int g = 0; g < 4; g++) live("Guard", 60, "plain").profession = Duties.GUARD;
        day(5);
        day(6);
        of(p).ties.clear(); // whoever took to them these two days stays out of it
        assertEquals(Optional.of(How.GUARD), firstStop(p));
        town.people.removeIf(x -> Duties.GUARD.equals(x.profession));
        Townsperson friend = town.people.stream().filter(x -> x != p).findFirst().orElseThrow();
        assertEquals(Optional.empty(), firstStop(p), "nobody to come");
        FolkRules.tie(of(p), of(friend), Tie.Kind.FRIEND, Tie.Kind.FRIEND, 1);
        assertEquals(Optional.of(How.COMPANY), firstStop(p));
        mood(friend, 10);
        assertEquals(Optional.empty(), firstStop(p), "a friend in a bad way is no help");
    }

    Optional<How> firstStop(Townsperson p) {
        Random r = new Random(3);
        for (int i = 0; i < 200; i++) {
            Breaks.Hour h = Breaks.drinkHour(town, of(p), folk, r);
            if (h.stopped().isPresent()) return h.stopped();
        }
        return Optional.empty();
    }

    @Test
    void aBetterMoodEndsTheDrinking() {
        Townsperson p = drinker(30);
        day(5);
        day(6);
        mood(p, 50);
        assertEquals(How.MOOD, day(7).get(0).how());
        assertNull(of(p).breaking);
    }

    @Test
    void noTavernOrNoDrinkAndItNeverComesUp() {
        Townsperson p = drinker(30);
        town.rooms.clear();
        FolkRules.DayResult r = FolkRules.day(town, folk, BOOK, Map.of(), 5, new Random(1), 1.0, roads);
        assertTrue(r.breaks().isEmpty());
        assertEquals(BlackMood.SULK, r.blackMoods().get(0).what());
        town.rooms.put(RoomType.TAVERN, 1);
        town.market.setStock(Breaks.DRINK, 0);
        of(p).lastBlackDay = -100;
        assertTrue(day(6).isEmpty());
    }
}
