package com.cybersicilian.exile.rules.company;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.company.Companies.Outcome;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Member;
import com.cybersicilian.exile.rules.company.Company.Rank;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CompanyRulesTest {
    private static Member m(String name, int level, long joined) {
        return new Member(UUID.randomUUID(), UUID.randomUUID(), name, level, Rank.MEMBER, joined);
    }

    @Test
    void aPartyFormsByTheSameGestureBack() {
        Companies all = new Companies();
        Member a = m("A", 10, 1), b = m("B", 12, 2), c = m("C", 3, 3);
        assertEquals(Outcome.OFFERED, all.reach(a, b, Kind.PARTY, 0, 8, UUID::randomUUID));
        assertTrue(all.partyOf(a.character()).isEmpty());   // an offer alone makes nothing
        assertEquals(Outcome.JOINED, all.reach(b, a, Kind.PARTY, 1000, 8, UUID::randomUUID));
        assertTrue(all.sameParty(a.character(), b.character()));
        assertEquals(Rank.LEADER, all.partyOf(a.character()).orElseThrow().member(a.character()).orElseThrow().rank());
        // Any member may bring someone in: they join the party of whoever offered.
        assertEquals(Outcome.OFFERED, all.reach(b, c, Kind.PARTY, 2000, 8, UUID::randomUUID));
        assertEquals(Outcome.JOINED, all.reach(c, b, Kind.PARTY, 3000, 8, UUID::randomUUID));
        assertEquals(3, all.partyOf(c.character()).orElseThrow().size());
        // A lapsed offer is gone: the gesture back makes a new offer instead.
        Member d = m("D", 1, 4);
        assertEquals(Outcome.OFFERED, all.reach(a, d, Kind.PARTY, 5000, 8, UUID::randomUUID));
        assertEquals(Outcome.OFFERED, all.reach(d, a, Kind.PARTY, 5000 + Companies.OFFER_MILLIS + 1, 8, UUID::randomUUID));
        assertTrue(all.partyOf(d.character()).isEmpty());
    }

    @Test
    void aPartyOfOneEndsAndALeaderHandsOver() {
        Companies all = new Companies();
        Member a = m("A", 1, 1), b = m("B", 1, 2), c = m("C", 1, 3);
        all.reach(a, b, Kind.PARTY, 0, 8, UUID::randomUUID);
        all.reach(b, a, Kind.PARTY, 0, 8, UUID::randomUUID);
        all.reach(a, c, Kind.PARTY, 0, 8, UUID::randomUUID);
        all.reach(c, a, Kind.PARTY, 0, 8, UUID::randomUUID);
        all.leave(a.character(), Kind.PARTY);
        Company p = all.partyOf(b.character()).orElseThrow();
        assertEquals(b.character(), p.leader().orElseThrow().character());   // the eldest leads
        all.leave(c.character(), Kind.PARTY);
        assertTrue(all.partyOf(b.character()).isEmpty());
        assertTrue(all.all().isEmpty());
    }

    @Test
    void aFullPartyRefuses() {
        Companies all = new Companies();
        Member a = m("A", 1, 1), b = m("B", 1, 2), c = m("C", 1, 3);
        all.reach(a, b, Kind.PARTY, 0, 2, UUID::randomUUID);
        all.reach(b, a, Kind.PARTY, 0, 2, UUID::randomUUID);
        assertEquals(Outcome.FULL, all.reach(a, c, Kind.PARTY, 0, 2, UUID::randomUUID));
    }

    @Test
    void housesHaveRanks() {
        Companies all = new Companies();
        Member lord = m("Lord", 30, 1), knight = m("Knight", 20, 2), page = m("Page", 5, 3);
        assertEquals(Outcome.JOINED, all.found(UUID.randomUUID(), "Crimson Hand", null, lord));
        assertEquals(Outcome.NAME_TAKEN, all.found(UUID.randomUUID(), "crimson hand", null, knight));
        assertEquals(Outcome.NO_HOUSE, all.reach(knight, page, Kind.HOUSE, 0, 8, UUID::randomUUID));
        all.reach(lord, knight, Kind.HOUSE, 0, 8, UUID::randomUUID);
        assertEquals(Outcome.JOINED, all.reach(knight, lord, Kind.HOUSE, 0, 8, UUID::randomUUID));
        assertEquals(Outcome.NOT_YOURS, all.reach(knight, page, Kind.HOUSE, 0, 8, UUID::randomUUID));   // a member can't invite
        Company house = all.houseOf(lord.character()).orElseThrow();
        assertTrue(house.promote(lord.character(), knight.character()));
        assertEquals(Rank.OFFICER, house.member(knight.character()).orElseThrow().rank());
        assertEquals(Outcome.OFFERED, all.reach(knight, page, Kind.HOUSE, 0, 8, UUID::randomUUID));
        assertEquals(Outcome.JOINED, all.reach(page, knight, Kind.HOUSE, 0, 8, UUID::randomUUID));
        assertFalse(house.mayExpel(page.character(), knight.character()));
        assertFalse(house.mayExpel(knight.character(), lord.character()));
        assertTrue(all.expel(knight.character(), page.character(), Kind.HOUSE));
        assertTrue(all.houseOf(page.character()).isEmpty());
        assertTrue(house.promote(lord.character(), knight.character()));   // an officer raised again leads
        assertEquals(Rank.LEADER, house.member(knight.character()).orElseThrow().rank());
        assertEquals(Rank.OFFICER, house.member(lord.character()).orElseThrow().rank());
        assertEquals(List.of(knight.character(), lord.character()), house.roll().stream().map(Member::character).toList());
        assertTrue(house.earn("exile_core:act1/first_fire#lit"));
        assertFalse(house.earn("exile_core:act1/first_fire#lit"));
        assertTrue(all.disband(knight.character()));
        assertTrue(all.houseOf(lord.character()).isEmpty());
    }

    @Test
    void theRubberBandHoldsAndPaysBack() {
        RubberBand.Settings s = RubberBand.Settings.DEFAULTS;
        assertEquals(6, RubberBand.ceiling(1, s));      // a young party gets the five levels of lead
        assertEquals(50, RubberBand.ceiling(40, s));    // 25% past an average of 40
        assertFalse(RubberBand.held(60, 40, 1, s));    // alone, nothing holds
        assertTrue(RubberBand.held(50, 40, 2, s));
        assertFalse(RubberBand.held(49, 40, 2, s));
        assertEquals(new RubberBand.Split(0, 100, 0), RubberBand.split(100, 0, true, s));
        assertEquals(new RubberBand.Split(150, 0, 50), RubberBand.split(100, 400, false, s));
        assertEquals(new RubberBand.Split(130, 0, 30), RubberBand.split(100, 30, false, s));   // the last of the cache
        assertEquals(new RubberBand.Split(100, 0, 0), RubberBand.split(100, 0, false, s));
        assertFalse(RubberBand.held(90, 10, 4, new RubberBand.Settings(false, 0.25, 5, 0.5)));
    }

    @Test
    void aHouseLeaderSetsTheLawAndNamesAnHeir() {
        Member a = m("A", 1, 1), b = m("B", 1, 2), c = m("C", 1, 3);
        Company h = Company.house(UUID.randomUUID(), "House", null, a);
        h.add(b, 8);
        h.add(c, 8);
        assertEquals(Company.Succession.LEADER, h.succession());
        assertFalse(h.setSuccession(b.character(), Company.Succession.HEIR));   // only the leader
        assertTrue(h.setSuccession(a.character(), Company.Succession.HEIR));
        assertFalse(h.nameHeir(a.character(), a.character()));                  // not oneself
        assertTrue(h.nameHeir(a.character(), b.character()));
        assertEquals(b.character(), h.heir().orElseThrow());
        assertTrue(h.nameHeir(a.character(), b.character()));                   // naming again clears it
        assertTrue(h.heir().isEmpty());
        h.nameHeir(a.character(), c.character());
        h.remove(c.character());                                                // an heir who leaves is no heir
        assertTrue(h.heir().isEmpty());
        Company p = Company.party(UUID.randomUUID(), a);
        assertFalse(p.setSuccession(a.character(), Company.Succession.ELDEST));   // a party has no law
    }
}
