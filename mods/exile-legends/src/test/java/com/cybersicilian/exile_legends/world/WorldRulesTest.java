package com.cybersicilian.exile_legends.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_legends.heat.HeatRules;
import com.cybersicilian.exile_legends.heat.HeatTable;
import com.cybersicilian.exile_legends.seep.SeepRules;
import com.cybersicilian.exile_legends.seep.SeepRules.Face;
import com.cybersicilian.exile_legends.vermin.VerminRules;
import com.cybersicilian.exile_legends.wanderers.WandererGen;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The pure rules of ideas 10 to 13: vermin, seeps, heat and the deep's wanderers. */
class WorldRulesTest {
    // --- vermin ---

    @Test
    void ratsComeToOpenFoodAndCatsKeepThemOff() {
        assertEquals(0, VerminRules.attraction(VerminRules.STORE_MIN - 1, 0, 0));
        double store = VerminRules.attraction(200, 0, 0);
        assertTrue(store > 0);
        assertTrue(VerminRules.attraction(0, 3, 0) > 0, "a garbage heap alone draws rats");
        double base = VerminRules.spawnChance(store, 0, 0, 0, false);
        assertTrue(VerminRules.spawnChance(store, 0, 0, 0, true) > base);
        assertTrue(VerminRules.spawnChance(store, 0, 0, 1, false) < base / 2);
        assertTrue(VerminRules.spawnChance(store, 0, 2, 0, false) < base);
        assertEquals(0, VerminRules.spawnChance(store, VerminRules.RAT_CAP, 0, 0, true));
        assertTrue(VerminRules.spawnChance(1.0, 0, 0, 0, true) <= 0.6);
    }

    @Test
    void wolvesFollowThinnedHerdsForAWhile() {
        VerminRules.Herd h = new VerminRules.Herd();
        boolean started = false;
        for (int i = 0; i < VerminRules.KILLS_FOR_WOLVES; i++) started |= h.addKill(10);
        assertTrue(started);
        assertTrue(h.hungry(10));
        assertTrue(h.hungry(10 + VerminRules.HUNGRY_DAYS - 1));
        assertTrue(!h.hungry(10 + VerminRules.HUNGRY_DAYS));
        // Kills spread thin over weeks never add up.
        VerminRules.Herd slow = new VerminRules.Herd();
        for (int d = 0; d < 60; d += 2) assertTrue(!slow.addKill(d));
        assertEquals(0, VerminRules.wolfChance(false, true, 0, true));
        assertEquals(0, VerminRules.wolfChance(true, false, 0, true));
        assertEquals(0, VerminRules.wolfChance(true, true, VerminRules.WOLF_CAP, true));
        assertTrue(VerminRules.wolfChance(true, true, 0, true) > VerminRules.wolfChance(true, true, 0, false));
        assertNotEquals(VerminRules.region(0, 0), VerminRules.region(512, 0));
        assertEquals(VerminRules.region(0, 0), VerminRules.region(511, 511));
        assertNotEquals(VerminRules.region(-1, 0), VerminRules.region(0, 0));
    }

    // --- seeps ---

    private static Face[] faces(Face down, Face up, Face n, Face s, Face w, Face e) {
        return new Face[] {down, up, n, s, w, e};
    }

    @Test
    void seepPushesSidewaysFirstAndSealsAndDries() {
        Face[] tunnel = faces(Face.STONE, Face.OPEN, Face.OPEN, Face.STONE, Face.STONE, Face.STONE);
        for (int roll = 0; roll < 10; roll++) {
            SeepRules.Decision d = SeepRules.decide(tunnel, 5, roll);
            assertEquals(SeepRules.Action.PUSH, d.action());
            assertEquals(2, d.face(), "water goes out north, not up, while north is open");
        }
        Face[] ceiling = faces(Face.STONE, Face.OPEN, Face.STONE, Face.STONE, Face.STONE, Face.STONE);
        assertEquals(1, SeepRules.decide(ceiling, 5, 3).face());
        assertEquals(SeepRules.Action.DRY, SeepRules.decide(tunnel, 0, 0).action());
        Face[] sealed = faces(Face.STONE, Face.SEAL, Face.SEAL, Face.STONE, Face.STONE, Face.STONE);
        assertEquals(SeepRules.Action.SEALED, SeepRules.decide(sealed, 5, 0).action());
        Face[] cobbled = faces(Face.STONE, Face.SEAL, Face.OTHER, Face.STONE, Face.STONE, Face.STONE);
        assertEquals(SeepRules.Action.IDLE, SeepRules.decide(cobbled, 5, 0).action(), "cobble blocks but does not seal");
        Face[] flooded = faces(Face.STONE, Face.WATER, Face.WATER, Face.STONE, Face.STONE, Face.STONE);
        assertEquals(SeepRules.Action.IDLE, SeepRules.decide(flooded, 5, 0).action());
        Face[] buried = faces(Face.STONE, Face.STONE, Face.STONE, Face.STONE, Face.STONE, Face.STONE);
        assertEquals(SeepRules.Action.IDLE, SeepRules.decide(buried, 5, 0).action());
    }

