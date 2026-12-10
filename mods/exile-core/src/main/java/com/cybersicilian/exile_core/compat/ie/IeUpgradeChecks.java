package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.mixin.compat.ie.CokeOvenStateAccess;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** {@link IeUpgradesGameTest}'s body: loaded only with IE. Its oven builder is shared with {@link IeCokeYardChecks}. */
final class IeUpgradeChecks {
    /** The oven's 3×3×3 of coke brick from here. */
    static final BlockPos MIN = new BlockPos(1, 1, 1);
    /** Ticks the batch is watched for: bare, it counts down exactly this many. */
    private static final int WATCH = 100;

    private IeUpgradeChecks() {}

    static void aSpeedUpgradeCooksTheCokeFaster(GameTestHelper helper) {
        Block brick = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cokebrick"));
        for (BlockPos p : BlockPos.betweenClosed(MIN, MIN.offset(2, 2, 2))) helper.setBlock(p, brick);
        helper.setBlock(MIN.offset(3, 1, 1), KilnGameTest.upgrade("brass_speed_upgrade"));   // against the east wall
        ServerPlayer p = MockPlayers.join(helper, "coker");
        try {
            if (!form(helper, p)) {
                helper.fail("the coke brick didn't form a coke oven");
                return;
            }
        } finally {
            MockPlayers.leave(p);
        }
        CokeOvenLogic.State state = state(helper);
        state.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 8));
        helper.runAfterDelay(20, () -> {   // the oven takes up the coal on a tick of its own
            CokeOvenStateAccess oven = (CokeOvenStateAccess) (Object) state(helper);
            int start = oven.exile$process();
            helper.assertTrue(start > WATCH * 2, "the oven started no batch long enough to watch (" + start + " ticks)");
            helper.runAfterDelay(WATCH, () -> {
                int counted = start - oven.exile$process();
                helper.assertTrue(counted > WATCH, "a brass speed upgrade on the oven counted its batch down " + counted
                        + " ticks in " + WATCH);
                helper.succeed();
            });
        });
    }

    /** Uses a hammer on the middle of each side until IE forms the oven (any hammer forms, {@link AnyHammerForms}). */
    static boolean form(GameTestHelper helper, ServerPlayer p) {
        ItemStack hammer = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "hammer")));
        BlockPos mid = MIN.offset(1, 1, 1);
        for (Direction d : Direction.values()) {
            BlockPos face = mid.relative(d);
            if (IeForming.tryForm(helper.getLevel(), helper.absolutePos(face), d, p, hammer)) return true;
        }
        return false;
    }

    static CokeOvenLogic.State state(GameTestHelper helper) {
        return IeFurnacePanel.master(helper.getLevel(), helper.absolutePos(MIN))
                .filter(be -> be instanceof MultiblockBlockEntityMaster<?>)
                .map(be -> ((MultiblockBlockEntityMaster<?>) be).getHelper().getState())
                .filter(s -> s instanceof CokeOvenLogic.State)
                .map(CokeOvenLogic.State.class::cast)
                .orElseThrow(() -> new IllegalStateException("no formed coke oven"));
    }
}
