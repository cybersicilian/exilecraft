package com.cybersicilian.exile_core.quern;

import com.cybersicilian.exile.rules.work.Grain;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The grain ladder's crank rung (docs/progression/processing-ladders.md, grain; #2331), measured against Create's own
 * milling recipe through {@link Grain#QUERN}: two wheat fed to the quern through its handler come out of the tray as
 * the millstone's flour, and nothing that isn't a grain goes in. Worked by a townsperson-style worker, so no calories
 * enter. Create supplies the recipe: a run without it skips with a warning.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class QuernGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos WORKER = new BlockPos(1, 2, 1);

    private QuernGameTest() {}

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "room7")
    public static void theQuernGrindsAFedStack(GameTestHelper helper) {
        if (!Grinding.grinds(helper.getLevel(), new ItemStack(Items.WHEAT))) {
            ExileCore.LOGGER.warn("Quern GameTest skipped: no create:milling recipe for wheat (Create not loaded)");
            helper.succeed();
            return;
        }
        helper.setBlock(AT, QuernRegistry.QUERN.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        QuernBlockEntity quern = (QuernBlockEntity) helper.getBlockEntity(AT);
        IItemHandler side = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (side == null) throw new IllegalStateException("the quern has no item handler");
        ItemStack flour = Grinding.handGround(helper.getLevel(), new ItemStack(Items.WHEAT));
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "sticks don't go in the eye");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.WHEAT, 2), false).isEmpty(), "two wheat go in");
        helper.assertTrue(side.insertItem(1, new ItemStack(Items.WHEAT), false).getCount() == 1, "nothing goes into the tray");
        helper.assertTrue(helper.getBlockState(AT).getValue(QuernBlock.LOADED), "the quern shows its load");
        Villager body = helper.spawnWithNoFreeWill(EntityType.VILLAGER, WORKER);
        Worker who = Worker.mob(body, skill -> 1, s -> ItemStack.EMPTY);
        for (int i = 0; i < 2 * Grain.QUERN.strokes(); i++) helper.assertTrue(quern.stroke(who, ItemStack.EMPTY), "turn " + i);
        helper.assertTrue(!quern.stroke(who, ItemStack.EMPTY), "an empty quern doesn't turn");
        helper.assertTrue(side.extractItem(0, 64, false).isEmpty(), "grain never comes out through the handler");
        List<ItemStack> tray = new ArrayList<>();
        for (int i = 1; i < side.getSlots(); i++) tray.add(side.extractItem(i, 64, false));
        int want = 2 * Grain.QUERN.yield(flour.getCount());
        helper.assertTrue(count(tray, flour.getItem()) == want, "flour " + want + ", got " + count(tray, flour.getItem()));
        helper.assertTrue(!helper.getBlockState(AT).getValue(QuernBlock.LOADED), "the quern is bare again");
        helper.succeed();
    }
}
