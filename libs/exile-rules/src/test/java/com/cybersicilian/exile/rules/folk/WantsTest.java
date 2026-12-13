package com.cybersicilian.exile.rules.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Wants.Kind;
import com.cybersicilian.exile.rules.folk.Wants.Rival;
import com.cybersicilian.exile.rules.folk.Wants.Self;
import com.cybersicilian.exile.rules.folk.Wants.State;
import com.cybersicilian.exile.rules.folk.Wants.Step;
import com.cybersicilian.exile.rules.folk.Wants.Want;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Each want is met by its own route, and no two people in a town want each other bested or gone at once (#1899). */
class WantsTest {
    static final UUID ME = new UUID(0, 1), RIVAL = new UUID(0, 2);

    /** A mason at level 10 with nothing yet: every kindly want but a child is open. */
    static Self plain() {
        return new Self(ME, "mason", 10, "tavern", false, false, false, 0, 40, 0, false, "baked potatoes", false, 5, Map.of());
    }

    static Self with(Self s, Map<UUID, Rival> rivals, long purse) {
        return new Self(s.id(), s.trade(), s.tradeLevel(), s.likedRoom(), s.roomStands(), s.coupled(), s.parent(),
                s.friends(), s.homeWorth(), s.tier(), s.topTier(), s.likedDish(), s.dishInStock(), purse, rivals);
    }

    static Want want(Kind k, String detail, int mark) {
        return new Want(k, k.rivalrous() ? RIVAL : null, detail, 0, mark);
    }

    @Test
    void masteryIsMetAtFiftyInTheirTrade() {
        Want w = want(Kind.MASTERY, "mason", 0);
        assertFalse(Wants.met(w, plain()));
        Self master = new Self(ME, "mason", 50, "", false, false, false, 0, 40, 0, false, "", false, 0, Map.of());
        assertTrue(Wants.met(w, master));
        Self smith = new Self(ME, "smith", 60, "", false, false, false, 0, 40, 0, false, "", false, 0, Map.of());
        assertFalse(Wants.met(w, smith));
        assertTrue(Wants.lapsed(w, smith), "a new trade lets the old hope go");
    }

    @Test
    void theRoomIsMetWhenTheTownBuildsIt() {
        Want w = want(Kind.ROOM, "tavern", 0);
        assertFalse(Wants.met(w, plain()));
        assertTrue(Wants.met(w, new Self(ME, "", 0, "tavern", true, false, false, 0, 40, 0, false, "", false, 0, Map.of())));
    }

    @Test
    void aFamilyIsMetByACoupleThenAChild() {
        assertFalse(Wants.met(want(Kind.COUPLE, "", 0), plain()));
        Self coupled = new Self(ME, "", 0, "", false, true, false, 0, 40, 0, false, "", false, 0, Map.of());
        assertTrue(Wants.met(want(Kind.COUPLE, "", 0), coupled));
        assertFalse(Wants.met(want(Kind.CHILD, "", 0), coupled));
        Self parent = new Self(ME, "", 0, "", false, true, true, 0, 40, 0, false, "", false, 0, Map.of());
        assertTrue(Wants.met(want(Kind.CHILD, "", 0), parent));
        assertTrue(Wants.lapsed(want(Kind.CHILD, "", 0), plain()), "no partner, no child hoped for");
    }

    @Test
    void friendsHomeAndTierAreMetByTheirOwnCounts() {
        assertFalse(Wants.met(want(Kind.FRIENDS, "", 0), plain()));
        assertTrue(Wants.met(want(Kind.FRIENDS, "", 0),
                new Self(ME, "", 0, "", false, false, false, 2, 40, 0, false, "", false, 0, Map.of())));
        assertFalse(Wants.met(want(Kind.HOME, "", 0), plain()));
        assertTrue(Wants.met(want(Kind.HOME, "", 0),
                new Self(ME, "", 0, "", false, false, false, 0, 70, 0, false, "", false, 0, Map.of())));
        assertFalse(Wants.met(want(Kind.TIER, "", 0), plain()));
        assertTrue(Wants.met(want(Kind.TIER, "", 0),
                new Self(ME, "", 0, "", false, false, false, 0, 40, 1, false, "", false, 0, Map.of())));
    }

    @Test
    void theDishMustBeInStockFiveDaysRunning() {
        Self stocked = new Self(ME, "", 0, "", false, false, false, 0, 40, 0, false, "baked potatoes", true, 0, Map.of());
        Self bare = new Self(ME, "", 0, "", false, false, false, 0, 40, 0, false, "baked potatoes", false, 0, Map.of());
        State st = new State(want(Kind.DISH, "baked potatoes", 0), -1);
        Random r = new Random(1);
        for (int day = 1; day <= 3; day++) st = Wants.day(st, stocked, Map.of(), day, r).state();
        st = Wants.day(st, bare, Map.of(), 4, r).state();
        assertEquals(0, st.want().mark(), "a bare day starts the count over");
        Step last = null;
        for (int day = 5; day < 5 + Wants.DISH_DAYS; day++) {
            last = Wants.day(st, stocked, Map.of(), day, r);
            if (day < 4 + Wants.DISH_DAYS) {
                assertTrue(last.met().isEmpty());
                st = last.state();
            }
        }
        assertEquals(Kind.DISH, last.met().orElseThrow().kind());
        assertNull(last.state().want());
        assertEquals(4 + Wants.DISH_DAYS, last.state().metOn());
    }

    @Test
    void aRivalIsOutEarnedOrSeenOff() {
        Map<UUID, Rival> rivals = Map.of(RIVAL, new Rival("Hal Reed", 20));
        Want earn = want(Kind.OUT_EARN, "Hal Reed", 0);
        assertFalse(Wants.met(earn, with(plain(), rivals, 20)));
        assertTrue(Wants.met(earn, with(plain(), rivals, 21)));
        assertTrue(Wants.lapsed(earn, plain()), "a rival who left can't be out-earned");
        Want gone = want(Kind.RIVAL_GONE, "Hal Reed", 0);
        assertFalse(Wants.met(gone, with(plain(), rivals, 5)));
        assertTrue(Wants.met(gone, plain()));
    }

    @Test
    void aMetWantRestsASeasonBeforeTheNext() {
        Random r = new Random(7);
        State st = new State(want(Kind.HOME, "", 0), -1);
        Self housed = new Self(ME, "mason", 10, "", false, false, false, 0, 80, 0, false, "", false, 0, Map.of());
        Step met = Wants.day(st, housed, Map.of(), 10, r);
        assertEquals(Kind.HOME, met.met().orElseThrow().kind());
        st = met.state();
        for (long day = 11; day < 10 + Wants.NEXT_AFTER_DAYS; day++) {
            st = Wants.day(st, housed, Map.of(), day, r).state();
            assertNull(st.want(), "still glad on day " + day);
        }
        st = Wants.day(st, housed, Map.of(), 10 + Wants.NEXT_AFTER_DAYS, r).state();
        assertNotNull(st.want());
        assertNotEquals(Kind.HOME, st.want().kind(), "a want already true is never drawn");
    }

    @Test
    void drawsOnlyWhatIsOpenAndEveryKindCanCome() {
        Set<Kind> seen = EnumSet.noneOf(Kind.class);
        Map<UUID, Rival> rivals = Map.of(RIVAL, new Rival("Hal Reed", 20));
        Self single = with(plain(), rivals, 5);
        Self coupled = new Self(ME, "mason", 10, "tavern", false, true, false, 0, 40, 0, false, "baked potatoes", false, 5, rivals);
        Random r = new Random(3);
        int spiteful = 0, draws = 4000;
        for (int i = 0; i < draws; i++) {
            Self s = i % 2 == 0 ? single : coupled;
            Want w = Wants.draw(s, Map.of(), i, r).orElseThrow();
            assertFalse(Wants.met(w, s), w.kind() + " was drawn already true");
            assertFalse(Wants.lapsed(w, s), w.kind() + " was drawn out of reach");
            if (w.kind() == Kind.CHILD) assertTrue(s.coupled());
            if (w.kind().rivalrous()) spiteful++;
            seen.add(w.kind());
        }
        assertEquals(EnumSet.allOf(Kind.class), seen);
        assertTrue(spiteful < draws / Wants.RIVALROUS_ONE_IN * 1.2, "about one want in five is rivalrous, never more");
        assertTrue(spiteful > draws / Wants.RIVALROUS_ONE_IN / 2);
    }

    @Test
    void nothingLeftToHopeForDrawsNothing() {
        Self done = new Self(ME, "mason", 50, "tavern", true, true, true, 2, 90, 3, true, "", true, 5, Map.of());
        for (int seed = 0; seed < 50; seed++) assertTrue(Wants.draw(done, Map.of(), 1, new Random(seed)).isEmpty());
    }

    /** A town of rivals over a year: whenever two hold rivalrous wants, they are never about each other. */
    @Test
    void noTwoPeopleWantEachOtherBestedAtOnce() {
        int n = 6;
        UUID[] ids = new UUID[n];
        for (int i = 0; i < n; i++) ids[i] = new UUID(9, i);
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            Map<UUID, State> states = new HashMap<>();
            int rivalrous = 0;
            for (long day = 1; day <= 168; day++) {
                for (int i = 0; i < n; i++) {
                    Map<UUID, Rival> rivals = new HashMap<>();
                    for (int j = 0; j < n; j++) if (j != i) rivals.put(ids[j], new Rival("r" + j, 10 + j));
                    // Everything kindly is already true, so only rivalrous wants can be drawn here.
                    Self s = new Self(ids[i], "mason", 50, "tavern", true, true, true, 2, 90, 3, true, "", true, 10 + i, rivals);
                    Map<UUID, Want> held = new HashMap<>();
                    states.forEach((id, st) -> { if (st.want() != null) held.put(id, st.want()); });
                    states.put(ids[i], Wants.day(states.getOrDefault(ids[i], State.NONE), s, held, day, r).state());
                }
                for (int i = 0; i < n; i++) {
                    Want a = states.get(ids[i]).want();
                    if (a == null) continue;
                    assertTrue(a.kind().rivalrous());
                    rivalrous++;
                    Want b = states.get(a.rival()).want();
                    assertFalse(b != null && b.kind().rivalrous() && ids[i].equals(b.rival()),
                            "seed " + seed + " day " + day + ": two people hold rivalrous wants against each other");
                }
            }
            assertTrue(rivalrous > 0, "seed " + seed + " never drew a rivalrous want");
        }
    }
}
