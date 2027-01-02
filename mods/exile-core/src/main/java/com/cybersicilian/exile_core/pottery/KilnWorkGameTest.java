package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Worker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Station work (docs/station-work.md, #687): a worker that isn't a player fires a built kiln and a pit kiln from a
 * supply into an output, one {@link StationWork#step} at a time, through the same calls the player's clicks make.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KilnWorkGameTest {
    private static final BlockPos HATCH = new BlockPos(2, 3, 0);
    private static final int MAX_STEPS = 40;

    private KilnWorkGameTest() {}

    private static Worker worker(GameTestHelper helper) {
        LivingEntity body = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 6));
        return Worker.mob(body, skill -> 1, stack -> stack);
    }

    private static ItemStackHandler supply(ItemStack... stacks) {
        ItemStackHandler h = new ItemStackHandler(9);
        for (int i = 0; i < stacks.length; i++) h.setStackInSlot(i, stacks[i]);
        return h;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    /** Steps until the station is working on its own; fails on anything but loading and striking on the way. */
    private static boolean workUntilLit(GameTestHelper helper, BlockPos at, Worker who, IItemHandler in, IItemHandler out) {
        for (int i = 0; i < MAX_STEPS; i++) {
            StationWork.Result r = StationWork.step(helper.getLevel(), at, who, in, out);
            switch (r.outcome()) {
                case WAITING -> { return true; }
                case LOADED, STRUCK -> {}
                default -> {
                    helper.fail("Step " + i + " came out " + r.outcome() + " on " + r.step().orElse(null));
                    return false;
                }
            }
        }
        helper.fail("The worker never got the kiln lit in " + MAX_STEPS + " steps");
        return false;
    }

    @GameTest(template = "room7")
    public static void aWorkerFiresABuiltKilnFromItsSupply(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 0; z <= 4; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 2 && y <= 4 && z >= 1 && z <= 3;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : PotteryRegistry.KILN_BRICKS.get());
                }
        helper.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
        BlockPos at = helper.absolutePos(HATCH);
        Worker who = worker(helper);
        ItemStackHandler out = new ItemStackHandler(9);

        StationWork.Result idle = StationWork.step(helper.getLevel(), at, who, supply(), out);
        if (idle.outcome() != StationWork.Outcome.SHORT || !(idle.step().orElse(null) instanceof Step.Load l) || !l.what().equals("piece")) {
            helper.fail("An empty kiln with nothing to hand should want pieces, got " + idle);
            return;
        }
        ItemStackHandler in = supply(new ItemStack(Items.SAND, 32), new ItemStack(Items.CHARCOAL, 64),
                new ItemStack(Items.WHEAT, 8), new ItemStack(Items.FLINT_AND_STEEL));
        if (!workUntilLit(helper, at, who, in, out)) return;
        if (count(in, Items.SAND) != 0 || count(in, Items.FLINT_AND_STEEL) != 1) {
            helper.fail("Every piece should be in and the flint and steel back in the supply; sand left " + count(in, Items.SAND));
            return;
        }
        if (in.getStackInSlot(3).getDamageValue() != 1) {
            helper.fail("Lighting should wear the flint and steel by one");
            return;
        }
        if (!(helper.getBlockEntity(HATCH) instanceof KilnHatchBlockEntity kiln)) {
            helper.fail("No kiln hatch");
            return;
        }
        kiln.fire();
        for (int i = 0; i < 4 && count(out, Items.GLASS) < 32; i++) StationWork.step(helper.getLevel(), at, who, in, out);
        if (count(out, Items.GLASS) != 32 || !kiln.pieces().isEmpty()) {
            helper.fail("Expected all 32 glass in the output, found " + count(out, Items.GLASS));
            return;
        }
        helper.succeed();
    }

    /**
     * An empty pit kiln with nothing in its supply is short of every free place at once (#2813, #2818): one want of
     * four pieces, so a hauler brings the kiln-load in one trip rather than a piece a trip.
     */
    @GameTest(template = "room7")
    public static void anEmptyPitKilnWantsEveryFreePlaceAtOnce(GameTestHelper helper) {
        BlockPos pit = new BlockPos(2, 2, 2);
        for (Direction d : Direction.values()) if (d != Direction.UP) helper.setBlock(pit.relative(d), Blocks.STONE);
        helper.setBlock(pit, PotteryRegistry.PIT_KILN.get());
        java.util.List<Step.Need> wants = StationWork.shortOf(helper.getLevel(), helper.absolutePos(pit));
        helper.assertTrue(wants.size() == 1, "an empty pit should want only pieces, wants " + wants.size() + " things");
        helper.assertTrue(wants.get(0).count() == PitKilnBlockEntity.SLOTS,
                "an empty pit should want " + PitKilnBlockEntity.SLOTS + " pieces in one haul, wants " + wants.get(0).count());
        helper.assertTrue(wants.get(0).takes().test(new ItemStack(PotteryRegistry.UNFIRED_BOWL.get())), "an unfired bowl should do");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void aWorkerFiresAPitKiln(GameTestHelper helper) {
        BlockPos pit = new BlockPos(2, 2, 2);
        for (Direction d : Direction.values()) if (d != Direction.UP) helper.setBlock(pit.relative(d), Blocks.STONE);
        helper.setBlock(pit, PotteryRegistry.PIT_KILN.get());
        BlockPos at = helper.absolutePos(pit);
        Worker who = worker(helper);
        ItemStackHandler out = new ItemStackHandler(9);
        ItemStackHandler in = supply(new ItemStack(PotteryRegistry.UNFIRED_BOWL.get(), 6), new ItemStack(Items.CHARCOAL, 4),
                new ItemStack(Items.WHEAT, 4), new ItemStack(Items.TORCH));
        if (!workUntilLit(helper, at, who, in, out)) return;
        if (count(in, PotteryRegistry.UNFIRED_BOWL.get()) != 2 || count(in, Items.TORCH) != 1) {
            helper.fail("A pit takes four pieces and keeps the torch; bowls left " + count(in, PotteryRegistry.UNFIRED_BOWL.get()));
            return;
        }
        if (!(helper.getBlockEntity(pit) instanceof PitKilnBlockEntity kiln)) {
            helper.fail("No pit kiln");
            return;
        }
        kiln.fire();
        for (int i = 0; i < 6; i++) StationWork.step(helper.getLevel(), at, who, in, out);
        if (count(out, Items.BOWL) != 4) {
            helper.fail("Expected four bowls out of the pit, found " + count(out, Items.BOWL));
            return;
        }
        helper.succeed();
    }
}
