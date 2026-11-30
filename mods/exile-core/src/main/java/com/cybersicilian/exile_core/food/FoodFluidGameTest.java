package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Food fluids keep their age (#1051): a stale bottle of herb tea and a fresh one, each emptied by an item drain, are
 * poured into one Create tank, whose tea takes the average day, grade and cook level; a spout then fills a glass bottle
 * from it, and the bottle carries them. A tank of food fluid in a cold room settles its batch later for the cold. Names Create's blocks by id only, so it passes (skips) without Create (run with
 * {@code -PwithMagic}, which loads Create).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FoodFluidGameTest {
    private static final BlockPos STALE_DRAIN = new BlockPos(0, 1, 0);
    private static final BlockPos FRESH_DRAIN = new BlockPos(2, 1, 0);
    private static final BlockPos TANK = new BlockPos(4, 1, 0);
    private static final BlockPos DEPOT = new BlockPos(2, 1, 2);
    private static final BlockPos SPOUT = DEPOT.above(2); // a spout works two blocks above its depot
    private static final int SIP = 250;
    private static final int STALE_DAYS = 20;
    private static final int STALE_GRADE = 2, STALE_COOK = 4; // the fresh tea is grade 0 by cook 0: they average to 1 and 2
    private static final BlockPos COLD_TANK = new BlockPos(0, 2, 0); // inside Arena.icedGlassRoom
    private static final int KEPT_DAYS = 4;

    private FoodFluidGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void drainedTeaAveragesAndSpoutsItsDay(GameTestHelper helper) {
        Block drain = create("item_drain");
        if (drain == Blocks.AIR) {
            helper.succeed();
            return;
        }
        if (FoodFluids.batchOf(helper.getLevel(), new ItemStack(Items.HONEY_BOTTLE)) != null) {
            helper.fail("Honey never spoils, but it would pour a fluid with a batch day");
            return;
        }
        helper.setBlock(STALE_DRAIN, drain);
        helper.setBlock(FRESH_DRAIN, drain);
        helper.setBlock(TANK, create("fluid_tank"));
        helper.setBlock(DEPOT, create("depot"));
        helper.setBlock(SPOUT, create("spout"));
        long today = FoodStacks.today(helper.getLevel());
        long expected = today - STALE_DAYS / 2;
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    insert(helper, STALE_DRAIN, tea(helper, today - STALE_DAYS, STALE_GRADE, STALE_COOK));
                    insert(helper, FRESH_DRAIN, tea(helper, today, 0, 0));
                })
                .thenWaitUntil(() -> {
                    held(helper, STALE_DRAIN, SIP);
                    held(helper, FRESH_DRAIN, SIP);
                })
                .thenExecute(() -> {
                    pour(helper, STALE_DRAIN, TANK);
                    pour(helper, FRESH_DRAIN, TANK);
                    FluidStack mixed = fluids(helper, TANK).getFluidInTank(0);
                    FluidBatch batch = FoodFluids.batch(mixed);
                    helper.assertTrue(mixed.getAmount() == 2 * SIP, "The tank took " + mixed.getAmount() + " mB, not both drains");
                    helper.assertTrue(batch != null && Math.abs(batch.day() - expected) < 1e-6
                                    && Math.abs(batch.grade() - STALE_GRADE / 2.0) < 1e-6 && Math.abs(batch.cookLevel() - STALE_COOK / 2.0) < 1e-6,
                            "The mixed tea's batch is " + batch + ", not the average day " + expected + ", grade and cook level");
                    pour(helper, TANK, SPOUT);
                    ItemStack left = items(helper, DEPOT).insertItem(0, new ItemStack(Items.GLASS_BOTTLE), false);
                    helper.assertTrue(left.isEmpty(), "The depot refused a glass bottle");
                })
                .thenWaitUntil(() -> helper.assertTrue(items(helper, DEPOT).getStackInSlot(0).is(CampfireRegistry.HERB_TEA.get()),
                        "The spout has not filled the bottle"))
                .thenExecute(() -> {
                    FoodStamp stamp = items(helper, DEPOT).getStackInSlot(0).get(ExileFood.STAMP.get());
                    helper.assertTrue(stamp != null && stamp.batchDay() == expected && stamp.grade() == STALE_GRADE / 2
                                    && stamp.cookLevel() == STALE_COOK / 2,
                            "The spouted tea's stamp is " + stamp + ", not batch day " + expected + " at the average grade");
                })
                .thenSucceed();
    }

    /**
     * A Create tank of food fluid in an iced room, last kept {@link #KEPT_DAYS} days ago, settles on its own tick: its
     * batch day moves later by the room's rate for those days ({@code CreateTankKeepMixin}, {@link FoodFluids#keep}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aColdTankAgesItsBatchSlower(GameTestHelper helper) {
        Block tank = create("fluid_tank");
        if (tank == Blocks.AIR) {
            helper.succeed();
            return;
        }
        Arena.icedGlassRoom(helper);
        helper.setBlock(COLD_TANK, tank);
        long today = FoodStacks.today(helper.getLevel());
        FluidBatch old = new FluidBatch(today - STALE_DAYS, 0, 0, today - KEPT_DAYS);
        double rate = RoomClimates.at(helper.getLevel(), helper.absolutePos(COLD_TANK), RoomClimate.AVERAGE_SUN).storage().rate();
        double expected = Spoilage.kept(old.day(), KEPT_DAYS, rate);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(rate < Spoilage.Storage.WARM.rate(), "The iced room ages food at " + rate + ", not slower than warm");
                    int took = fluids(helper, COLD_TANK).fill(FoodFluids.withBatch(new FluidStack(Fluids.WATER, 1000), old), FluidAction.EXECUTE);
                    helper.assertTrue(took == 1000, "The tank took " + took + " mB");
                })
                .thenWaitUntil(() -> {
                    FluidBatch now = FoodFluids.batch(fluids(helper, COLD_TANK).getFluidInTank(0));
                    helper.assertTrue(now != null && now.kept() == today, "The tank has not settled its batch: " + now);
                })
                .thenExecute(() -> {
                    FluidBatch now = FoodFluids.batch(fluids(helper, COLD_TANK).getFluidInTank(0));
                    helper.assertTrue(now != null && Math.abs(now.day() - expected) < 1e-6,
                            "The cold tank's batch is " + now + ", not day " + expected + " at rate " + rate);
                })
                .thenSucceed();
    }

    private static ItemStack tea(GameTestHelper helper, long day, int grade, int cook) {
        ItemStack tea = new ItemStack(CampfireRegistry.HERB_TEA.get());
        tea.set(ExileFood.STAMP.get(), FoodStamp.of(day, grade, cook, FoodStacks.shelf(FoodStacks.food(tea))));
        return tea;
    }

    private static void insert(GameTestHelper helper, BlockPos drain, ItemStack stack) {
        IItemHandler side = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(drain), Direction.NORTH);
        if (side == null || !side.insertItem(0, stack, false).isEmpty()) throw new GameTestAssertException("The drain at " + drain + " refused the tea");
    }

    private static void held(GameTestHelper helper, BlockPos pos, int mb) {
        int has = fluids(helper, pos).getFluidInTank(0).getAmount();
        helper.assertTrue(has == mb, "The drain at " + pos + " holds " + has + " mB, not " + mb);
    }

    /** Moves everything from one block's fluid face to another's, as a pipe would. */
    private static void pour(GameTestHelper helper, BlockPos from, BlockPos to) {
        IFluidHandler source = fluids(helper, from);
        FluidStack out = source.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
        int took = fluids(helper, to).fill(out, FluidAction.EXECUTE);
        helper.assertTrue(took == out.getAmount(), "Only " + took + " of " + out.getAmount() + " mB went from " + from + " to " + to);
    }

    private static IFluidHandler fluids(GameTestHelper helper, BlockPos pos) {
        IFluidHandler h = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null);
        if (h == null) throw new GameTestAssertException("No fluid handler at " + pos);
        return h;
    }

    private static IItemHandler items(GameTestHelper helper, BlockPos pos) {
        IItemHandler h = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        if (h == null) throw new GameTestAssertException("No item handler at " + pos);
        return h;
    }

    private static Block create(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path));
    }
}
