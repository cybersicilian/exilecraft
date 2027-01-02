package com.cybersicilian.exile_core.survey;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile.rules.body.BodyConfig;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.agility.Agility;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ExposureTable;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.FoodPoisoningEvent;
import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #19 in a dev world: the survey layers follow Exploration and tools, Agility saves effort, a poisoned meal
 * reaches the body, exposure data sets lung sickness in, and the body's numbers come from its config file. A fake
 * player stands in: the mock player's login trips First Aid's attachment sync on the test server.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MovementAndSicknessGameTest {
    private MovementAndSicknessGameTest() {}

    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "exile_test_19"));
    }

    @GameTest(template = "empty")
    public static void surveyLayersFollowLevelAndTools(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        helper.assertTrue(Survey.layers(p).isEmpty(), "no paper, no map");
        p.getInventory().add(new ItemStack(Items.PAPER));
        p.getInventory().add(new ItemStack(Items.CHARCOAL));
        p.getInventory().add(new ItemStack(Survey.BRASS_COMPASS.get()));
        p.getInventory().add(new ItemStack(Survey.SURVEY_CHAIN.get()));
        helper.assertTrue(Survey.layers(p).equals(EnumSet.of(Layer.OUTLINE)), "level 1 draws the outline only, got " + Survey.layers(p));
        ExileXp.of(p).progress().addXp(Skill.EXPLORATION, XpCurve.xpForLevel(Survey.SETTINGS.get().terrainLevel()));
        helper.assertTrue(Survey.layers(p).equals(EnumSet.of(Layer.OUTLINE, Layer.TERRAIN)), "compass and chain at 15, got " + Survey.layers(p));
        helper.succeed();
    }

    /** #1191: each survey tool has a recipe at its station (the star chart's legendary ink is Iron's Spellbooks'). */
    @GameTest(template = "empty")
    public static void surveyToolsAreMadeAtTheirStations(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var recipes = helper.getLevel().getServer().getRecipeManager();
        Map<String, String> stationOf = Map.of("brass_compass", "workbench", "survey_chain", "workbench", "sextant", "workbench",
                "resonance_theodolite", "engineering_bench", "star_chart", "workbench");
        stationOf.forEach((tool, station) -> {
            if (tool.equals("star_chart") && !ModList.get().isLoaded("irons_spellbooks")) return;
            var holder = recipes.byKey(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "survey/" + tool));
            helper.assertTrue(holder.isPresent(), "no recipe for the " + tool);
            ItemStack out = holder.get().value().getResultItem(registries);
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(out.getItem()).getPath().equals(tool), tool + " recipe makes " + out);
            ResourceLocation at = StationAssignments.INSTANCE.assign(holder.get(), registries).station();
            helper.assertTrue(at.getPath().equals(station), tool + " is made at " + at + ", not the " + station);
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void agilitySavesStaminaOnTheSameMoves(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        helper.assertTrue(Agility.allowed(p, Move.ROLL) == Verdict.ALLOWED, "rolls from level 1");
        helper.assertTrue(Agility.allowed(p, Move.WALL_RUN) == Verdict.ALLOWED, "wall runs from level 1");
        double before = Agility.staminaCost(p, 10);
        ExileXp.of(p).progress().addXp(Skill.AGILITY, XpCurve.xpForLevel(65));
        helper.assertTrue(Agility.staminaCost(p, 10) < before, "practice costs less stamina");
        helper.assertTrue(Agility.allowed(p, Move.AIR_DASH) == Verdict.ALLOWED, "the same moves with training");
        helper.assertTrue(Agility.maxStamina(p) == Agility.cfg().baseStamina(), "no Stamina Vessels: the base bar");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void poisonAndDustMakeYouSick(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        helper.assertTrue(ExileBody.cfg().equals(BodyConfig.DEFAULTS), "the body's numbers load from exile_core-body.toml");
        FoodPoisoningEvent poisoned = NeoForge.EVENT_BUS.post(new FoodPoisoningEvent(p, null, null));
        helper.assertTrue(poisoned.isCanceled(), "the body takes food poisoning over");
        helper.assertTrue(ExileBody.data(p).sicknesses().active(Sickness.FOOD_POISONING), "a poisoned meal sets food poisoning in");

        var dust = ExposureTable.INSTANCE.sources(ExposureTable.Trigger.BREAKING);
        helper.assertTrue(!dust.isEmpty(), "Core ships a mining dust source");
        for (int i = 0; i < 2000 && !ExileBody.data(p).sicknesses().active(Sickness.LUNG_SICKNESS); i++) {
            ExileBody.expose(p, dust.get(0).sickness(), dust.get(0).amount());
        }
        helper.assertTrue(ExileBody.data(p).sicknesses().active(Sickness.LUNG_SICKNESS), "enough dust sets lung sickness in");
        helper.succeed();
    }
}
