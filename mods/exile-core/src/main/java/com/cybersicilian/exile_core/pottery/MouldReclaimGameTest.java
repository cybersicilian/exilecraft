package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests the cold ingot mould's all-or-nothing reclaim boundary with pack casting data. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MouldReclaimGameTest {
    private MouldReclaimGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void coldReclaimRejectsWrongFluidAndPreservesPaidMetal(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos.below(), Blocks.STONE);
        h.setBlock(pos, PotteryRegistry.INGOT_MOULD.get());
        com.cybersicilian.exile_core.gametest.BorderTicks.keep(h, pos);
        MouldBlockEntity mould = (MouldBlockEntity) h.getBlockEntity(pos);
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(),
                new GameProfile(UUID.fromString("b0d1e000-0000-4000-8000-000000003845"), "reclaim_test"));
        ResourceLocation copper = ResourceLocation.parse("tconstruct:molten_copper");
        ResourceLocation tin = ResourceLocation.parse("tconstruct:molten_tin");
        ItemStack source = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        source.set(PotteryRegistry.MOLTEN.get(), new Molten(copper, 90));
        mould.pour(player, source);
        h.assertTrue(!mould.empty() && !source.has(PotteryRegistry.MOLTEN.get()), "Copper pour did not consume 90 mB");
        ItemStack receiver = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        h.assertTrue(!mould.reclaim(receiver) && !mould.empty(), "Hot reclaim changed custody");
        h.runAfterDelay(600, () -> {
            h.assertTrue(!mould.hot() && !mould.filling(), "Mould did not cool");
            receiver.set(PotteryRegistry.MOLTEN.get(), new Molten(tin, 1));
            h.assertTrue(!mould.reclaim(receiver) && !mould.empty(), "Wrong fluid accepted");
            h.assertTrue(receiver.get(PotteryRegistry.MOLTEN.get()).amount() == 1, "Rejected receiver changed");
            receiver.set(PotteryRegistry.MOLTEN.get(), new Molten(copper, CrucibleBlockEntity.CAPACITY));
            h.assertTrue(!mould.reclaim(receiver) && !mould.empty(), "Full receiver accepted");
            h.assertTrue(receiver.get(PotteryRegistry.MOLTEN.get()).amount() == CrucibleBlockEntity.CAPACITY,
                    "Full receiver changed");
            receiver.remove(PotteryRegistry.MOLTEN.get());
            h.assertTrue(mould.reclaim(receiver), "Cold reclaim failed");
            Molten returned = receiver.get(PotteryRegistry.MOLTEN.get());
            h.assertTrue(returned != null && returned.fluid().equals(copper) && returned.amount() == 90,
                    "Reclaim did not return the paid copper");
            h.assertTrue(mould.empty() && h.getBlockState(pos).isAir(), "Reclaim did not release unwaxed mould");
            h.succeed();
        });
    }
}
