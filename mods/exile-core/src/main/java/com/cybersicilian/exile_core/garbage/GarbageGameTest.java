package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.api.ExileServices;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Garbage in and out: a landfill takes garbage up to its capacity, a finished stew leaves garbage, and the Nullium bin
 * unmakes garbage and tailings fed by a hopper without filling or fouling the chunk (#1077).
 */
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

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void nulliumBinUnmakesWithoutFilling(GameTestHelper helper) {
        BlockPos bin = new BlockPos(1, 1, 1);
        helper.setBlock(bin, GarbageRegistry.NULLIUM_BIN.get().defaultBlockState());
        LandfillBlockEntity sink = (LandfillBlockEntity) helper.getBlockEntity(bin);
        if (!sink.unmakes()) {
            helper.fail("The Nullium bin has no unmaking sink row in data");
            return;
        }
        BlockPos at = helper.absolutePos(bin);
        var pollution = ExileServices.pollution();
        double air = pollution.airAt(helper.getLevel(), at);
        IItemHandler cap = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        if (cap == null) {
            helper.fail("The Nullium bin has no hopper capability");
            return;
        }
        // more than the biggest landfill holds, garbage and tailings both
        for (int i = 0; i < 40; i++) {
            ItemStack stack = new ItemStack(i % 2 == 0 ? GarbageRegistry.GARBAGE_ITEM.get() : GarbageRegistry.TAILINGS_ITEM.get(), 64);
            if (!cap.insertItem(0, stack, false).isEmpty()) {
                helper.fail("The Nullium bin refused waste after " + sink.unmade() + " items");
                return;
            }
        }
        if (sink.fill() != 0 || sink.fraction() != 0 || sink.unmade() != 40 * 64) {
            helper.fail("The Nullium bin filled: fill " + sink.fill() + ", unmade " + sink.unmade());
            return;
        }
        // and what a chute or funnel hands it a stack at a time goes the same way: through the block's item handler,
        // the pack's one item transfer (a placed hopper moves nothing, RetiredHopperMixin, #959, so none stands here)
        for (ItemStack handed : new ItemStack[] {new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(), 2),
                new ItemStack(GarbageRegistry.TAILINGS_ITEM.get(), 2)}) {
            long before = sink.unmade();
            helper.assertTrue(cap.insertItem(0, handed.copy(), true).isEmpty() && sink.unmade() == before,
                    "asking whether the bin takes " + handed + " unmade something, or it would not take it");
            helper.assertTrue(cap.insertItem(0, handed, false).isEmpty(), "the bin refused " + handed);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(sink.unmade() == 40 * 64 + 4 && sink.fill() == 0, "the bin did not unmake the handed waste");
            helper.assertTrue(pollution.airAt(helper.getLevel(), at) <= air, "the chunk's air rose");
            helper.assertTrue(pollution.garbageIn(helper.getLevel(), at.offset(-8, -1, -8), at.offset(8, 3, 8)) == 0,
                    "the bin left garbage heaps");
        });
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
