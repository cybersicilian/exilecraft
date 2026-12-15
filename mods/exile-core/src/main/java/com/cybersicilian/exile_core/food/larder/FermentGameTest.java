package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Kegs and barrels on the cellar (#2731). A Vinery barrel with a finished wine in its output is a lit row on the
 * larder's board, and the courier carries the wine to the chest; an idle Brewin' and Chewin' keg is known to the
 * cellar, is no cupboard, makes no row, and, never started, is not filled from the chest (#2739). Each test passes (skips) without its mod ({@code -PwithLetsDo} puts Vinery
 * on the GameTest runtime).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FermentGameTest {
    private static final BlockPos LARDER = new BlockPos(1, 2, 1), VESSEL = new BlockPos(3, 2, 1), CHEST = new BlockPos(1, 2, 3);
    private static final int MAX_TICKS = 400;

    private FermentGameTest() {}

    /** Sets the larder, the vessel and a chest; null when the vessel's mod is not loaded. */
    private static LarderBlockEntity setUp(GameTestHelper helper, String vessel) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(vessel));
        if (block == Blocks.AIR) return null;
        for (BlockPos p : List.of(LARDER, VESSEL, CHEST)) helper.setBlock(p.below(), Blocks.STONE);
        helper.setBlock(LARDER, ExileFood.LARDER.get());
        helper.setBlock(VESSEL, block);
        helper.setBlock(CHEST, Blocks.CHEST);
        return (LarderBlockEntity) helper.getBlockEntity(LARDER);
    }

    @GameTest(template = "empty")
    public static void aFinishedWineIsCarriedToTheChest(GameTestHelper helper) {
        LarderBlockEntity larder = setUp(helper, "vinery:fermentation_barrel");
        if (larder == null) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockEntity barrel = helper.getBlockEntity(VESSEL);
        helper.assertTrue(barrel != null && Ferment.of(barrel).isPresent(), "the cellar doesn't know the barrel");
        helper.assertTrue(barrel instanceof Container, "the barrel has no container");
        ((Container) barrel).setItem(VineryBarrel.OUTPUT_SLOT, new ItemStack(Items.HONEY_BOTTLE));
        List<MachinePanel.Job> rows = new CellarPanel(larder).jobs();
        helper.assertTrue(rows.size() == 1 && !rows.get(0).stopped(), "the finished wine is one ready row, got " + rows.size());
        CompoundTag data = new CellarPanel(larder).data();
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CHEST), null);
        helper.assertTrue(chest != null, "the chest has no item handler");
        for (int i = 0; i < MAX_TICKS && count(chest) == 0; i++) Cellar.tick(level, larder, data, Cellar.Mode.BOTH);
        helper.assertTrue(count(chest) == 1, "the wine should be carried to the chest");
        helper.assertTrue(((Container) barrel).getItem(VineryBarrel.OUTPUT_SLOT).isEmpty(), "the wine left the barrel");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anIdleKegIsKnownButNoRow(GameTestHelper helper) {
        LarderBlockEntity larder = setUp(helper, "brewinandchewin:keg");
        if (larder == null) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockEntity keg = helper.getBlockEntity(VESSEL);
        helper.assertTrue(keg != null && Ferment.of(keg).isPresent(), "the cellar doesn't know the keg");
        helper.assertTrue(Cellar.vessels(level, larder.getBlockPos()).ferments().size() == 1, "the keg is not a vessel");
        helper.assertTrue(Cellar.cupboards(level, larder.getBlockPos()).stream().noneMatch(b -> b.at().equals(keg.getBlockPos())),
                "the keg was taken for a cupboard");
        helper.assertTrue(new CellarPanel(larder).jobs().isEmpty(), "an idle keg makes no row");
        helper.succeed();
    }

    /**
     * The courier keeps a started keg going (#2739) but never starts one: a keg with no last batch asks for nothing,
     * and a chest full of brewing goods beside it is left alone.
     */
    @GameTest(template = "empty")
    public static void aKegNeverStartedIsNotFilled(GameTestHelper helper) {
        LarderBlockEntity larder = setUp(helper, "brewinandchewin:keg");
        if (larder == null) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockEntity keg = helper.getBlockEntity(VESSEL);
        helper.assertTrue(keg != null && Ferment.of(keg).isPresent(), "the cellar doesn't know the keg");
        helper.assertTrue(Ferment.of(keg).get().refill(level, keg).isEmpty(), "a keg never started asks for a refill");
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CHEST), null);
        helper.assertTrue(chest != null, "the chest has no item handler");
        chest.insertItem(0, new ItemStack(Items.WATER_BUCKET), false);
        chest.insertItem(1, new ItemStack(Items.WHEAT, 16), false);
        chest.insertItem(2, new ItemStack(Items.SUGAR, 16), false);
        CompoundTag data = new CellarPanel(larder).data();
        for (int i = 0; i < MAX_TICKS; i++) Cellar.tick(level, larder, data, Cellar.Mode.BOTH);
        helper.assertTrue(chest.getStackInSlot(0).is(Items.WATER_BUCKET) && chest.getStackInSlot(1).getCount() == 16
                && chest.getStackInSlot(2).getCount() == 16, "the courier took brewing goods for a keg nobody started");
        helper.succeed();
    }

    private static int count(IItemHandler h) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(Items.HONEY_BOTTLE)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
