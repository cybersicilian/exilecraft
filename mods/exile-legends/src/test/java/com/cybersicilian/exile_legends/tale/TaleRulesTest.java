package com.cybersicilian.exile_legends.tale;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Wants;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.Trait;
import com.cybersicilian.exile_legends.folk.TraitBook;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TaleRulesTest {
    static final TraitBook BOOK = new TraitBook(List.of(
            new Trait("kind", Map.of(), "", "", "", 0.6, Set.of("cold")),
            new Trait("cold", Map.of(), "", "", "", -0.6, Set.of("kind"))), List.of(), List.of(), List.of(), (sex, r) -> "A B");
    static final Map<String, Profession> JOBS = Map.of("mason", new Profession("mason", RoomType.values()[0], "stone", 1,
            Map.of(), "masonry", "", false));

    final Settlement s = new Settlement(UUID.randomUUID(), "Witchshaw", 0);
    final Map<UUID, Folk> folk = new HashMap<>();
    final List<Tale> tales = new ArrayList<>();
    final Set<Set<UUID>> kin = new HashSet<>();

    Folk add(String name, String... traits) {
        Folk f = new Folk(UUID.randomUUID(), s.id, name);
        f.traits.addAll(List.of(traits));
        s.people.add(new Townsperson(f.id, null));
        folk.put(f.id, f);
        return f;
    }

    Townsperson body(Folk f) {
        return s.person(f.id).orElseThrow();
    }

    TaleRules.View on(long day) {
        return new TaleRules.View(s, folk, BOOK, JOBS, (a, b) -> kin.contains(Set.of(a, b)), day);
    }

    List<TaleRules.Turn> day(long day) {
        return TaleRules.day(tales, on(day), List.of(), new Random(day));
    }

    void friends(Folk a, Folk b) {
        FolkRules.tie(a, b, Tie.Kind.FRIEND, Tie.Kind.FRIEND, 0);
    }

    @Test
    void aFriendsLoanIsRealMoneyAndComesBack() {
        Folk poor = add("Wren"), rich = add("Tobin");
        friends(poor, rich);
        body(rich).purse = 800;
        poor.remember(new Memory("refused_market", -4, 1, 4), 1);
        assertEquals("opened", day(1).get(0).what());
        assertEquals(700, body(rich).purse);
        assertEquals(100, body(poor).purse);
        body(poor).purse = 250;
        assertEquals("paid", day(3).get(0).what());
        assertEquals(150, body(poor).purse);
        assertEquals(800, body(rich).purse);
    }

    @Test
    void aLoanNeverPaidTurnsAColdLenderAndNotAKindOne() {
        for (String trait : List.of("cold", "kind")) {
            tales.clear();
            s.people.clear();
            folk.clear();
            Folk poor = add("Wren"), rich = add("Tobin", trait);
            friends(poor, rich);
            body(rich).purse = 800;
            poor.remember(new Memory("refused_market", -4, 1, 4), 1);
            day(1);
            body(poor).purse = 0;
            day(1 + TaleRules.DEBT_DAYS);
            boolean feud = tales.stream().anyMatch(t -> t.open() && t.kind == Tale.Kind.FEUD && t.cause.equals("debt"));
            assertEquals(trait.equals("cold"), feud);
            assertEquals(feud ? Tie.Kind.RIVAL : Tie.Kind.FRIEND, poor.tie(rich.id).orElseThrow().kind());
        }
    }

    @Test
    void aSlainFriendIsHeldAgainstTheWatchUntilTheyAreLaidToRest() {
        Folk dead = add("Mara"), friend = add("Hal"), guard = add("Aldo");
        friends(dead, friend);
        body(guard).profession = com.cybersicilian.exile_commons.town.Duties.GUARD;
        s.people.remove(body(dead));
        TaleRules.died(tales, on(1), dead.id, dead.name, List.copyOf(dead.ties.values()), true, null, 0, new Random(1));
        Tale t = tales.get(0);
        assertEquals(Tale.Kind.BLAME, t.kind);
        assertTrue(t.between(friend.id, guard.id));
        friend.remember(new Memory("laid_to_rest", 2, 2, 5, dead.id, dead.name), 2);
        assertEquals("forgiven", day(2).get(0).what());
        assertFalse(t.open());
    }

    @Test
    void theUnburiedMakeAFeud() {
        Folk dead = add("Mara"), friend = add("Hal"), guard = add("Aldo");
        friends(dead, friend);
        body(guard).profession = com.cybersicilian.exile_commons.town.Duties.GUARD;
        s.people.remove(body(dead));
        TaleRules.died(tales, on(1), dead.id, dead.name, List.copyOf(dead.ties.values()), true, null, 0, new Random(1));
        day(1 + TaleRules.BLAME_DAYS);
        assertTrue(tales.stream().anyMatch(t -> t.open() && t.cause.equals("death") && t.between(friend.id, guard.id)));
    }

    @Test
    void peaceNeedsBothSidesAskedByTheSameCharacter() {
        Folk a = add("Wren"), b = add("Tobin");
        UUID me = UUID.randomUUID(), you = UUID.randomUUID();
        TaleRules.atOdds(tales, on(1), a.id, b.id, "quarrel", "", 3);
        Tale t = tales.get(0);
        assertEquals(TaleRules.Word.REFUSED, TaleRules.plead(t, on(1), a.id, me, -50, g -> true));
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), a.id, me, 10, g -> true));
        assertEquals(TaleRules.Word.WAITING, TaleRules.plead(t, on(1), a.id, me, 10, g -> true));
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), b.id, you, 10, g -> true), "another's word starts over");
        assertEquals(TaleRules.Word.MENDED, TaleRules.plead(t, on(1), a.id, you, 10, g -> true));
        assertEquals(Tie.Kind.FRIEND, a.tie(b.id).orElseThrow().kind());
        assertEquals("mended", a.tie(b.id).orElseThrow().why());
    }

    @Test
    void aRaidCoolsAFeud() {
        Folk a = add("Wren"), b = add("Tobin");
        TaleRules.atOdds(tales, on(1), a.id, b.id, "quarrel", "", 2);
        FolkRules.raided(folk.values(), 1);
        assertTrue(day(2).stream().anyMatch(t -> t.what().equals("raid") || t.what().equals("mended")));
    }

    @Test
    void aFriendWhoHopedIsJilted() {
        Folk a = add("Wren"), b = add("Tobin"), c = add("Hal");
        friends(a, c);
        c.want = new Wants.Want(Wants.Kind.COUPLE, null, "", 0, 0);
        FolkRules.TieFormed f = FolkRules.tie(a, b, Tie.Kind.COUPLE, Tie.Kind.COUPLE, 1);
        TaleRules.day(tales, on(1), List.of(f), new Random(1));
        assertEquals("heart", tales.get(0).cause);
        assertTrue(tales.get(0).between(b.id, c.id));
    }

    @Test
    void anApprenticeKeepsTheirWordToTheDead() {
        Folk master = add("Mara"), young = add("Hal");
        FolkRules.tie(master, young, Tie.Kind.MENTOR, Tie.Kind.APPRENTICE, 0);
        body(young).profession = "mason";
        s.people.remove(body(master));
        TaleRules.died(tales, on(1), master.id, master.name, List.copyOf(master.ties.values()), false, JOBS.get("mason"), 3, new Random(1));
        folk.remove(master.id);
        assertEquals(Tale.Kind.VOW, tales.get(0).kind);
        assertTrue(day(2).isEmpty());
        body(young).addXp("masonry", 1_000_000);
        assertEquals("kept", day(3).get(0).what());
    }

    @Test
    void peaceGiftUsesTheSameTrustBoundaryAsPleading() {
        Folk a = add("Wren"), b = add("Tobin");
        UUID me = UUID.randomUUID(), other = UUID.randomUUID();
        body(a).profession = "mason";
        TaleRules.atOdds(tales, on(1), a.id, b.id, "blows", "", TaleRules.SIDES_AT);
        Tale t = tales.get(0);
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), a.id, me, 25, g -> true));
        for (int regard : new int[] {-1, 0, 24}) {
            assertFalse(TaleErrands.eligible(t, regard));
            assertEquals(TaleRules.Word.REFUSED, TaleRules.plead(t, on(1), b.id, me, regard, g -> true));
        }
        assertTrue(TaleErrands.eligible(t, 25));
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), b.id, other, 25, g -> true));
        assertEquals(other, t.broker);
        t.heat = TaleRules.SIDES_AT - 1;
        assertFalse(TaleErrands.eligible(t, -1));
        assertTrue(TaleErrands.eligible(t, 0));
    }

    @Test
    void hotFeudWithoutSuitableGiftStillNeedsBothFriendlyPledges() {
        Folk a = add("Wren"), b = add("Tobin");
        UUID me = UUID.randomUUID();
        TaleRules.atOdds(tales, on(1), a.id, b.id, "blows", "", TaleRules.SIDES_AT);
        Tale t = tales.get(0);
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), a.id, me, 25, g -> false));
        assertTrue(TaleAsks.want(t, s, JOBS, 1).isEmpty());
        assertEquals(TaleRules.Word.REFUSED, TaleRules.plead(t, on(1), b.id, me, 24, g -> false));
        assertTrue(t.open());
        assertEquals(TaleRules.Word.MENDED, TaleRules.plead(t, on(1), b.id, me, 25, g -> false));
        assertEquals(Tie.Kind.FRIEND, a.tie(b.id).orElseThrow().kind());
    }

    @Test
    void ordinaryErrandsRemainAvailableAtNeutral() {
        for (Tale.Kind kind : List.of(Tale.Kind.BLAME, Tale.Kind.VOW)) {
            Tale t = new Tale(UUID.randomUUID(), s.id, kind, UUID.randomUUID(), "A", UUID.randomUUID(), "B",
                    "", "", null, 1);
            t.heat = TaleRules.SIDES_AT;
            assertFalse(TaleErrands.eligible(t, -1));
            assertTrue(TaleErrands.eligible(t, 0));
            assertTrue(TaleErrands.eligible(t, 24));
        }
    }

    @Test
    void aHotFeudWantsAGiftAndTheGiftEndsIt() {
        Folk a = add("Wren"), b = add("Tobin");
        body(a).profession = "mason";
        UUID me = UUID.randomUUID();
        TaleRules.atOdds(tales, on(1), a.id, b.id, "blows", "", TaleRules.SIDES_AT);
        Tale t = tales.get(0);
        assertTrue(TaleAsks.want(t, s, JOBS, 1).isEmpty());
        assertEquals(TaleRules.Word.AGREED, TaleRules.plead(t, on(1), a.id, me, 60, g -> true));
        assertEquals(TaleRules.Word.GIFT, TaleRules.plead(t, on(1), b.id, me, 60, g -> true));
        assertEquals(new TaleAsks.Want(b.id, "stone", TaleAsks.GIFT_UNITS), TaleAsks.want(t, s, JOBS, 1).orElseThrow());
        TaleAsks.given(t, on(1), me, "Me");
        assertEquals("brokered", t.ended);
        assertEquals(Tie.Kind.FRIEND, a.tie(b.id).orElseThrow().kind());
        assertTrue(TaleAsks.want(t, s, JOBS, 1).isEmpty());
    }

    @Test
    void aWakeSettlesABlame() {
        Folk dead = add("Mara"), friend = add("Hal"), guard = add("Aldo");
        friends(dead, friend);
        body(guard).profession = com.cybersicilian.exile_commons.town.Duties.GUARD;
        s.people.remove(body(dead));
        TaleRules.died(tales, on(1), dead.id, dead.name, List.copyOf(dead.ties.values()), true, null, 0, new Random(1));
        Tale t = tales.get(0);
        assertEquals(friend.id, TaleAsks.want(t, s, JOBS, 1).orElseThrow().asker());
        TaleAsks.given(t, on(2), UUID.randomUUID(), "Me");
        assertFalse(t.open());
        day(1 + TaleRules.BLAME_DAYS);
        assertTrue(tales.stream().noneMatch(Tale::open), "no feud comes of it");
    }

    @Test
    void practiceBringsAnApprenticeToTheirWord() {
        Folk master = add("Mara"), young = add("Hal");
        FolkRules.tie(master, young, Tie.Kind.MENTOR, Tie.Kind.APPRENTICE, 0);
        body(young).profession = "mason";
        s.people.remove(body(master));
        TaleRules.died(tales, on(1), master.id, master.name, List.copyOf(master.ties.values()), false, JOBS.get("mason"), 3, new Random(1));
        folk.remove(master.id);
        Tale t = tales.get(0);
        assertEquals("tools", TaleAsks.want(t, s, JOBS, 1).orElseThrow().good());
        TaleAsks.given(t, on(1), UUID.randomUUID(), "Me");
        assertEquals(2, body(young).level("masonry"));
        assertTrue(t.open());
        assertTrue(TaleAsks.want(t, s, JOBS, 2).isEmpty(), "they work through it first");
        assertTrue(TaleAsks.want(t, s, JOBS, 1 + TaleAsks.PRACTICE_DAYS).isPresent());
        TaleAsks.given(t, on(1 + TaleAsks.PRACTICE_DAYS), UUID.randomUUID(), "Me");
        assertEquals("kept", t.ended);
    }

    /** Fifty people for two years: tales stay few, all of them come to an end, and a day is cheap. */
    @Test
    void aFullTownHasAFewTalesAtATime() {
        Random r = new Random(11);
        for (int i = 0; i < 50; i++) {
            Folk f = add("P" + i, i % 3 == 0 ? "cold" : i % 3 == 1 ? "kind" : "none");
            body(f).purse = r.nextInt(2000);
            body(f).profession = "mason";
        }
        int opened = 0;
        for (long d = 1; d <= 720; d++) {
            FolkRules.DayResult res = FolkRules.day(s, folk, BOOK, JOBS, d, r, 1);
            if (r.nextInt(4) == 0) folk.get(s.people.get(r.nextInt(50)).id).remember(new Memory("refused_market", -4, d, 4), d);
            opened += (int) TaleRules.day(tales, on(d), res.ties(), r).stream().filter(t -> t.what().equals("opened")).count();
            assertTrue(tales.stream().filter(Tale::open).count() <= TaleRules.OPEN_CAP);
            for (Tale t : tales) assertTrue(!t.open() || d - t.since <= TaleRules.FEUD_DAYS, "a tale without end: " + t.kind);
        }
        System.out.println("tales opened in 720 days: " + opened);
        assertTrue(opened > 20, "opened " + opened);
    }
}
