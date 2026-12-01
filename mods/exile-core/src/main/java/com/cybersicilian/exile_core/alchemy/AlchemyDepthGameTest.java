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
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1219 and Ian's 1 Dec 2026 calls: the loaded tables give the cauldron depth, position alone decides what brews, and
 * the ten core ingredients each move one even leg. Every node stays within its map's range and can be brewed, a node
 * below or above the surface can be reached with other reagents than the first solution's, and an old recipe that no
 * longer lands is re-solved from memory on login.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemyDepthGameTest {
    private AlchemyDepthGameTest() {}

    /** The ten core ingredients (gen_alchemy.py CORE): the eight headings across the plan, then up and down. */
    static final List<String> CORE = List.of("grain", "apple", "sugar", "red_cap", "rotten_flesh",
            "wood_ash", "coal", "egg", "bone_ash", "magnetite_dust");

    @GameTest(template = "empty")
    public static void theCoreTenMoveOneEvenLegEach(GameTestHelper h) {
        double len = -1;
        for (String id : CORE) {
            AlchemyIngredient ing = AlchemyTables.ingredient(id);
            h.assertTrue(ing != null, "the roster has the core ingredient " + id);
            h.assertTrue(ing.legs().size() == 1, id + " moves in one leg, got " + ing.legs());
            double l = ing.end().length();
            if (len < 0) len = l;
            h.assertTrue(Math.abs(l - len) < 1e-3, id + " moves as far as the others: " + l + " against " + len);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyNodeIsWithinItsMapsDepth(GameTestHelper h) {
        for (AlchemyTables.MapEntry e : AlchemyTables.maps())
            for (AlchemyMap.Node n : e.map().nodes())
                h.assertTrue(Math.abs(n.pos().z()) <= e.map().depth() + 1e-9, e.map().id() + "/" + n.id() + " is within the map's depth");
        h.succeed();
    }

    /** Two different reagents can make the same brew: take away every reagent the first solution used, and solve again. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aRaisedOrSunkNodeTakesOtherReagentsToo(GameTestHelper h) {
        Map<String, AlchemyIngredient> all = AlchemyTables.ingredientRules();
        AlchemySkill.Brewer b = AlchemySkill.Brewer.of(1);
        for (AlchemyTables.MapEntry e : AlchemyTables.maps()) {
            for (AlchemyMap.Node n : e.map().nodes()) {
                if (Math.abs(n.pos().z()) < 0.5) continue;
                List<AlchemyStep> first = AlchemySolver.solve(e.map(), AlchemyEffects.CFG, b, List.of(n.id()), all, List.of()).orElse(null);
                h.assertTrue(first != null, "no way to brew " + e.map().id() + "/" + n.id());
                Map<String, AlchemyIngredient> others = new HashMap<>(all);
                for (AlchemyStep st : first)
                    if (st instanceof AlchemyStep.Add add && all.get(add.ingredient()).reagent()) others.remove(add.ingredient());
                h.assertTrue(AlchemySolver.solve(e.map(), AlchemyEffects.CFG, b, List.of(n.id()), others, List.of()).isPresent(),
                        e.map().id() + "/" + n.id() + " needs the very reagents of " + AlchemyStep.encodeAll(first));
            }
        }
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

    /** A Quarry draught card whose steps no longer reach it (they steer north) is re-solved from memory on login. */
    @GameTest(template = "empty")
    public static void anOldRememberedRecipeIsReSolvedOnLogin(GameTestHelper h) {
        AlchemyMap water = AlchemyTables.map("water").map();
        List<AlchemyStep> old = List.of(new AlchemyStep.Add("grain", 1),
                new AlchemyStep.Stir(20), new AlchemyStep.Heat(), new AlchemyStep.Heat(), new AlchemyStep.Heat());
        AlchemyRecipeCard card = new AlchemyRecipeCard("water", old, BrewKind.DRAUGHT, List.of("quarry_draught"));
        Map<String, AlchemyIngredient> ingredients = AlchemyTables.ingredientRules();
        h.assertFalse(AlchemySolver.makes(card, water, AlchemyEffects.CFG, AlchemySkill.Brewer.of(1), ingredients),
                "the old steps miss the node");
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
        h.assertTrue(RememberedBrews.resolve(p) == 0, "once: a re-solved recipe stays as it is");
        m.clear();
        h.succeed();
    }

    /** A reagent never moves the marker across the plan: stirred out alone, it stays over the centre at its depth. */
    @GameTest(template = "empty")
    public static void aLoneReagentRisesOverTheCentre(GameTestHelper h) {
        h.assertTrue(stirred("water", "bone_ash").near(new Vec3(0, 0, 2), 1e-9), "bone ash lifts the brew straight up");
        h.assertTrue(stirred("resonant", "resonium_reagent").near(new Vec3(0, 18, 7), 1e-9),
                "an element's reagent carries the brew out toward its far region as it lifts it");
        h.succeed();
    }

    static Vec3 stirred(String base, String ingredient) {
        AlchemyCauldron c = new AlchemyCauldron(AlchemyTables.map(base).map(), AlchemyEffects.CFG, AlchemySkill.Brewer.of(1));
        c.add(AlchemyTables.ingredient(ingredient), 1);
        for (int i = 0; i < 100 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        return c.marker();
    }
}
