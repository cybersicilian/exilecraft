package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.HubStores;
import java.util.Map;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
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
    public static void aRepeatSpendsOneStockUnitOnlyOnce(GameTestHelper h) {
        var p = MockPlayers.join(h, "exile_brew_bill");
        try {
            p.getAbilities().instabuild = false;
            p.getInventory().clearContent();
            var narrow = List.of("minecraft:clay_ball");
            var broad = List.of("minecraft:clay_ball", "minecraft:flint");
            var needs = new AlchemyPlayers.Needs(List.of(Map.entry(broad, 1), Map.entry(narrow, 1)), null);
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.CLAY_BALL));
            var shortBill = new BrewStock(p, needs, List.of());
            h.assertTrue(!shortBill.ready() && shortBill.covered().cardinality() == 1 && shortBill.pay(p).isEmpty()
                    && p.getOffhandItem().getCount() == 1, "one clay ball cannot pay two lines");
            var shelf = new ItemStackHandler(1);
            shelf.setStackInSlot(0, new ItemStack(Items.FLINT));
            var paid = new BrewStock(p, needs, List.of(shelf)).pay(p).orElseThrow();
            h.assertTrue(paid.size() == 2 && paid.stream().anyMatch(s -> s.is(Items.CLAY_BALL))
                    && paid.stream().anyMatch(s -> s.is(Items.FLINT)) && shelf.getStackInSlot(0).isEmpty()
                    && p.getOffhandItem().isEmpty(), "reassign a flexible line so the narrow line is still paid");

            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CLAY_BALL));
            var shortShelf = new ItemStackHandler(1) {
                @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                    return super.extractItem(slot, simulate ? amount : Math.min(1, amount), simulate);
                }
            };
            shelf.setStackInSlot(0, new ItemStack(Items.FLINT));
            shortShelf.setStackInSlot(0, new ItemStack(Items.FLINT, 2));
            var large = new AlchemyPlayers.Needs(List.of(Map.entry(narrow, 1), Map.entry(List.of("minecraft:flint"), 3)), null);
            var changed = new BrewStock(p, large, List.of(shelf, shortShelf));
            h.assertTrue(changed.ready() && changed.pay(p).isEmpty() && shelf.getStackInSlot(0).getCount() == 1
                    && shortShelf.getStackInSlot(0).getCount() == 2 && p.getMainHandItem().getCount() == 1,
                    "a short execution must roll back both shelves before touching the pack");
            var stale = new BrewStock(p, large, List.of(shelf, shortShelf));
            shelf.setStackInSlot(0, new ItemStack(Items.DIRT));
            h.assertTrue(stale.pay(p).isEmpty() && shelf.getStackInSlot(0).is(Items.DIRT)
                    && shortShelf.getStackInSlot(0).getCount() == 2, "a stale shelf quote is never payment");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void refusedCourierWaterSurvivesAnInterruptedTrip(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var tank = new FluidTank(2000) {
            @Override public FluidStack drain(FluidStack request, FluidAction action) {
                return super.drain(action.execute() ? request.copyWithAmount(Math.min(375, request.getAmount()))
                        : request, action);
            }
            @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        };
        tank.setFluid(new FluidStack(Fluids.WATER, 1000));
        var hub = new CompoundTag();
        h.assertTrue(CourierWater.offers(hub, tank) && !CourierWater.reserve(hub, tank, access)
                && CourierWater.held(hub) == 375 && tank.getFluidAmount() == 625,
                "a positive short withdrawal has not filled a bucket");
        var saved = CourierWater.pack(hub, false);
        var data = new CompoundTag();
        CourierWater.restore(data, saved);
        var recovered = data.getCompound(ApothecaryHub.TAG);
        var fresh = new FluidTank(2000);
        fresh.setFluid(tank.getFluid().copy());
        h.assertTrue(CourierWater.reserve(recovered, fresh, access)
                && fresh.getFluidAmount() == 0 && CourierWater.held(recovered) == 0,
                "only the missing 625 mB is due after re-placement");
        Carry.start("tank", new ItemStack(Items.WATER_BUCKET), h.absolutePos(BENCH), h.absolutePos(HOT))
                .write(recovered, "carry", access);
        var travelling = ApothecaryHub.travelling(data, access);
        var second = new CompoundTag();
        CourierWater.restore(second, travelling);
        var held = second.getCompound(ApothecaryHub.TAG);
        h.assertTrue(!held.contains("carry") && CourierWater.reserve(held, null, access)
                && !CourierWater.reserve(held, null, access), "no item bucket or second pour after break in flight");
        var partial = new FluidTank(425);
        CourierWater.refused(held, partial);
        h.assertTrue(CourierWater.held(held) == 575 && partial.getFluidAmount() == 425
                && CourierWater.reserve(held, partial, access)
                && !CourierWater.ready(held) && partial.getFluidAmount() == 0, "return and redraw one occupied-pot bucket");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aDeliveredVialCanWaitWithoutPayingTwice(GameTestHelper h) {
        var level = h.getLevel();
        var hub = new CompoundTag();
        var access = level.registryAccess();
        var origin = h.absolutePos(HOT);
        var blocked = h.absolutePos(SHELF).offset(131072, 0, 0);
        h.assertTrue(!level.hasChunkAt(blocked), "the missing receiver must stay unloaded");
        var out = Carry.start("out", new ItemStack(Items.HONEY_BOTTLE), origin, blocked);
        VialDelivery.arrive(level, hub, List.of(), out);
        h.assertTrue(VialDelivery.waiting(hub) && !VialDelivery.retry(level, hub, List.of()),
                "the rejected vial stays with the courier");
        var data = new CompoundTag();
        data.put(ApothecaryHub.TAG, hub);
        var parcel = ApothecaryHub.travelling(data, access);
        var moved = new CompoundTag();
        VialDelivery.restore(moved, parcel, h.absolutePos(BENCH), access);
        var after = moved.getCompound(ApothecaryHub.TAG);
        var shelf = new ItemStackHandler(1);
        var bins = List.of(new HubStores.Bin(h.absolutePos(SHELF), shelf));
        h.assertTrue(!ApothecaryHub.isProduct(VialDelivery.pending(after, access).orElseThrow())
                && VialDelivery.retry(level, after, bins) && !VialDelivery.waiting(after)
                && !VialDelivery.retry(level, after, bins) && shelf.getStackInSlot(0).is(Items.HONEY_BOTTLE)
                && shelf.getStackInSlot(0).getCount() == 1, "only one delivery and no stale brew destination");
        h.succeed();
    }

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

    static MachinePanel.Job row(List<MachinePanel.Job> rows, BlockPos at) {
        return rows.stream().filter(j -> at.equals(j.at())).findFirst().orElseThrow(() -> new IllegalStateException("no row at " + at));
    }

    /** A chip's why, as its key's last part ({@code cold}); empty with none. */
    static String why(MachinePanel.Chip chip) {
        Component w = chip.why();
        return w.getContents() instanceof TranslatableContents t ? t.getKey().substring(t.getKey().lastIndexOf('.') + 1) : "";
    }

    private static int count(Container c, Predicate<ItemStack> which) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (which.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }
}
