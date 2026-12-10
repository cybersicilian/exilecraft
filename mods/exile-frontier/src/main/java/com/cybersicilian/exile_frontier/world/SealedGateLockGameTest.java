package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Sealed Gate's lock (#1543, #2850): a frame outside every gate refuses an eye until the Wither has fallen, and a
 * guarded gate opens on its own guardian's flag alone. Each test sets and clears its world flags inside one tick and
 * puts the Wither flag back as it found it, so Smog Night and the other tests that read it never see the change.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SealedGateLockGameTest {
    /** Clear of the barrier the empty template leaves at (1, 2, 1). */
    private static final BlockPos FRAME = new BlockPos(2, 1, 3);

    private SealedGateLockGameTest() {
    }

    /** Outside every gate the interim lock holds: no eye goes in before the Wither's kill flag, one does after it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFrameOutsideEveryGateWaitsForTheWither(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos frame = helper.absolutePos(FRAME);
        helper.setBlock(FRAME, Blocks.END_PORTAL_FRAME.defaultBlockState());
        helper.assertTrue(SealedGateLock.gateId(level, frame) == null, "the test frame stands inside a Sealed Gate");
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 1))),
                "sealed_gate_test");
        boolean witherFell = data.hasFlag(SealedGateLock.INTERIM);
        try {
            data.clearFlag(SealedGateLock.INTERIM);
            helper.assertTrue(SealedGateLock.sealed(level, frame), "the frame is open before the Wither fell");
            helper.assertFalse(pressEye(level, player, frame), "the frame took an eye before the Wither fell");

            data.setFlag(SealedGateLock.INTERIM);
            helper.assertFalse(SealedGateLock.sealed(level, frame), "the frame is still sealed after the Wither fell");
            helper.assertTrue(pressEye(level, player, frame), "the frame refused an eye after the Wither fell");
        } finally {
            if (witherFell) data.setFlag(SealedGateLock.INTERIM);
            else data.clearFlag(SealedGateLock.INTERIM);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * Once the guardian tag names a creature, a frame inside a gate waits for that gate's own flag: the Wither's kill
     * does not open it, and unsealing one gate leaves another shut. Throwaway gate ids keep the flags out of real gates.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aGuardedGateOpensOnItsOwnGuardianOnly(GameTestHelper helper) {
        SettlementData data = SettlementData.get(helper.getLevel().getServer());
        String gate = "sealed_gate/test-" + UUID.randomUUID();
        String other = "sealed_gate/test-" + UUID.randomUUID();
        Predicate<String> world = data::hasFlag;
        try {
            helper.assertTrue(SealedGateLock.sealed(gate, world), "a guarded gate is open before its guardian fell");
            helper.assertTrue(SealedGateLock.sealed(gate, SealedGateLock.INTERIM::equals),
                    "the Wither's kill opened a guarded gate");

            data.setFlag(SealedGateLock.unsealFlag(gate));
            helper.assertFalse(SealedGateLock.sealed(gate, world), "the gate stays sealed after its guardian fell");
            helper.assertTrue(SealedGateLock.sealed(other, world), "one gate's guardian opened another gate");
        } finally {
            data.clearFlag(SealedGateLock.unsealFlag(gate));
        }
        helper.assertTrue(SealedGateLock.sealed(gate, world), "the throwaway gate's flag outlived the test");
        helper.succeed();
    }

    /** Presses an eye of ender into the frame the way a player's click does; true when the frame now holds one. */
    private static boolean pressEye(ServerLevel level, TestPlayer player, BlockPos frame) {
        ItemStack eye = new ItemStack(Items.ENDER_EYE);
        player.setItemInHand(InteractionHand.MAIN_HAND, eye);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(frame).add(0, 0.5, 0), Direction.UP, frame, false);
        player.gameMode.useItemOn(player, level, eye, InteractionHand.MAIN_HAND, hit);
        return level.getBlockState(frame).getValue(EndPortalFrameBlock.HAS_EYE);
    }
}
