package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.RaidTarget;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The later rosters' targets in a real server (#2978): the Gleaning's stores, the Hush's loudest block and the players
 * Storm Night and the Eclipse go for. Each runs in one call, so no other test's invasion moves the listening between.
 * The machine test (#3039) needs Create in the run and passes without it.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionTargetGameTest {
    /** The raider's goal key ({@code RaiderRoles.GOAL}). */
    private static final String GOAL = "exile_legends.raid_goal";

    private InvasionTargetGameTest() {
    }

    /** The nearest chest with something in it is the stores; an empty one nearer is passed by. */
    @GameTest(template = "empty")
    public static void theStoresAreTheNearestStockedChest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos empty = new BlockPos(2, 2, 1), full = new BlockPos(4, 2, 1);
        helper.setBlock(empty, Blocks.CHEST);
        helper.setBlock(full, Blocks.CHEST);
        if (!(level.getBlockEntity(helper.absolutePos(full)) instanceof Container c)) {
            helper.fail("a chest should have a container");
            return;
        }
        c.setItem(0, new ItemStack(Items.BREAD, 4));
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.assertTrue(InvasionTargets.store(level, center).equals(Optional.of(helper.absolutePos(full))),
                "the stocked chest is the stores, not the empty one");
        helper.assertTrue(InvasionTargets.first(level, center, RaidTarget.STORES).equals(helper.absolutePos(full)),
                "a stores invasion first marches on it");
        c.clearContent();
        helper.assertFalse(InvasionTargets.store(level, center).equals(Optional.of(helper.absolutePos(full))),
                "an emptied store is passed by");
        helper.succeed();
    }

    /** A rung bell near the town is the loudest block; a quieter sound after it doesn't move them; it fades. */
    @GameTest(template = "empty")
    public static void theLoudestBlockDrawsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos bell = helper.absolutePos(new BlockPos(5, 2, 5)), step = helper.absolutePos(new BlockPos(2, 2, 2));
        long now = level.getGameTime();
        try {
            InvasionTargets.listen(level, center);
            InvasionTargets.heard(step, 0.15, now);
            level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2F, 1F); // heard through the event
            helper.assertTrue(InvasionTargets.loud(now).equals(Optional.of(bell)), "the bell is the loudest block");
            InvasionTargets.heard(step, 0.15, now + 1);
            helper.assertTrue(InvasionTargets.loud(now + 1).equals(Optional.of(bell)), "a footstep doesn't outshout it");
            helper.assertTrue(InvasionTargets.loud(now + InvasionTargets.LOUD_WINDOW + 5).isEmpty(), "and it fades");
            InvasionTargets.heard(helper.absolutePos(new BlockPos(1, 2, 1)).offset(500, 0, 0), 9, now + 2);
            helper.assertTrue(InvasionTargets.loud(now + 2).equals(Optional.of(bell)), "a sound far off isn't heard");
        } finally {
            InvasionTargets.listen(null, BlockPos.ZERO);
        }
        helper.succeed();
    }

    /**
     * A running Create machine is loud (#3039): a creative motor turning a shaft draws a loudest invasion, though Create
     * plays its sounds only on the client, and it outshouts a footstep heard the same tick.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRunningMachineIsLoud(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("create")) {
            helper.succeed();
            return;
        }
        Block motor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor"));
        Block shaft = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "shaft"));
        BlockPos motorAt = new BlockPos(3, 2, 3), shaftAt = motorAt.east();
        helper.setBlock(motorAt, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(shaftAt, shaft.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        // A Create machine turns on its block entities' ticks (the motor gives its speed and the shaft takes it there),
        // and the level ticks no block entity past the world border, where the runner's grid lies with Wilderness on the
        // runtime: the motor never started ("a loudest invasion first marches on the running machine", 2026-12-14).
        com.cybersicilian.exile_core.gametest.BorderTicks.keep(helper, motorAt, shaftAt);
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1)), step = helper.absolutePos(new BlockPos(2, 2, 2));
        java.util.Set<BlockPos> machine = java.util.Set.of(helper.absolutePos(motorAt), helper.absolutePos(shaftAt));
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            ServerLevel level = helper.getLevel();
            long now = level.getGameTime();
            try {
                BlockPos first = InvasionTargets.first(level, center, RaidTarget.LOUDEST);
                helper.assertTrue(machine.contains(first),
                        "a loudest invasion first marches on the running machine (it marches on " + first + ", the machine is "
                                + machine + ", the motor " + level.getBlockState(helper.absolutePos(motorAt)) + " with "
                                + level.getBlockEntity(helper.absolutePos(motorAt)) + ", the shaft "
                                + level.getBlockState(helper.absolutePos(shaftAt)) + ", past the world border "
                                + com.cybersicilian.exile_core.gametest.BorderTicks.leftOut(helper, motorAt) + ")");
                InvasionTargets.listen(level, center);
                InvasionTargets.heard(step, 0.15, now);
                InvasionTargets.hearMachines(level, center);
                helper.assertTrue(InvasionTargets.loud(now).map(machine::contains).orElse(false),
                        "the machine outshouts a footstep");
            } finally {
                InvasionTargets.listen(null, BlockPos.ZERO);
            }
        }).thenSucceed();
    }

    /** With {@code players}, an invader's goal is the player nearest it, and it sets on one it sees close by. */
    @GameTest(template = "empty")
    public static void theyGoForTheNearestPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer near = MockPlayers.join(helper, "target_near"), far = MockPlayers.join(helper, "target_far");
        try {
            BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
            near.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5);
            far.moveTo(at.getX() + 40.5, at.getY(), at.getZ() + 0.5);
            Mob m = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
            m.setNoAi(true);
            RaiderRoles.give(m, RaidRole.FLIER, null, center);
            InvasionTargets.steer(level, m, RaidTarget.PLAYERS, center, center);
            helper.assertTrue(m.getPersistentData().getLong(GOAL) == near.blockPosition().asLong(), "its goal is the nearer player");
            helper.assertTrue(m.getTarget() == near, "it sets on the player it sees close by");
            m.discard();
        } finally {
            MockPlayers.leave(near);
            MockPlayers.leave(far);
        }
        helper.succeed();
    }
}
