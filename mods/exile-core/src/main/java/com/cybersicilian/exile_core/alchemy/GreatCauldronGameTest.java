package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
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
            var master = GreatCauldron.machineOf(level, h.absolutePos(vatAt)).orElseThrow();
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, master.controllerPos(), null);
            var half = new FluidStack(Fluids.WATER, 500);
            h.assertTrue(pipe != null && pipe.fill(new FluidStack(Fluids.LAVA, 500), FluidAction.EXECUTE) == 0
                    && pipe.fill(half, FluidAction.SIMULATE) == 500 && pipe.getFluidInTank(0).isEmpty(),
                    "simulated or wrong-fluid delivery");
            pipe.fill(half, FluidAction.EXECUTE);
            WaterSupply.refill(master, h.absolutePos(vatAt));
            h.assertTrue(!vat.hasLiquid() && pipe.getFluidInTank(0).getAmount() == 500, "partial bucket paid");
            CauldronWork.refresh(master, vat);
            var empty = MachineActivity.state(master.data());
            h.assertTrue("empty".equals(empty.getString("status")) && empty.getInt("thirds") == 0
                    && empty.getInt("supply") == 500 && empty.getInt("batch") == GreatCauldron.batch(level, h.absolutePos(vatAt)),
                    "half a bucket is only in the pipe");
            pipe.fill(half, FluidAction.EXECUTE);
            MachineSettings.set(master, MachineSettings.REDSTONE, MachineSettings.powered(master) ? 2 : 1);
            WaterSupply.refill(master, h.absolutePos(vatAt));
            h.assertTrue(!vat.hasLiquid(), "refill ignored transfer setting");
            CauldronWork.refresh(master, vat);
            h.assertTrue(!MachineActivity.state(master.data()).getBoolean("running")
                    && MachineActivity.events(master.data(), level.getGameTime()).stream()
                    .noneMatch(e -> "vat_fill".equals(e.getString("type"))), "no flow from a held cistern");
            MachineSettings.set(master, MachineSettings.REDSTONE, 0);
            WaterSupply.refill(master, h.absolutePos(vatAt));
            h.assertTrue(vat.plainWater() && pipe.getFluidInTank(0).isEmpty(), "a full bucket fills the empty vat");
            CauldronWork.refresh(master, vat);
            var filled = MachineActivity.state(master.data());
            h.assertTrue(filled.getInt("water") == 3 && filled.getInt("supply") == 0
                    && filled.getFloat("surface") == AlchemistCauldronBlock.vessel(vat.getBlockState()).level(3)
                    && MachineActivity.events(master.data(), level.getGameTime()).stream().filter(e ->
                         "vat_fill".equals(e.getString("type")) && e.getInt("slot") == 0 && e.getLong("value") == 3).count() == 1,
                    "one real level rise above the iron bed");
            pipe.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(new ItemStack(found.item()));
            for (int i = 0; i < found.n(); i++) h.assertTrue(vat.addIngredient(p, ing, 1f) == null, "the herb goes in");
            for (int i = 0; i < 200 && vat.stir(p) == null; i++) { /* stir to the path's end */ }
            for (int i = 0; i < AlchemyEffects.CFG.heatPumps(); i++) vat.heat(p);
            WaterSupply.refill(master, h.absolutePos(vatAt));
            h.assertTrue(pipe.getFluidInTank(0).getAmount() == 1000, "refill overwrote a brew");
            h.assertTrue(vat.brewKind() != null, "steered and pumped, the vat is brewed (the hearth under it is kept and lit)");
            var ready = MachineActivity.state(master.data());
            h.assertTrue(ready.getBoolean("heated") && ready.getInt("vials") == -1 && "ready".equals(ready.getString("status"))
                    && MachineActivity.events(master.data(), level.getGameTime()).stream().anyMatch(e ->
                    "vat_heat".equals(e.getString("type")) && e.getLong("value") == 1), "the final paid pump precedes bottling");
            var bottle = new ItemStack(vat.brewKind() == com.cybersicilian.exile.rules.alchemy.BrewKind.FLASK
                    ? AlchemyRegistry.FLASK_BODY.get() : net.minecraft.world.item.Items.GLASS_BOTTLE);
            var vessel = bottle.copy();
            var pos = h.absolutePos(vatAt);
            p.getAbilities().instabuild = false;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bottle);
            level.getBlockState(pos).useItemOn(bottle, level, p, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
            int vials = bottle.isEmpty() ? 1 : 0;
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(vials == 1 && scene.inputs().size() == 1 && scene.inputs().getFirst().matches(vessel)
                    && scene.outputs().size() == 1 && scene.outputs().getFirst().units() == 1
                    && p.getInventory().items.stream().anyMatch(scene.outputs().getFirst()::matches),
                    "the paid bottle leaves the formed cauldron with the actual brew");
            var first = MachineActivity.state(master.data());
            h.assertTrue(first.getInt("vials") == vat.vialsLeft() && first.getInt("vials") > 0
                    && MachineActivity.events(master.data(), level.getGameTime()).stream().filter(e ->
                    "vat_vial".equals(e.getString("type")) && e.getInt("count") == 1
                    && e.getLong("value") == vat.vialsLeft()).count() == 1, "one manual issue with the actual remaining load");
            for (int i = 0; i < 100 && vat.hasLiquid(); i++) if (!vat.bottle(p).isEmpty()) vials++;
            int want = AlchemyPlayers.vialsPerBrew(p) * GreatCauldron.batch(level, pos);
            CauldronWork.refresh(master, vat);
            h.assertTrue(MachineActivity.state(master.data()).getInt("thirds") == 0
                    && MachineActivity.state(master.data()).getInt("supply") == 1000,
                    "the finished pot does not consume the next refill");
            h.assertTrue(vials == want, "the great cauldron bottles " + want + " vials, not " + vials);

            level.destroyBlock(h.absolutePos(f.struck()), true);
            h.assertFalse(level.getBlockState(h.absolutePos(f.controller())).is(FormRegistry.MASTER.get()), "breaking the brick unforms it");
            h.assertTrue(pipe.drain(1000, FluidAction.EXECUTE).isEmpty(), "pipe drained an unformed cauldron");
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
