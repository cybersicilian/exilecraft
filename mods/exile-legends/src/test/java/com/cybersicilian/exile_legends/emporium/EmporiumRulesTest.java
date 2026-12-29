package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_legends.emporium.DoorRules.Door;
import com.cybersicilian.exile_legends.emporium.DoorRules.Verdict;
import com.cybersicilian.exile_legends.emporium.Oddments.Lot;
import com.cybersicilian.exile_legends.emporium.Oddments.PoolItem;
import com.cybersicilian.exile_legends.emporium.Oddments.Tables;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Rhev Boul's door rules (Ian, 2026-12-04) and his junk. */
class EmporiumRulesTest {
    @Test
    void stockExclusionsPreserveOriginalActsAndOtherSeeds() {
        var wheat = new PoolItem("minecraft:wheat_seeds", 0);
        var grist = new PoolItem("mysticalagriculture:diamond_seeds", 9);
        var egg = new PoolItem("minecraft:dragon_egg", 8);
        var tool = new PoolItem("mysticalagradditions:supremium_paxel", 9);
        var all = List.of(wheat, grist, egg, tool);
        assertEquals(List.of(wheat, tool), Oddments.stock(all,
                List.of("mysticalagriculture:*_seeds", "minecraft:dragon_egg")));
        assertEquals(all, Oddments.stock(all, List.of()));
        assertEquals(4, all.size());
    }

    private static final String OVER = "minecraft:overworld";

    @Test
    void theFirstDoorMayOpen() {
        assertEquals(Verdict.OK, DoorRules.check(new Door(OVER, 0, 64, 0), false, Set.of(), null, 0, 0));
    }

    @Test
    void neverTwiceAtTheSameTime() {
        assertEquals(Verdict.OPEN_NOW, DoorRules.check(new Door(OVER, 500, 64, 500), true, Set.of(), null, 0, 30));
    }

    @Test
    void neverTwiceWithinAWeek() {
        Door last = new Door(OVER, 0, 64, 0);
        Door far = new Door(OVER, 1000, 64, 1000);
        assertEquals(Verdict.TOO_SOON, DoorRules.check(far, false, Set.of(last), last, 10, 16));
        assertEquals(Verdict.OK, DoorRules.check(far, false, Set.of(last), last, 10, 17));
    }

    @Test
    void neverTheSameDoorTwice() {
        Door a = new Door(OVER, 0, 64, 0);
        Door b = new Door(OVER, 1000, 64, 1000);
        assertEquals(Verdict.SAME_DOOR, DoorRules.check(a, false, Set.of(a, b), b, 0, 100));
    }

    @Test
    void neverWithinFourChunksOfTheLastDoor() {
        Door last = new Door(OVER, 0, 64, 0);
        assertEquals(Verdict.TOO_CLOSE, DoorRules.check(new Door(OVER, 4 * 16 + 15, 70, -60), false, Set.of(last), last, 0, 50));
        assertEquals(Verdict.OK, DoorRules.check(new Door(OVER, 5 * 16, 64, 0), false, Set.of(last), last, 0, 50));
        assertEquals(Verdict.OK, DoorRules.check(new Door("minecraft:the_nether", 3, 64, 3), false, Set.of(last), last, 0, 50));
    }

    @Test
    void aFlamingoRaisesTheChanceNearby() {
        Door door = new Door(OVER, 100, 64, 100);
        assertTrue(DoorRules.nearFlamingo(door, List.of(new Door(OVER, 120, 64, 110)), 32));
        assertFalse(DoorRules.nearFlamingo(door, List.of(new Door(OVER, 200, 64, 100)), 32));
        assertFalse(DoorRules.nearFlamingo(door, List.of(new Door("minecraft:the_nether", 100, 64, 100)), 32));
        assertEquals(0.08, DoorRules.chance(0.02, 4, true), 1e-9);
        assertEquals(0.02, DoorRules.chance(0.02, 4, false), 1e-9);
    }

