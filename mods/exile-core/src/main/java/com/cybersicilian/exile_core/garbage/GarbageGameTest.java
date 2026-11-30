package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Garbage in and out: a landfill takes garbage up to its capacity, and a finished stew leaves garbage. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GarbageGameTest {
    private GarbageGameTest() {}

    @GameTest(template = "empty")
    public static void landfillTakesGarbageUntilFull(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, GarbageRegistry.LANDFILL.get().defaultBlockState());
        LandfillBlockEntity landfill = (LandfillBlockEntity) helper.getBlockEntity(rel);
        int capacity = landfill.capacity();
        if (capacity <= 0) {
            helper.fail("The landfill has no capacity row in data");
            return;
        }
        ItemStack all = new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(), capacity);
        ItemStack rest = landfill.insert(all, false);
        if (!rest.isEmpty() || landfill.fill() != capacity) {
            helper.fail("Did not bury " + capacity + " garbage: fill " + landfill.fill());
            return;
        }
        ItemStack refused = landfill.insert(new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(), 5), false);
        if (refused.getCount() != 5 || landfill.fill() != capacity) {
            helper.fail("A full landfill took more: fill " + landfill.fill());
            return;
        }
        IItemHandler hopper = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rel), null);
        if (hopper == null || hopper.insertItem(0, new ItemStack(GarbageRegistry.GARBAGE_ITEM.get()), true).getCount() != 1) {
            helper.fail("The hopper capability is missing or took garbage when full");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyLinedLandfillTakesTailings(GameTestHelper helper) {
        BlockPos plain = new BlockPos(1, 1, 1), lined = new BlockPos(3, 1, 1);
        helper.setBlock(plain, GarbageRegistry.LANDFILL.get().defaultBlockState());
        helper.setBlock(lined, GarbageRegistry.LINED_LANDFILL.get().defaultBlockState());
        ItemStack tailings = new ItemStack(GarbageRegistry.TAILINGS_ITEM.get(), 3);
        LandfillBlockEntity a = (LandfillBlockEntity) helper.getBlockEntity(plain);
        LandfillBlockEntity b = (LandfillBlockEntity) helper.getBlockEntity(lined);
        if (a.insert(tailings, false).getCount() != 3 || a.fill() != 0) {
            helper.fail("An unlined landfill took tailings");
            return;
        }
        if (!b.insert(tailings, false).isEmpty() || b.tailings() != 3) {
            helper.fail("A lined landfill refused tailings");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eatingAStewLeavesGarbage(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.getInventory().clearContent();
        ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
        ItemStack eaten = stew.copy();   // as LivingEntity.completeUsingItem: the event sees the stack before it was used up
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, eaten, 0, stew.finishUsingItem(helper.getLevel(), player)));
        int garbage = player.getInventory().countItem(GarbageRegistry.GARBAGE_ITEM.get());
        player.getInventory().clearContent();
        if (garbage < 1) {
            helper.fail("Finishing a mushroom stew left no garbage");
            return;
        }
        helper.succeed();
    }
}
