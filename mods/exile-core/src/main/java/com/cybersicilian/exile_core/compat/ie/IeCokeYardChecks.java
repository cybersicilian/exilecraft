package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.crafting.CokeOvenRecipe;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** {@link IeCokeYardGameTest}'s body: loaded only with IE. */
final class IeCokeYardChecks {
    /** The yard's chest, a block clear of the oven's east wall. */
    private static final BlockPos CHEST = new BlockPos(5, 1, 2);
    private static final int COAL = 4, COKE = 3;

    private IeCokeYardChecks() {}

    static void aYardCarriesCoalInAndCokeAndCreosoteOut(GameTestHelper helper) {
        Block brick = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cokebrick"));
        BlockPos min = IeUpgradeChecks.MIN;
        for (BlockPos p : BlockPos.betweenClosed(min, min.offset(2, 2, 2))) helper.setBlock(p, brick);
        ServerPlayer p = MockPlayers.join(helper, "coker");
        try {
            if (!IeUpgradeChecks.form(helper, p)) {
                helper.fail("the coke brick didn't form a coke oven");
                return;
            }
        } finally {
            MockPlayers.leave(p);
        }
        helper.setBlock(CHEST, Blocks.CHEST);
        IItemHandler chest = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CHEST), null);
        helper.assertTrue(chest != null, "the chest is a container");
        chest.insertItem(0, new ItemStack(Items.COAL, COAL), false);
        chest.insertItem(1, new ItemStack(Items.BUCKET), false);
        CokeOvenLogic.State oven = IeUpgradeChecks.state(helper);
        // a batch's coke and a bucket's worth of creosote, waiting in the oven for the courier
        ItemStack coke = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "coal_coke")), COKE);
        oven.getInventory().setStackInSlot(CokeOvenLogic.OUTPUT_SLOT, coke.copy());
        Fluid creosote = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "creosote"));
        oven.getTank().fill(new FluidStack(creosote, FluidType.BUCKET_VOLUME), IFluidHandler.FluidAction.EXECUTE);
        BlockEntity master = IeFurnacePanel.master(helper.getLevel(), helper.absolutePos(min)).orElseThrow();
        CokeOvenRecipe recipe = CokeOvenRecipe.findRecipe(helper.getLevel(), new ItemStack(Items.COAL));
        helper.assertTrue(recipe != null, "IE cokes coal");
        helper.succeedWhen(() -> {
            CokeOvenLogic.State now = IeUpgradeChecks.state(helper);
            int cokeBack = 0;
            boolean bucket = false;
            for (int i = 0; i < chest.getSlots(); i++) {
                ItemStack s = chest.getStackInSlot(i);
                if (s.is(coke.getItem())) cokeBack += s.getCount();
                bucket |= FluidUtil.getFluidContained(s).filter(f -> f.is(creosote)).isPresent();
            }
            helper.assertTrue(cokeBack >= COKE, "the coke came out to the chest, got " + cokeBack);
            helper.assertTrue(bucket, "a bucket of creosote came out to the chest");
            helper.assertTrue(now.getInventory().getStackInSlot(CokeOvenLogic.INPUT_SLOT).is(Items.COAL), "the coal was carried into the oven");
            int max = now.get(CokeOvenLogic.State.MAX_BURN_TIME);
            helper.assertTrue(max == recipe.time, "the batch takes the oven's own time " + recipe.time + ", got " + max);
            List<MachinePanel.Job> jobs = IeFurnacePanel.of(master).map(IeFurnacePanel::jobs).orElse(List.of());
            helper.assertTrue(jobs.stream().anyMatch(j -> j.chips().stream().anyMatch(c -> c.kind() == ProcessJob.Kind.WORK
                    && c.status() == ProcessJob.Status.RUNNING)), "the load in the oven is a row, coking, on the Jobs band");
        });
    }
}
