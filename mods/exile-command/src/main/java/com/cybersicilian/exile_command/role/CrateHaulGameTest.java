package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Haulers and Work Crates (docs/station-work.md, #691): a hauler carries what an out crate holds into the town's
 * stores, and tops up an in crate to a stack of its lid sample from them. The hauler is a farmer (farmers haul) with
 * no home, so the stores it uses are the ones round the town's centre. With a stockpile district painted (#2447) the
 * goods go to the yard first: into the containers at its middle, or a barrel the hauler takes from the stores and sets
 * down there. (Items only: a barrel refuses placeable blocks, so woodlot logs go on past the yard's barrels to a roped
 * stockpile; the tests carry charcoal.) An in crate against a
 * station is stocked with what the station's next step is short of, every input of a multi-input order and one
 * batch's worth only (#2809).
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CrateHaulGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), STORES = new BlockPos(6, 1, 4), CRATE = new BlockPos(9, 1, 9);

    private CrateHaulGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A stone field, a town round its centre, a barrel of stores and a farmer to haul. */
    private static BarrelBlockEntity town(GameTestHelper h, String name, ItemStack stock) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(CENTER), name);
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity barrel = (BarrelBlockEntity) h.getBlockEntity(STORES);
        if (!stock.isEmpty()) barrel.setItem(0, stock);
        h.spawn(townsperson(), new BlockPos(3, 1, 3)).setOutfit("farmer");
        return barrel;
    }

    private static WorkCrateBlockEntity crate(GameTestHelper h, WorkMark mark) {
        h.setBlock(CRATE, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        return (WorkCrateBlockEntity) h.getBlockEntity(CRATE);
    }

    private static int count(net.minecraft.world.Container c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field", timeoutTicks = 600)
    public static void aHaulerEmptiesAnOutCrateIntoTheStores(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Bowlby", ItemStack.EMPTY);
        WorkCrateBlockEntity out = crate(h, WorkMark.OUT);
        out.worker().setStackInSlot(0, new ItemStack(Items.BOWL, 4));
        h.succeedWhen(() -> {
            h.assertTrue(count(stores, Items.BOWL) == 4, "the fired bowls should be in the stores, has " + count(stores, Items.BOWL));
            h.assertTrue(out.isEmpty(), "the out crate should be empty");
        });
    }

    /** Paints a stockpile over the field's far corner, x 8-10, z 0-2 (odd sides, so its middle is exactly (9, 1)) in the test's frame. */
    private static void yard(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(8, 1, 0)), b = h.absolutePos(new BlockPos(10, 1, 2)), c = h.absolutePos(CENTER);
        SettlementData.get(h.getLevel().getServer()).townAt(h.getLevel(), c).orElseThrow().districts
                .paint(DistrictKind.STOCKPILE, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
    }

    @GameTest(template = "field", timeoutTicks = 600, skyAccess = true)
    public static void aHaulerFillsTheStockpilesBarrelBeforeTheStores(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Logpile", ItemStack.EMPTY);
        yard(h);
        h.setBlock(new BlockPos(9, 1, 1), Blocks.BARREL);
        BarrelBlockEntity pile = (BarrelBlockEntity) h.getBlockEntity(new BlockPos(9, 1, 1));
        WorkCrateBlockEntity out = crate(h, WorkMark.OUT);
        // Charcoal, not logs: a barrel is an item store and refuses placeable blocks (Exile Core's chest rule,
        // StorageRules), so logs carried to a yard never go into its barrels; they go on to a roped stockpile.
        out.worker().setStackInSlot(0, new ItemStack(Items.CHARCOAL, 8));
        h.succeedWhen(() -> {
            h.assertTrue(count(pile, Items.CHARCOAL) == 8, "the charcoal should be in the stockpile's barrel, has " + count(pile, Items.CHARCOAL)
                    + " (the stores have " + count(stores, Items.CHARCOAL) + ", the out crate " + count(out, Items.CHARCOAL) + ")");
            h.assertTrue(count(stores, Items.CHARCOAL) == 0, "the stores should not have the charcoal");
        });
    }

    @GameTest(template = "field", timeoutTicks = 600, skyAccess = true)
    public static void aHaulerSetsDownABarrelOnAnEmptyStockpile(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Barrelby", new ItemStack(Items.BARREL, 2));
        yard(h);
        WorkCrateBlockEntity out = crate(h, WorkMark.OUT);
        out.worker().setStackInSlot(0, new ItemStack(Items.CHARCOAL, 8));   // an item: a barrel refuses logs (the chest rule)
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.BARREL, new BlockPos(9, 1, 1));
            BarrelBlockEntity pile = (BarrelBlockEntity) h.getBlockEntity(new BlockPos(9, 1, 1));
            h.assertTrue(count(pile, Items.CHARCOAL) == 8, "the set-down barrel should hold the charcoal, has " + count(pile, Items.CHARCOAL)
                    + " (the stores have " + count(stores, Items.CHARCOAL) + ", the out crate " + count(out, Items.CHARCOAL) + ")");
            h.assertTrue(count(stores, Items.BARREL) == 1, "one barrel should have come out of the stores");
        });
    }

    /**
     * A prep table ordered mushroom stew (brown and red mushroom and a bowl, #2809), its in crate unchalked: the hauler
     * brings one of each from the stores, and no more while the batch waits to be laid in.
     */
    @GameTest(template = "field", timeoutTicks = 1200)
    public static void aHaulerStocksAStationsInCrateWithEveryInputOfOneBatch(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Stewpot", new ItemStack(Items.BROWN_MUSHROOM, 4));
        stores.setItem(1, new ItemStack(Items.RED_MUSHROOM, 4));
        stores.setItem(2, new ItemStack(Items.BOWL, 4));
        BlockPos station = CRATE.north(), out = station.east();
        h.setBlock(station, com.cybersicilian.exile_core.crafting.CraftingRegistry.PREP_TABLE.get());
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        h.setBlock(out, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
        WorkCrateBlock.setSample(h.getLevel(), h.absolutePos(out), stew);
        com.cybersicilian.exile_command.compat.CoreWork.readyFor(h.getLevel(), h.absolutePos(station), stew, ItemStack.EMPTY);
        long[] stocked = {-1};
        Item[] batch = {Items.BROWN_MUSHROOM, Items.RED_MUSHROOM, Items.BOWL};
        h.succeedWhen(() -> {
            for (Item item : batch) {
                h.assertTrue(count(in, item) == 1, "the in crate should hold one " + item + " (one batch), has " + count(in, item));
                h.assertTrue(count(stores, item) == 3, "the stores should have given up one " + item + ", has " + count(stores, item));
            }
            long now = h.getTick();
            if (stocked[0] < 0) stocked[0] = now;
            h.assertTrue(now - stocked[0] >= 200, "the batch should stay one batch a while");
        });
    }

    @GameTest(template = "field", timeoutTicks = 600)
    public static void aHaulerStocksAnInCrateWithItsSample(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Claypit", new ItemStack(Items.CLAY_BALL, 16));
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        WorkCrateBlock.setSample(h.getLevel(), h.absolutePos(CRATE), new ItemStack(Items.CLAY_BALL));
        h.succeedWhen(() -> {
            h.assertTrue(count(in, Items.CLAY_BALL) == 16, "the in crate should hold the stores' 16 clay, has " + count(in, Items.CLAY_BALL));
            h.assertTrue(count(stores, Items.CLAY_BALL) == 0, "the stores should be out of clay");
        });
    }

    /**
     * An empty crank sawmill names a carriage-load of logs (#2818): the hauler brings all 64 in one trip, gathered
     * from four stacks of 16 in the stores in one take, and the in crate never holds a part of it.
     */
    @GameTest(template = "field", timeoutTicks = 1200)
    public static void aHaulerBringsASawmillsWholeLoadInOneTrip(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Sawpit", ItemStack.EMPTY);
        for (int i = 0; i < 4; i++) stores.setItem(i, new ItemStack(Items.OAK_LOG, 16));
        h.setBlock(CRATE.north(), com.cybersicilian.exile_core.lumber.LumberRegistry.CRANK_SAWMILL.get());
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        int load = com.cybersicilian.exile.rules.work.Lumber.CRANK_SAWMILL.batch();
        boolean[] part = {false};
        h.onEachTick(() -> part[0] |= count(in, Items.OAK_LOG) > 0 && count(in, Items.OAK_LOG) < load);
        h.succeedWhen(() -> {
            h.assertFalse(part[0], "the in crate held part of the load: the logs came in more than one trip");
            h.assertTrue(count(in, Items.OAK_LOG) == load, "the in crate should hold the whole load, has " + count(in, Items.OAK_LOG));
            h.assertTrue(count(stores, Items.OAK_LOG) == 0, "every log should have left the stores");
        });
    }

    /**
     * A one-kind batch stays one kind (#2827): the sawmill's carriage takes a single wood, so with four oak and a
     * carriage-load of birch in the stores the hauler never brings both to its in crate, however many trips it makes.
     */
    @GameTest(template = "field", timeoutTicks = 1200)
    public static void aHaulerKeepsASawmillsLoadToOneWood(GameTestHelper h) {
        int load = com.cybersicilian.exile.rules.work.Lumber.CRANK_SAWMILL.batch();
        BarrelBlockEntity stores = town(h, "Sawpit", new ItemStack(Items.OAK_LOG, 4));
        stores.setItem(1, new ItemStack(Items.BIRCH_LOG, load));
        h.setBlock(CRATE.north(), com.cybersicilian.exile_core.lumber.LumberRegistry.CRANK_SAWMILL.get());
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        boolean[] mixed = {false};
        h.onEachTick(() -> mixed[0] |= count(in, Items.OAK_LOG) > 0 && count(in, Items.BIRCH_LOG) > 0);
        h.succeedWhen(() -> {
            h.assertFalse(mixed[0], "the in crate held oak and birch together: a sawmill's load is one wood");
            h.assertTrue(count(in, Items.OAK_LOG) + count(in, Items.BIRCH_LOG) > 0, "the hauler should bring logs");
            h.assertTrue(h.getTick() > 900, "waiting out further trips");
        });
    }

    /**
     * A pit kiln's want of mixed kinds (#2824): an empty pit wants four pieces, the stores hold two unfired bowls and two
     * unfired cooking pots, and the hauler brings all four in one trip, both kinds together.
     */
    @GameTest(template = "field", timeoutTicks = 1200)
    public static void aHaulerBringsAMixedKindWantInOneTrip(GameTestHelper h) {
        Item bowl = com.cybersicilian.exile_core.pottery.PotteryRegistry.UNFIRED_BOWL.get();
        Item pot = com.cybersicilian.exile_core.pottery.PotteryRegistry.UNFIRED_COOKING_POT.get();
        BarrelBlockEntity stores = town(h, "Kilnby", new ItemStack(bowl, 2));
        stores.setItem(1, new ItemStack(pot, 2));
        h.setBlock(CRATE.north(), com.cybersicilian.exile_core.pottery.PotteryRegistry.PIT_KILN.get());
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        int load = com.cybersicilian.exile_core.pottery.PitKilnBlockEntity.SLOTS;
        boolean[] part = {false};
        h.onEachTick(() -> {
            int n = count(in, bowl) + count(in, pot);
            part[0] |= n > 0 && n < load;
        });
        h.succeedWhen(() -> {
            h.assertFalse(part[0], "the in crate held part of the load: the kinds came in more than one trip");
            h.assertTrue(count(in, bowl) == 2 && count(in, pot) == 2,
                    "the in crate should hold both bowls and both pots, has " + count(in, bowl) + " and " + count(in, pot));
            h.assertTrue(count(stores, bowl) + count(stores, pot) == 0, "every piece should have left the stores");
        });
    }

    /**
     * A keg with finished beer in its tank names a tankard a serving (#2813, #2824): the hauler brings every tankard
     * of the pour in one trip, from two stacks in the stores, and the in crate never holds a part of it. Passes
     * (skips) without Brewin' and Chewin' ({@code -PwithBrewin} puts it on the GameTest runtime).
     */
    @GameTest(template = "field", timeoutTicks = 1200)
    public static void aHaulerBringsAKegsWholePourOfTankardsInOneTrip(GameTestHelper h) {
        net.minecraft.world.level.block.Block keg = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("brewinandchewin:keg"));
        java.util.Optional<com.cybersicilian.exile_core.food.Beverages.Resolved> beer = com.cybersicilian.exile_core.food.Beverages.INSTANCE
                .rows().stream().filter(r -> r.drink().equals(ResourceLocation.parse("brewinandchewin:beer")))
                .flatMap(r -> r.resolve().stream()).findFirst();
        if (keg == Blocks.AIR || beer.isEmpty()) {
            h.succeed();
            return;
        }
        Item tankard = beer.get().container();
        BarrelBlockEntity stores = town(h, "Alehollow", new ItemStack(tankard, 8));
        stores.setItem(1, new ItemStack(tankard, 8));
        BlockPos at = CRATE.north();
        h.setBlock(at, keg);
        net.neoforged.neoforge.fluids.capability.IFluidHandler tank = h.getLevel().getCapability(
                net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, h.absolutePos(at), net.minecraft.core.Direction.UP);
        h.assertTrue(tank != null, "the keg has no tank to fill");
        tank.fill(new net.neoforged.neoforge.fluids.FluidStack(beer.get().fluid(), beer.get().mb() * 4),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        int servings = tank.getFluidInTank(0).getAmount() / beer.get().mb();
        h.assertTrue(servings > 1, "the keg should hold more than one serving of beer, holds " + servings);
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        boolean[] part = {false};
        h.onEachTick(() -> part[0] |= count(in, tankard) > 0 && count(in, tankard) < servings);
        h.succeedWhen(() -> {
            h.assertFalse(part[0], "the in crate held part of the pour: the tankards came in more than one trip");
            h.assertTrue(count(in, tankard) == servings, "the in crate should hold " + servings + " tankards, has " + count(in, tankard));
            h.assertTrue(count(stores, tankard) == 16 - servings, "the stores should have given up " + servings + " tankards");
        });
    }
}
