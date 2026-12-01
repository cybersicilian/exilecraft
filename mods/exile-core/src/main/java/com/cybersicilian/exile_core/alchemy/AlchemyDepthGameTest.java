package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.AlchemySolver;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1219: the loaded tables give the cauldron depth. Reagents walk only vertically, every node carries the depth its
 * reagents add up to and stays within its map's range, every node can still be brewed, and an old recipe that no
 * longer lands is re-solved from memory on login.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemyDepthGameTest {
    private AlchemyDepthGameTest() {}

    /** The proposal's reagent legs (map units, fully ground; + rises, - sinks). */
    static final Map<String, Double> RISE = Map.ofEntries(
            Map.entry("resonium_reagent", 7.0), Map.entry("fulgurium_reagent", 6.0), Map.entry("pyrrhium_reagent", 5.0),
            Map.entry("prismium_reagent", 4.0), Map.entry("shardglass_dust", 3.0), Map.entry("quicklime", 2.5),
            Map.entry("bone_ash", 1.5), Map.entry("magnetite_dust", -2.5), Map.entry("arsenic", -3.0),
            Map.entry("silver_dust", -3.5), Map.entry("mercury", -4.5), Map.entry("gold_dust", -5.0),
            Map.entry("tensium_reagent", -5.0), Map.entry("nullium_reagent", -7.0));

    @GameTest(template = "empty")
    public static void reagentsWalkOnlyVertically(GameTestHelper h) {
        RISE.forEach((id, rise) -> {
            AlchemyIngredient ing = AlchemyTables.ingredient(id);
            h.assertTrue(ing != null, "the roster has " + id);
            h.assertTrue(ing.end().flat().length() < 1e-9 && Math.abs(ing.rise() - rise) < 1e-9,
                    id + " should rise " + rise + " and not move across, ends at " + ing.end());
        });
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyNodeSitsAtItsReagentsDepthWithinItsMap(GameTestHelper h) {
        for (AlchemyTables.MapEntry e : AlchemyTables.maps()) {
            AlchemyMap m = e.map();
            for (AlchemyMap.Node n : m.nodes()) {
                double sum = 0;
                for (String r : n.reagents()) {
                    AlchemyIngredient ing = AlchemyTables.ingredient(r);
                    h.assertTrue(ing != null && ing.reagent(), m.id() + "/" + n.id() + " is keyed to " + r + ", a reagent");
                    sum += ing.rise();
                }
                h.assertTrue(Math.abs(n.pos().z() - sum) < 0.01, m.id() + "/" + n.id() + " sits at " + n.pos().z() + ", its reagents add to " + sum);
                h.assertTrue(Math.abs(n.pos().z()) <= m.depth() + 1e-9, m.id() + "/" + n.id() + " is within the map's depth");
            }
        }
        AlchemyMap.Node trip = AlchemyTables.map("resonant").map().node("round_trip_draught").orElseThrow();
        h.assertTrue(Math.abs(trip.pos().z()) < 1e-9 && trip.reagents().equals(Set.of("nullium_reagent", "resonium_reagent")),
                "Nullium and Resonium cancel: the Round-trip draught sits on the surface, keyed to both");
        h.succeed();
    }

    /** No hole: every node of every base can be brewed by a level-1 brewer from the loaded roster. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyNodeCanStillBeBrewed(GameTestHelper h) {
        Map<String, AlchemyIngredient> ingredients = AlchemyTables.ingredientRules();
        AlchemySkill.Brewer b = AlchemySkill.Brewer.of(1);
        for (AlchemyTables.MapEntry e : AlchemyTables.maps()) {
            for (AlchemyMap.Node n : e.map().nodes()) {
                h.assertTrue(AlchemySolver.solve(e.map(), AlchemyEffects.CFG, b, List.of(n.id()), ingredients, List.of()).isPresent(),
                        "no way to brew " + e.map().id() + "/" + n.id() + " at " + n.pos());
            }
        }
        h.succeed();
    }

    /** A Quarry draught card from before depth (flickerroot, then quicklime across) is re-solved from memory on login. */
    @GameTest(template = "empty")
    public static void anOldRememberedRecipeIsReSolvedOnLogin(GameTestHelper h) {
        AlchemyMap water = AlchemyTables.map("water").map();
        List<AlchemyStep> old = List.of(new AlchemyStep.Add("flickerroot", 1), new AlchemyStep.Add("quicklime", 1),
                new AlchemyStep.Stir(20), new AlchemyStep.Heat(), new AlchemyStep.Heat(), new AlchemyStep.Heat());
        AlchemyRecipeCard card = new AlchemyRecipeCard("water", old, BrewKind.DRAUGHT, List.of("quarry_draught"));
        Map<String, AlchemyIngredient> ingredients = AlchemyTables.ingredientRules();
        h.assertFalse(AlchemySolver.makes(card, water, AlchemyEffects.CFG, AlchemySkill.Brewer.of(1), ingredients),
                "quicklime now only lifts the brew, so the old steps miss the node");
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("exile_depth".getBytes()), "exile_depth"));
        AlchemyMemory m = RememberedBrews.of(p);
        m.clear();
        m.remember(card, 0.5);
        String key = AlchemyMemory.key("water", card.effectIds());
        m.bookmark(key, true);
        h.assertTrue(RememberedBrews.resolve(p) == 1, "one recipe re-solved");
        AlchemyMemory.Recipe r = m.get(key).orElseThrow();
        h.assertTrue(r.bookmarked(), "the bookmark stays");
        h.assertTrue(AlchemySolver.makes(r.card(), water, AlchemyEffects.CFG, AlchemyPlayers.brewer(p), ingredients),
                "the remembered recipe makes the Quarry draught again: " + AlchemyStep.encodeAll(r.card().steps()));
        h.assertTrue(r.card().ingredients().containsKey("quicklime"), "the node's reagent is still in it");
        h.assertTrue(RememberedBrews.resolve(p) == 0, "once: a re-solved recipe stays as it is");
        m.clear();
        h.succeed();
    }

    /** A reagent never moves the marker across the plan: stirred out alone, it stays over the centre at its depth. */
    @GameTest(template = "empty")
    public static void aLoneReagentRisesOverTheCentre(GameTestHelper h) {
        AlchemyMap resonant = AlchemyTables.map("resonant").map();
        AlchemyCauldron c = new AlchemyCauldron(resonant, AlchemyEffects.CFG, AlchemySkill.Brewer.of(1));
        c.add(AlchemyTables.ingredient("resonium_reagent"), 1);
        for (int i = 0; i < 100 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        h.assertTrue(c.marker().near(new Vec3(0, 0, 7), 1e-9), "resonium lifts the brew straight up: " + c.marker());
        h.succeed();
    }
}
