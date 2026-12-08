package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The apothecary as a hub (#2675): an Alchemy bench between two empty cauldrons, one over a lit campfire and one cold,
 * and a barrel touching the bench with two water buckets, the makings of a known brew and glass bottles. The courier
 * fills both pots from the buckets; the board shows two rows, the cold one stopped with its why-mark at the heat step,
 * before the bellows. The brew repeated in the hot pot is bottled by the courier, every vial carried to the barrel.
 * Then the second pot is lit and steered by hand to an effect: its bellows chip holds the hand's whole pumping time,
 * and only a pump takes time off it. The hub is ticked directly (set to Hold, so the world's own tick stays out).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ApothecaryHubGameTest {
    private static final BlockPos HOT = new BlockPos(2, 2, 2), BENCH = new BlockPos(3, 2, 2), COLD = new BlockPos(4, 2, 2),
            SHELF = new BlockPos(3, 2, 3);
    private static final int MAX_TICKS = 2000;

    private ApothecaryHubGameTest() {}

    @GameTest(template = "empty")
    public static void twoCauldronsShowTheirStepsAndAColdOneStopsBeforeTheBellows(GameTestHelper h) {
        RememberedBrewsGameTest.Found f = RememberedBrewsGameTest.find();
        h.setBlock(HOT.below(), Blocks.CAMPFIRE);
        h.setBlock(COLD.below(), Blocks.STONE);
        h.setBlock(HOT, AlchemyRegistry.CAULDRON.get());
        h.setBlock(COLD, AlchemyRegistry.CAULDRON.get());
        h.setBlock(BENCH, AlchemyRegistry.BENCH.get());
        h.setBlock(SHELF, Blocks.BARREL);
        int vials = AlchemyEffects.CFG.vialsPerBrew();
        Container shelf = (Container) h.getBlockEntity(SHELF);
        shelf.setItem(0, new ItemStack(Items.WATER_BUCKET));
        shelf.setItem(1, new ItemStack(Items.WATER_BUCKET));
        shelf.setItem(2, new ItemStack(f.item(), f.n()));
        shelf.setItem(3, new ItemStack(Items.GLASS_BOTTLE, vials * 2));
        ServerPlayer p = MockPlayers.join(h, "exile_apothecary_hub");
        p.getInventory().clearContent();
        ServerLevel level = h.getLevel();
        AlchemistCauldronBlockEntity hot = (AlchemistCauldronBlockEntity) h.getBlockEntity(HOT);
        AlchemistCauldronBlockEntity cold = (AlchemistCauldronBlockEntity) h.getBlockEntity(COLD);
        ApothecaryPanel panel = new ApothecaryPanel((AlchemyBenchBlockEntity) h.getBlockEntity(BENCH));
        MachineSettings.set(panel, MachineSettings.RUN, 1);   // held: only this test ticks the courier
        BlockPos bench = h.absolutePos(BENCH);
        CompoundTag data = panel.data();

        run(level, bench, data, () -> hot.hasLiquid() && cold.hasLiquid());
        h.assertTrue(hot.plainWater() && cold.plainWater(), "the courier fills both pots with water");
        h.assertTrue(count(shelf, s -> s.is(Items.BUCKET)) == 2, "both buckets come back empty");

        List<MachinePanel.Job> rows = panel.jobs();
        h.assertTrue(rows.size() == 2, "two cauldrons, two rows, got " + rows.size());
        MachinePanel.Job coldRow = row(rows, h.absolutePos(COLD)), hotRow = row(rows, h.absolutePos(HOT));
        h.assertTrue(coldRow.chips().get(1).status() == ProcessJob.Status.STOPPED && why(coldRow.chips().get(1)).equals(ApothecaryHub.COLD),
                "the cold pot stops at heat with its why-mark: " + coldRow.chips());
        h.assertTrue(coldRow.chips().get(3).status() == ProcessJob.Status.WAITING, "before its bellows");
        h.assertTrue(why(hotRow.chips().get(2)).equals(ApothecaryHub.PICK), "the hot pot waits for a brew: " + hotRow.chips());

        h.assertTrue(hot.repeat(p, f.card()) == null, "the remembered brew repeats in the hot pot off the shelf");
        int took = run(level, bench, data, () -> !hot.hasLiquid() && !data.getCompound(ApothecaryHub.TAG).contains("carry"));
        int brews = count(shelf, s -> s.getItem() instanceof BrewItem);
        h.assertTrue(brews == vials, "the courier bottles every vial into the barrel, found " + brews);
        h.assertTrue(took >= vials * 2 * ProcessJob.MIN_CARRY_TICKS, "each vial is carried in and out: " + took + " ticks");

        h.setBlock(COLD.below(), Blocks.CAMPFIRE);   // lit: steered by hand to its effect, the bellows left
        AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(new ItemStack(f.item()));
        for (int i = 0; i < f.n(); i++) h.assertTrue(cold.addIngredient(p, ing, 1f) == null, "the herb goes in");
        for (int i = 0; i < 200 && cold.stir(p) == null; i++) { /* stir to the path's end */ }
        h.assertTrue(ApothecaryHub.wantsBellows(cold), "the steered pot sits on an effect");
        int whole = AlchemyEffects.CFG.heatPumps() * ApothecaryHub.PUMP_TICKS;
        MachinePanel.Chip bellows = row(panel.jobs(), h.absolutePos(COLD)).chips().get(3);
        h.assertTrue(bellows.figure().equals(HubBoard.figure(whole)) && why(bellows).equals(ApothecaryHub.BELLOWS),
                "the bellows chip holds the hand's whole pumping and waits for it: " + bellows);
        cold.heat(p);
        bellows = row(panel.jobs(), h.absolutePos(COLD)).chips().get(3);
        h.assertTrue(bellows.figure().equals(HubBoard.figure(whole - ApothecaryHub.PUMP_TICKS)), "one pump takes one stroke off: " + bellows);
        for (int i = 1; i < AlchemyEffects.CFG.heatPumps(); i++) cold.heat(p);
        h.assertTrue(cold.brewKind() != null, "pumped in full, it is brewed");
        if (!ApothecaryHub.courierBottles(cold)) {
            h.assertTrue(why(row(panel.jobs(), h.absolutePos(COLD)).chips().get(4)).equals(ApothecaryHub.FIRST_VIAL),
                    "a hand-steered brew with room for more waits for its first vial by hand");
            h.assertFalse(cold.bottle(p).isEmpty(), "the first vial by hand");
        }
        run(level, bench, data, () -> !cold.hasLiquid() && !data.getCompound(ApothecaryHub.TAG).contains("carry"));
        h.assertFalse(cold.hasLiquid(), "the courier bottles the rest");
        MockPlayers.leave(p);
        h.succeed();
    }

    /** Ticks the hub until {@code until} holds, at most {@link #MAX_TICKS} times; the ticks it took. */
    private static int run(ServerLevel level, BlockPos bench, CompoundTag data, BooleanSupplier until) {
        int i = 0;
        for (; i < MAX_TICKS && !until.getAsBoolean(); i++) ApothecaryHub.tick(level, bench, data);
        return i;
    }

    private static MachinePanel.Job row(List<MachinePanel.Job> rows, BlockPos at) {
        return rows.stream().filter(j -> at.equals(j.at())).findFirst().orElseThrow(() -> new IllegalStateException("no row at " + at));
    }

    /** A chip's why, as its key's last part ({@code cold}); empty with none. */
    private static String why(MachinePanel.Chip chip) {
        Component w = chip.why();
        return w.getContents() instanceof TranslatableContents t ? t.getKey().substring(t.getKey().lastIndexOf('.') + 1) : "";
    }

    private static int count(Container c, Predicate<ItemStack> which) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (which.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }
}
