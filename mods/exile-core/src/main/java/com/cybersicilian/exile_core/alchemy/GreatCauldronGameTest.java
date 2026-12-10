package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The great cauldron's done criteria (#2302): built from its own file and struck with a forming hammer, it forms; the
 * Alchemy bench set against it counts it as its tier 4 part ({@code formed:exile_core:great_cauldron}, apothecary.json);
 * a brew steered along the vat's map by hand (the herb, the paddle, the bellows) bottles three times the vials a plain
 * cauldron does; breaking the brick unforms it, and the vat is a plain iron Cauldron of one batch again. Without a
 * forming hammer it strikes past the tool test, as {@link FormGameTest} does.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GreatCauldronGameTest {
    private GreatCauldronGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "great_cauldron", timeoutTicks = 100)
    public static void aGreatCauldronFormsBrewsATripleBatchAndUnforms(GameTestHelper h) {
        if (!FormGameTest.placeable(GreatCauldron.ID)) {
            ExileCore.LOGGER.warn("Great cauldron GameTest skipped: {} not placeable here", GreatCauldron.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, GreatCauldron.ID, FormGameTest.hammer());
        BlockPos vatAt = f.controller().east(), bench = f.controller().west();   // the bench against the controller brick
        ServerPlayer p = MockPlayers.join(h, "exile_great_cauldron");
        try {
            h.setBlock(bench, AlchemyRegistry.BENCH.get());
            StationLadder apothecary = StationLadders.INSTANCE.family("apothecary").orElseThrow(() -> new AssertionError("no apothecary ladder"));
            String part = StationTiers.FORMED + GreatCauldron.ID;
            h.assertTrue(apothecary.tier(apothecary.top()).parts().contains(part), "the apothecary's top tier names the great cauldron");
            h.assertTrue(GreatCauldron.batch(level, h.absolutePos(vatAt)) == 1, "an unformed vat brews one batch");
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the great cauldron didn't form");
            h.assertTrue(StationTiers.kinds(level, h.absolutePos(bench), apothecary).contains(part), "the formed cauldron is the bench's part");
            h.assertTrue(GreatCauldron.batch(level, h.absolutePos(vatAt)) == 3, "the formed vat brews three batches");

            AlchemistCauldronBlockEntity vat = (AlchemistCauldronBlockEntity) h.getBlockEntity(vatAt);
            RememberedBrewsGameTest.Found found = RememberedBrewsGameTest.find();
            h.assertTrue(vat.fillWater(), "the vat takes a bucket of water");
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(new ItemStack(found.item()));
            for (int i = 0; i < found.n(); i++) h.assertTrue(vat.addIngredient(p, ing, 1f) == null, "the herb goes in");
            for (int i = 0; i < 200 && vat.stir(p) == null; i++) { /* stir to the path's end */ }
            for (int i = 0; i < AlchemyEffects.CFG.heatPumps(); i++) vat.heat(p);
            h.assertTrue(vat.brewKind() != null, "steered and pumped, the vat is brewed (the hearth under it is kept and lit)");
            int vials = 0;
            for (int i = 0; i < 100 && vat.hasLiquid(); i++) if (!vat.bottle(p).isEmpty()) vials++;
            int want = AlchemyPlayers.vialsPerBrew(p) * 3;
            h.assertTrue(vials == want, "the great cauldron bottles " + want + " vials, not " + vials);

            level.destroyBlock(h.absolutePos(f.struck()), true);
            h.assertFalse(level.getBlockState(h.absolutePos(f.controller())).is(FormRegistry.MASTER.get()), "breaking the brick unforms it");
            h.assertTrue(h.getBlockState(vatAt).is(AlchemyRegistry.CAULDRON.get()), "the vat stays an iron Cauldron");
            h.assertTrue(GreatCauldron.batch(level, h.absolutePos(vatAt)) == 1, "unformed, the vat brews one batch again");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
            h.setBlock(bench, Blocks.AIR);
            FormGameTest.clear(h, f);
        }
    }
}