    @Test
    void aBanLastsUntilItsDay() {
        assertTrue(DoorRules.banned(40L, 39));
        assertFalse(DoorRules.banned(40L, 40));
        assertFalse(DoorRules.banned(null, 0));
    }

    private static final Tables TABLES = new Tables(8, 0.6, 0.5, 0.5, 1.0, 10,
            List.of("minecraft:infinity", "minecraft:sharpness"), List.of("{owner}'s {item}", "{item} of {place}", "{item} Mk. {num}"),
            List.of("Gerald"), List.of("Tuesday"), List.of("Found in {place}."), List.of(1, 7));

    @Test
    void stockStaysWithinTheShoppersActAndOneBeyond() {
        List<PoolItem> pool = List.of(new PoolItem("a:dirt", 0), new PoolItem("a:stick", 0), new PoolItem("a:rope", 1),
                new PoolItem("a:lamp", 2), new PoolItem("a:laser", 8), new PoolItem("a:fish", 1));
        for (int seed = 0; seed < 50; seed++) {
            List<Lot> lots = Oddments.roll(new Random(seed), pool, TABLES, 1);
            Set<String> seen = new HashSet<>();
            int beyond = 0;
            for (Lot l : lots) {
                assertTrue(seen.add(l.item()), "no item twice");
                assertTrue(l.act() <= 2, "nothing two acts ahead");
                if (l.act() == 2) beyond++;
                assertTrue(l.count() == 1 || l.count() == 7);
                l.enchants().forEach(e -> assertTrue(e.level() >= 1 && e.level() <= 10));
                assertFalse(l.name().contains("{owner}") || l.name().contains("{place}") || l.name().contains("{num}"));
            }
            assertTrue(beyond <= 1);
            assertEquals(5, lots.size(), "every distinct item up to act 1 plus the lamp");
        }
    }

    @Test
    void theSameSeedRollsTheSameStock() {
        List<PoolItem> pool = List.of(new PoolItem("a:dirt", 0), new PoolItem("a:stick", 0), new PoolItem("a:rope", 0));
        assertEquals(Oddments.roll(new Random(7), pool, TABLES, 0), Oddments.roll(new Random(7), pool, TABLES, 0));
    }

    @Test
    void knacksNameATableSkillAndStayInBounds() {
        Tables t = new Tables(3, 0, 0, 0, 0, 1, List.of(), List.of("{item}"), List.of("Gerald"), List.of("Tuesday"),
                List.of(), List.of(1), 1.0, 5, List.of("hugging", "getting_lost"));
        List<PoolItem> pool = List.of(new PoolItem("a:dirt", 0), new PoolItem("a:stick", 0), new PoolItem("a:rope", 0));
        for (int seed = 0; seed < 50; seed++) {
            for (Lot l : Oddments.roll(new Random(seed), pool, t, 0)) {
                assertEquals(1, l.knacks().size(), "a sure knack comes up once a lot");
                Oddments.Knack k = l.knacks().get(0);
                assertTrue(t.skills().contains(k.skill()));
                assertTrue(k.levels() >= 1 && k.levels() <= 5);
            }
        }
        assertTrue(Oddments.roll(new Random(1), pool, TABLES, 0).stream().allMatch(l -> l.knacks().isEmpty()),
                "no skills listed, no knacks");
    }

    @Test
    void quirksCostExtraAndNothingIsFree() {
        Lot plain = new Lot("a:dirt", 1, List.of(), "", "", 0);
        Lot fancy = new Lot("a:dirt", 1, List.of(new Oddments.Enchant("minecraft:infinity", 3)), "{item} of Tuesday", "", 0);
        assertEquals(24, Oddments.price(0, plain, 3, 5));
        assertEquals(48, Oddments.price(0, fancy, 3, 5));
        assertEquals(5, Oddments.price(1, plain, 1, 5));
        Lot knack = new Lot("a:dirt", 1, List.of(), "", "", 0, List.of(new Oddments.Knack("hugging", 5)));
        assertEquals(48, Oddments.price(0, knack, 3, 5), "a five-level knack doubles the price");
    }
}
