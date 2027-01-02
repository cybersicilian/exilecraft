package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Outlet diagnosis uses the selected medium, and observes capacity without changing custody. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BoreOutletStateGameTest {
    private BoreOutletStateGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "bore_outlet_state", timeoutTicks = 100)
    public static void fluidAndSolidOutletsReportTheirOwnCapacity(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing bore construction stock");
        var b = pattern.bounds(0);
        BlockPos port = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        TestMultiblocks.build(level, pattern, port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "bore_outlet"));
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED, "formation");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)) throw new AssertionError("missing bore");
        var spoil = DeepBore.items(bore, level);
        var well = DeepBore.well(bore, level);
        if (spoil == null || well == null) throw new AssertionError("missing kept outlets");
        for (int i = 0; i < spoil.getSlots(); i++)
            h.assertTrue(spoil.insertItem(i, new ItemStack(Items.DIRT, Math.min(64, spoil.getSlotLimit(i))), false).isEmpty(), "fill spoil");
        h.assertTrue(BeamCharge.fill(bore, DeepBore.CHARGE_FE, DeepBore.CHARGE_FE) == DeepBore.CHARGE_FE, "fixture charge");
        var waterLens = GemStacks.stack("apotheosis:core/splendor");
        h.assertTrue(BoreSpec.of(DeepBore.ID).lens(waterLens).filter(BoreSpec.Lens::fluidLens).isPresent(), "water lens");
        DeepBore.setLens(bore, waterLens);
        h.assertTrue(BorePanel.state(bore).kind() == MachinePanel.Kind.WORKING, "full spoil must not block an empty well");
        int filled = well.fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(filled > 0, "fill well");
        h.assertTrue(BorePanel.state(bore).kind() == MachinePanel.Kind.BLOCKED, "full well must block fluid");
        h.assertTrue(well.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE).getAmount() == filled, "diagnosis changed well");
        DeepBore.setLens(bore, ItemStack.EMPTY);
        h.assertTrue(BorePanel.state(bore).kind() == MachinePanel.Kind.BLOCKED, "full spoil must block solid");
        spoil.extractItem(0, spoil.getStackInSlot(0).getCount(), false);
        h.assertTrue(BorePanel.state(bore).kind() == MachinePanel.Kind.WORKING, "freed spoil must restore solid readiness");
        h.succeed();
    }
}
