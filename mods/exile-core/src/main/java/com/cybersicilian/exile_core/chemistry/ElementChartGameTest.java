package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyFog;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile_core.workshop.Workshops;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Elements by flame (#1122): a copper ingot isolates copper once (square filled, Chemistry XP paid once); the hearth's
 * flame names copper only with a fire lit beside it, and pays its first once; Resonium glimpsed by flame shows a
 * question mark on the Ledger's Chart until isolated; isolating potassium clears brew-map fog around potash's landing.
 * Needs only vanilla items and Core's data (no ChemLib).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ElementChartGameTest {
    private static final BlockPos HEARTH = new BlockPos(1, 1, 1), FIRE = new BlockPos(1, 1, 2);

    private ElementChartGameTest() {}

    @GameTest(template = "empty")
    public static void firstCopperIngotIsolatesCopperOnce(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "chart_copper");
        Skill chemistry = Skill.named("chemistry");
        Progress progress = ExileXp.of(p).progress();
        helper.assertTrue(ChemistsChart.checkFirsts(p) == 0, "an empty inventory isolates nothing");
        p.getInventory().add(new ItemStack(Items.COPPER_INGOT));
        long before = ExileXp.of(p).xp(chemistry);
        helper.assertTrue(ChemistsChart.checkFirsts(p) == 1, "the first copper ingot isolates copper");
        long once = ExileXp.of(p).xp(chemistry);
        helper.assertTrue(ChemistsChart.checkFirsts(p) == 0, "a held ingot isolates copper only once");
        p.getInventory().add(new ItemStack(Items.COPPER_INGOT, 3));
        helper.assertTrue(ChemistsChart.checkFirsts(p) == 0, "more copper isolates nothing again");
        long after = ExileXp.of(p).xp(chemistry);
        helper.assertTrue(ElementChartData.chart().square(progress, "Cu") == ElementChart.Square.FILLED, "copper's square fills");
        helper.assertTrue(ChartPage.read(ChartPage.write(p)).square("Cu") == ElementChart.Square.FILLED, "the Ledger's Chart shows it");
        MockPlayers.leave(p);
        helper.assertTrue(once > before, "isolating copper paid Chemistry XP");
        helper.assertTrue(after == once, "Chemistry XP is paid once (" + once + " -> " + after + ")");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hearthFlameNamesCopperOnlyWhenLit(GameTestHelper helper) {
        helper.setBlock(HEARTH, Workshops.ROASTING_HEARTH.get().defaultBlockState());
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        ServerPlayer p = MockPlayers.join(helper, "chart_flame");
        ElementChartData.Entry copper = ElementChartData.flameOf(new ItemStack(Items.COPPER_INGOT));
        helper.assertTrue(copper != null && copper.symbol().equals("Cu"), "a copper ingot burns as copper");
        helper.assertTrue(ElementChartData.flameOf(new ItemStack(Items.STICK)) == null, "a stick has no element's flame");
        BlockPos at = helper.absolutePos(HEARTH);
        helper.assertTrue(ChemistsChart.test(p, helper.getLevel(), at, copper).isEmpty(), "a cold hearth reads nothing");
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        Optional<ElementChart.Flame> first = ChemistsChart.test(p, helper.getLevel(), at, copper);
        helper.assertTrue(first.isPresent() && first.get().named() && first.get().first(), "the lit hearth names copper, first time");
        Optional<ElementChart.Flame> again = ChemistsChart.test(p, helper.getLevel(), at, copper);
        helper.assertTrue(again.isPresent() && !again.get().first(), "a second test is not a first");
        helper.assertTrue(ElementChartData.chart().square(ExileXp.of(p).progress(), "Cu") == ElementChart.Square.EMPTY,
                "naming by flame does not isolate");
        MockPlayers.leave(p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resoniumGlimpseShowsAQuestionMark(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "chart_glimpse");
        Progress progress = ExileXp.of(p).progress();
        Optional<ElementChart.Flame> f = ElementChartData.chart().flame(progress, "Rs");
        helper.assertTrue(f.isPresent() && !f.get().named(), "Resonium's flame is a colour no Chart element gives");
        helper.assertTrue(ChartPage.read(ChartPage.write(p)).square("Rs") == ElementChart.Square.GLIMPSED, "row 8's first square is a ?");
        helper.assertTrue(ChartPage.read(ChartPage.write(p)).fantasy().get(0).equals("Rs"), "Resonium leads the Starfall row");
        MockPlayers.leave(p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void isolatingPotassiumClearsFogAtPotash(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "chart_fog");
        helper.assertTrue(ChemistsChart.fogPatches(p).isEmpty(), "nothing isolated, no patch");
        ElementChartData.chart().isolate(ExileXp.of(p).progress(), "K");
        List<Vec2> patches = ChemistsChart.fogPatches(p);
        Vec2 potash = AlchemyTables.ingredient("potash").end().flat();
        helper.assertTrue(patches.equals(List.of(potash)), "potassium clears the patch where potash lands: " + patches);
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        helper.assertTrue(water != null, "the water base is loaded");
        Vec2 beside = potash.plus(new Vec2(0, 1));
        helper.assertFalse(AlchemyFog.visible(water.map(), beside, 1, Set.of()), "without the patch it is fogged at Alchemy 1");
        helper.assertTrue(AlchemyFog.visible(water.map(), beside, 1, Set.of(), patches, ElementChartData.patchRadius()),
                "beside potash's landing is clear on the water base at Alchemy 1");
        MockPlayers.leave(p);
        helper.succeed();
    }
}
