package com.cybersicilian.exile.rules.order;

import com.cybersicilian.exile.rules.story.Reward;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #2112: the four core factions load; standing and rank per character; the Hollowed oath; the Vigil's mark. */
class CoreStandingsTest {
    static final Path DIR = Path.of("../../mods/exile-legends/src/main/resources/data/exile_legends/legends/core_factions");
    static final List<String> CORE = List.of("crown", "starwatch", "hollowed", "vigil");
    static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    static CoreFaction read(String id) {
        try {
            return CoreFaction.parse(id, Files.readString(DIR.resolve(id + ".json")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theFourLoad() {
        for (String id : CORE) {
            CoreFaction f = read(id);
            assertEquals(CoreFaction.LEAD, f.ranks().size(), id);
            // Every core faction has an order line beside it.
            assertTrue(Files.exists(DIR.resolveSibling("orders").resolve(id + ".json")), id + " has an order file");
        }
        assertTrue(read("hollowed").sworn());
        assertEquals("exile_legends:hollowed", read("hollowed").people());
        assertTrue(read("vigil").hidden());
        assertFalse(read("crown").sworn());
    }

    @Test
    void rankIsEarnedAndHeldByStanding() {
        CoreFaction crown = read("crown");
        CoreStandings s = new CoreStandings();
        assertEquals(0, s.rank(A, crown));
        assertTrue(s.earn(A, crown, Reward.Title.Rank.FRIEND));
        assertEquals(1, s.rank(A, crown));
        assertTrue(s.earn(A, crown, Reward.Title.Rank.WARDEN));
        assertEquals(1, s.rank(A, crown), "rank 2 needs its standing");
        s.move(A, crown, crown.rank(2).standing());
        assertEquals(2, s.rank(A, crown));
        assertFalse(s.earn(A, crown, Reward.Title.Rank.FRIEND), "an earned rank never falls");
        s.move(A, crown, -500);
        assertEquals(CoreStandings.MIN, s.standing(A, crown));
        assertEquals(0, s.rank(A, crown), "out of standing, no power");
        assertEquals(0, s.rank(B, crown), "per character");
        // Join all freely: the Starwatch is open to a Crown champion.
        CoreFaction watch = read("starwatch");
        assertTrue(s.earn(A, watch, Reward.Title.Rank.FRIEND));
        assertEquals(1, s.rank(A, watch));
    }

    @Test
    void aTitledBeatGivesTheRankAndTheStandingToHoldIt() {
        CoreFaction crown = read("crown");
        CoreStandings s = new CoreStandings();
        assertTrue(s.award(A, crown, Reward.Title.Rank.CHAMPION));
        assertEquals(3, s.rank(A, crown));
        assertEquals(crown.rank(3).standing(), s.standing(A, crown));
        s.move(A, crown, 30);
        assertFalse(s.award(A, crown, Reward.Title.Rank.WARDEN), "a lower title earns nothing");
        assertEquals(crown.rank(3).standing() + 30, s.standing(A, crown), "and lowers no standing");
        assertFalse(s.award(A, read("hollowed"), Reward.Title.Rank.FRIEND), "no Hollowed title before the oath");
    }

    @Test
    void theHollowedAreSwornAndTheirBandsSpareTheSworn() {
        CoreFaction h = read("hollowed");
        CoreStandings s = new CoreStandings();
        assertFalse(s.earn(A, h, 1), "no rank before the oath");
        assertFalse(s.spared(A, h));
        assertTrue(s.swear(A, h, CoreFaction.Oath.DEFECTOR));
        assertTrue(s.spared(A, h));
        assertEquals(1, s.rank(A, h));
        assertFalse(s.spared(B, h));
        assertFalse(s.swear(A, read("crown"), CoreFaction.Oath.KINSHIP), "the Crown takes no oath");
    }

    @Test
    void theVigilsMarkAndSaving() {
        CoreFaction v = read("vigil");
        CoreStandings s = new CoreStandings();
        assertFalse(s.seesMark(B, v, false));
        assertTrue(s.seesMark(B, v, true), "the law's inquiry sees it");
        s.earn(A, v, 1);
        assertTrue(s.seesMark(A, v, false));
        assertTrue(s.seesMark(B, read("crown"), false));
        CoreStandings back = new CoreStandings();
        back.restore(s.entries());
        assertEquals(s.entries(), back.entries());
        assertThrows(IllegalArgumentException.class, () -> CoreFaction.parse("x", "{\"ranks\": []}"));
    }

    @Test
    void quartermasterStockOpensByRank() {
        CoreStandings s = new CoreStandings();
        for (String id : CORE) {
            CoreFaction f = read(id);
            assertFalse(f.stock().isEmpty(), id + " quartermaster should carry stock");
            assertTrue(f.stockAt(0).isEmpty(), id + " rank 0 sees nothing");
            assertFalse(f.stockAt(1).isEmpty(), id + " rank 1 sees rank-1 stock");
            assertTrue(f.stockAt(CoreFaction.LEAD).size() > f.stockAt(1).size(), id + " higher ranks open more stock");
        }
        CoreFaction crown = read("crown");
        assertTrue(s.stock(A, crown).isEmpty());
        s.award(A, crown, Reward.Title.Rank.FRIEND);
        assertTrue(s.stock(A, crown).contains("minecraft:white_banner"));
        assertFalse(s.stock(A, crown).contains("minecraft:lantern"), "Friend of the Crown must not see rank-2 stock");
        s.award(A, crown, Reward.Title.Rank.WARDEN);
        assertTrue(s.stock(A, crown).contains("minecraft:lantern"), "Warden of a Road opens rank-2 stock");
    }
}
