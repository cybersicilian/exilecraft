package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Draught;
import com.cybersicilian.exile.rules.boss.Lee;
import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1130: each built boss's lever is a condition, so a road other than the plan's default pulls it. The Keeper is
 * quenched by water poured on it from anywhere (no sluice), and steamed by ice under its feet; the Regent's flue is
 * choked by a block laid over the stack (no damper) and gutters when the last damper shuts; the Orrery's gust is
 * blocked by a wall a player built and by a golem standing upwind.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossLeverGameTest {
    private BossLeverGameTest() {
    }

    /**
     * A stone floor under the test, so the bosses and the player stand where the test expects, and {@code body} once
     * every chunk under it ticks entities. The 1-block template forces only its own chunk, so in a run whose origin
     * falls on a chunk's last column a boss spawned a block over never ticked (#1747, #530); the body's delays count
     * from then ({@code runAfterDelay}).
     */
    private static void floor(GameTestHelper helper, int radius, Runnable body) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Arena.whenLoaded(helper, new BlockPos(-radius, 0, -radius), new BlockPos(radius, 0, radius), body);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "lever_keeper_water")
    public static void keeperQuenchedByPouredWater(GameTestHelper helper) {
        floor(helper, 3, () -> {
            FoundryKeeperEntity keeper = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(1, 2, 1));
            keeper.heat().load(ThermalShock.WHITE_HOT, ThermalShock.State.WHITE_HOT.ordinal(), 0);
            ServerLevel level = helper.getLevel();
            helper.runAfterDelay(5, () -> level.setBlock(keeper.blockPosition(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL));
            helper.runAfterDelay(10, () -> {
                ThermalShock heat = keeper.heat();
                helper.assertTrue(heat.state() == ThermalShock.State.STAGGERED || heat.state() == ThermalShock.State.BRITTLE,
                        "water poured on white-hot iron left it " + heat.state());
                helper.assertTrue(heat.heat() == 0, "a quench left heat " + heat.heat());
                helper.assertTrue(!level.getFluidState(keeper.blockPosition()).is(FluidTags.WATER)
                        || !level.getFluidState(keeper.blockPosition()).isSource(), "the poured water wasn't boiled off");
                keeper.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "lever_keeper_ice")
    public static void keeperSteamedByIceBelowTheGlow(GameTestHelper helper) {
        floor(helper, 3, () -> {
            helper.setBlock(new BlockPos(1, 1, 1), Blocks.PACKED_ICE);
            FoundryKeeperEntity keeper = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(1, 2, 1));
            keeper.heat().load(50, ThermalShock.State.WORKING.ordinal(), 0);
            helper.runAfterDelay(5, () -> {
                ThermalShock heat = keeper.heat();
                helper.assertTrue(heat.state() == ThermalShock.State.WORKING, "cold below the glow quenched it");
                helper.assertTrue(heat.heat() <= 50 - ThermalShock.STEAM_COOL + 1, "ice under it didn't steam it: " + heat.heat());
                helper.assertTrue(!helper.getBlockState(new BlockPos(1, 1, 1)).is(Blocks.PACKED_ICE), "the ice didn't melt");
                keeper.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "lever_regent_flues")
    public static void regentChokedByACappedStack(GameTestHelper helper) {
        floor(helper, 6, () -> {
            BlockPos ventA = stack(helper, new BlockPos(5, 2, 1));
            BlockPos ventB = stack(helper, new BlockPos(-3, 2, 1));
            SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
            regent.flues().set(List.of(helper.absolutePos(ventA), helper.absolutePos(ventB)));
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(regent.draught().open() == 2, "two open stacks counted " + regent.draught().open());
                helper.assertTrue(Math.abs(regent.draught().damageTaken() - Draught.ALL_OPEN_TAKEN) < 1.0E-6,
                        "full draught should take " + Draught.ALL_OPEN_TAKEN);
                // No damper: a block laid over the open trapdoor caps the stack.
                helper.setBlock(ventA.above(), Blocks.COBBLESTONE);
            });
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(regent.draught().open() == 1, "a capped stack still drew");
                helper.setBlock(ventB, RegentFlues.damper(false));
            });
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(regent.draught().state() == Draught.State.GUTTERING, "every flue choked but no gutter");
                helper.assertTrue(regent.draught().damageTaken() == Draught.GUTTER_TAKEN, "a guttering Regent takes double");
            });
            helper.runAfterDelay(15 + Draught.GUTTER_TICKS + Draught.BACKDRAFT_TELL + 5, () -> {
                helper.assertTrue(regent.draught().state() == Draught.State.DRAWING, "the backdraft never came");
                helper.assertTrue(helper.getBlockState(ventB).getValue(TrapDoorBlock.OPEN), "the backdraft left a damper shut");
                helper.assertTrue(!helper.getBlockState(ventA.above()).is(Blocks.COBBLESTONE), "the backdraft left the cap on");
                regent.discard();
                helper.succeed();
            });
        });
    }

    /** A test stack: three forge pillars and an open damper; returns the vent (relative). */
    private static BlockPos stack(GameTestHelper helper, BlockPos foot) {
        for (int h = 0; h < RegentFlues.HEIGHT; h++) {
            helper.setBlock(foot.above(h), FrontierRegistries.FORGE_PILLAR.get());
        }
        BlockPos vent = foot.above(RegentFlues.HEIGHT);
        helper.setBlock(vent, RegentFlues.damper(true));
        return vent;
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "lever_orrery_lee")
    public static void orreryGustBlockedByAWallOrABody(GameTestHelper helper) {
        floor(helper, 6, () -> {
            GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(-4, 12, -4));
            TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 4))), "lee_test");
            Vec3 wind = new Vec3(1, 0, 0); // blowing toward +x, so lee is a thing on the player's -x side
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(!orrery.gusts().inLee(player, wind), "open ground counted as lee");
                helper.assertTrue(Math.abs(orrery.gusts().shoveShare(player, wind, false) - 1.0) < 1.0E-6, "an open player wasn't shoved whole");
                helper.setBlock(new BlockPos(3, 3, 4), Blocks.COBBLESTONE); // a wall they built, chest high, upwind
            });
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(orrery.gusts().inLee(player, wind), "a placed wall upwind gave no lee");
                helper.assertTrue(Math.abs(orrery.gusts().shoveShare(player, wind, false) - Lee.IN_LEE) < 1.0E-6, "lee didn't cut the shove");
                helper.setBlock(new BlockPos(3, 3, 4), Blocks.AIR);
                IronGolem golem = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(2, 2, 4));
                golem.setNoAi(true);
            });
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(orrery.gusts().inLee(player, wind), "a body standing upwind gave no lee");
                helper.assertTrue(!orrery.gusts().inLee(player, wind.reverse()), "lee from the downwind side");
                orrery.discard();
                TestPlayers.remove(player);
                helper.succeed();
            });
        });
    }
}
