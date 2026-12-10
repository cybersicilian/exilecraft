package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Pickling;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.pickle.PickleRegistry;
import com.cybersicilian.exile_core.food.pickle.PicklingCrockBlockEntity;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The cellar (#2672): a larder, a pickling crock started by hand with one egg, and a chest holding two salted cuts and
 * three more eggs. The courier hangs both cuts and fills the crock, whose lid shuts itself; the board lists the crock
 * and both hooks with days left. Nothing comes out before its days; three cellar days on, the cured cuts and the four
 * pickled eggs are carried to the chest. The cellar is ticked directly (it keeps its own clock); the hooks are given
 * their cellar days as in {@link LarderGameTest}, the crock its days by the world's clock, so it runs in a batch alone.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CellarGameTest {
    private static final BlockPos LARDER = new BlockPos(1, 2, 1), CROCK = new BlockPos(3, 2, 1), CHEST = new BlockPos(1, 2, 3);
    private static final int MAX_TICKS = 3000;

    private CellarGameTest() {}

    @GameTest(template = "empty", batch = "exile_cellar")   // alone in its batch: it moves the world's clock
    public static void aCureAndAPickleFromTheLarderTakeTheirDaysAndComeOutToAChest(GameTestHelper helper) {
        for (BlockPos p : List.of(LARDER, CROCK, CHEST)) helper.setBlock(p.below(), Blocks.STONE);
        helper.setBlock(LARDER, ExileFood.LARDER.get());
        helper.setBlock(CROCK, PickleRegistry.PICKLING_CROCK.get());
        helper.setBlock(CHEST, Blocks.CHEST);
        ServerLevel level = helper.getLevel();
        LarderBlockEntity larder = (LarderBlockEntity) helper.getBlockEntity(LARDER);
        PicklingCrockBlockEntity crock = (PicklingCrockBlockEntity) helper.getBlockEntity(CROCK);
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CHEST), null);
        helper.assertTrue(chest != null, "the chest has no item handler");
        // the crock is started by hand: one bottle of brine, one egg (its kind is picked)
        helper.assertTrue(crock.pour() && crock.add(new ItemStack(Items.EGG)) == 1, "the crock starts by hand");
        ItemStack cuts = new ItemStack(Items.BEEF, 2);
        cuts.set(Pelts.SALTED.get(), Unit.INSTANCE);
        chest.insertItem(0, cuts, false);
        chest.insertItem(1, new ItemStack(Items.EGG, Pickling.COVER - 1), false);
        CompoundTag data = new CellarPanel(larder).data();   // the panel's own state, so its rows read this run

        run(level, larder, data, () -> larder.rack().marks(false).size() == 2 && crock.crock().sealed());
        helper.assertTrue(larder.rack().marks(false).size() == 2, "both salted cuts hang");
        helper.assertTrue(crock.crock().sealed() && crock.food().getCount() == Pickling.COVER, "the crock is filled and its lid shut");
        List<MachinePanel.Job> rows = new CellarPanel(larder).jobs();
        helper.assertTrue(rows.size() == 3, "the crock and two hooks are three rows, got " + rows.size());
        // The plot is open air, not a cool room, so the hooks' cures stand stopped (warm); every row still shows its days
        // left, and the sealed crock runs (#2917).
        helper.assertTrue(rows.stream().allMatch(j -> j.chips().get(1).figure().endsWith("d")
                && j.chips().get(1).status() != ProcessJob.Status.DONE), "each vessel shows its days left");
        helper.assertTrue(rows.stream().anyMatch(j -> j.chips().get(1).status() == ProcessJob.Status.RUNNING), "the sealed crock runs");

        run(level, larder, data, () -> false, 200);
        helper.assertTrue(count(chest, s -> s.has(ExileFood.CURED.get()) || s.has(PickleRegistry.PICKLED.get())) == 0,
                "nothing comes out before its days");

        ServerLevel clock = level.getServer().overworld();
        long was = clock.getDayTime();
        try {
            long today = FoodStacks.today(level);
            larder.rack().advance(today + (long) Math.ceil(com.cybersicilian.exile.rules.Curing.CURE_DAYS), () -> Spoilage.Storage.CELLAR);
            clock.setDayTime(was + Pickling.DAYS * FoodStacks.TICKS_PER_DAY);
            helper.assertTrue(new CellarPanel(larder).jobs().stream().filter(MachinePanel.Job::stopped).count() == 0,
                    "ready vessels aren't stopped");
            run(level, larder, data, () -> larder.rack().marks(false).isEmpty() && crock.food().isEmpty()
                    && !data.getCompound(Cellar.TAG).contains("carry"));
            int cured = count(chest, s -> s.is(Items.BEEF) && s.has(ExileFood.CURED.get()));
            int pickled = count(chest, s -> s.has(PickleRegistry.PICKLED.get()));
            helper.assertTrue(cured == 2, "two cured cuts should be in the chest, found " + cured);
            helper.assertTrue(pickled == Pickling.COVER, Pickling.COVER + " pickled eggs should be in the chest, found " + pickled);
        } finally {
            clock.setDayTime(was);
        }
        helper.succeed();
    }

    private static void run(ServerLevel level, LarderBlockEntity larder, CompoundTag data, BooleanSupplier until) {
        run(level, larder, data, until, MAX_TICKS);
    }

    /** Ticks the cellar until {@code until} holds, at most {@code ticks} times. */
    private static void run(ServerLevel level, LarderBlockEntity larder, CompoundTag data, BooleanSupplier until, int ticks) {
        for (int i = 0; i < ticks && !until.getAsBoolean(); i++) Cellar.tick(level, larder, data, Cellar.Mode.BOTH);
    }

    private static int count(IItemHandler h, Predicate<ItemStack> which) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (which.test(h.getStackInSlot(i))) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