    // --- heat ---

    @Test
    void heatReadsTheTableConservatively() {
        HeatTable t = new HeatTable(List.of(
                HeatTable.Material.never("#exile_frontier:foundry_stone"),
                new HeatTable.Material("#minecraft:planks", 300, HeatTable.NEVER),
                new HeatTable.Material("#c:storage_blocks/tin", HeatTable.NEVER, 232),
                new HeatTable.Material("#c:storage_blocks/iron", HeatTable.NEVER, 1538),
                new HeatTable.Material("minecraft:ice", HeatTable.NEVER, 0)), 600, 1000);
        HeatTable.Material wood = t.first(m -> m.equals("#minecraft:planks"));
        HeatTable.Material tin = t.first(m -> m.equals("#c:storage_blocks/tin"));
        HeatTable.Material iron = t.first(m -> m.equals("#c:storage_blocks/iron"));
        HeatTable.Material ice = t.first(m -> m.equals("minecraft:ice"));
        HeatTable.Material foundry = t.first(m -> m.startsWith("#exile_frontier") || m.equals("#minecraft:planks"));
        assertNull(t.first(m -> false));
        assertEquals(HeatRules.Reaction.IGNITE, HeatRules.react(wood, HeatRules.Source.FIRE, t, false));
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(tin, HeatRules.Source.FIRE, t, false), "metals only run beside lava");
        assertEquals(HeatRules.Reaction.MELT, HeatRules.react(tin, HeatRules.Source.LAVA, t, false));
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(iron, HeatRules.Source.LAVA, t, false));
        assertEquals(HeatRules.Reaction.THAW, HeatRules.react(ice, HeatRules.Source.FIRE, t, true));
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(ice, HeatRules.Source.FIRE, t, false), "outdoors the weather decides");
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(foundry, HeatRules.Source.LAVA, t, true), "first row wins: Foundry stone never");
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(null, HeatRules.Source.LAVA, t, true));
        HeatTable.Material hay = new HeatTable.Material("minecraft:hay_block", 250, HeatTable.NEVER);
        assertEquals(HeatRules.Reaction.IGNITE, HeatRules.react(hay, HeatRules.Source.HEARTH, t, false), "hay catches from a stove");
        assertEquals(HeatRules.Reaction.NONE, HeatRules.react(wood, HeatRules.Source.HEARTH, t, false), "a plank wall by a stove is safe");
        assertEquals(HeatRules.Reaction.THAW, HeatRules.react(ice, HeatRules.Source.HEARTH, t, true), "a hearth thaws a warm hut");
    }

    // --- wanderers ---

    @Test
    void oneWandererPerBandSeededAndFarFromTheFoundry() {
        List<WandererGen.Spec> a = WandererGen.generate(2027, WandererGen.DEFAULTS);
        List<WandererGen.Spec> b = WandererGen.generate(2027, WandererGen.DEFAULTS);
        assertEquals(a, b);
        assertNotEquals(a, WandererGen.generate(2028, WandererGen.DEFAULTS));
        assertEquals(WandererGen.BANDS.size(), a.size());
        for (long seed = 0; seed < 100; seed++) {
            List<WandererGen.Spec> s = WandererGen.generate(seed, WandererGen.DEFAULTS);
            assertNotEquals(s.get(0).body().id(), s.get(1).body().id());
            assertNotEquals(s.get(0).ability().id(), s.get(1).ability().id());
            for (WandererGen.Spec w : s) {
                assertTrue(w.band().contains(w.lairY()));
                double d = Math.sqrt((double) w.lairX() * w.lairX() + (double) w.lairZ() * w.lairZ());
                assertTrue(d >= 599 && d <= 1601, "lair at " + d);
                assertTrue(w.title().startsWith(w.name() + ", the "));
            }
        }
        // Bands don't overlap and stay above bedrock.
        WandererGen.Band up = WandererGen.BANDS.get(0), low = WandererGen.BANDS.get(1);
        assertTrue(low.maxY() < up.minY());
        assertTrue(low.minY() > -64);
        WandererGen.Tables empty = new WandererGen.Tables(List.of(), List.of(), List.of(), List.of(), List.of());
        assertEquals(2, WandererGen.generate(1, empty).size());
    }
}
