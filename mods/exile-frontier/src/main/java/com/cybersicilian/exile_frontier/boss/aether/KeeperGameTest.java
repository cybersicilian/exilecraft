package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Meridian Keepers' layers (docs/bosses/aether-side-bosses.md; #734): a tagged mob gets its Keeper's fight and
 * any other mob none; a Keeper sleeps in its cell, still and unhurt, until it may wake, and they wake one at a time
 * in order; the Keeper of Tides takes nothing in water; what a fight builds in the dome goes when it ends.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KeeperGameTest {
    private KeeperGameTest() {
    }

    private static <T extends Mob> T keeper(GameTestHelper helper, EntityType<T> type, String which, BlockPos at) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level);
        BlockPos abs = helper.absolutePos(at);
        mob.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0F, 0.0F);
        if (which != null) mob.addTag(KeeperFight.TAG + which);
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "empty", batch = "keepers")
    public static void aTaggedMobIsItsKeeperAndSleepsInItsCell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Breeze winds = keeper(helper, EntityType.BREEZE, "winds", new BlockPos(1, 2, 1));
        Blaze suns = keeper(helper, EntityType.BLAZE, "suns", new BlockPos(2, 2, 1));
        Blaze plain = keeper(helper, EntityType.BLAZE, null, new BlockPos(1, 2, 2));
        WindKeeper wind = LayerFights.of(winds, WindKeeper.class);
        SunKeeper sun = LayerFights.of(suns, SunKeeper.class);
        helper.assertTrue(wind != null && sun != null, "a tagged mob got no Keeper's fight");
        helper.assertTrue(LayerFights.of(plain, KeeperFight.class) == null, "an untagged blaze was taken for a Keeper");
        helper.assertTrue(wind.dormant() && winds.isNoAi(), "a Keeper did not start asleep");
        helper.assertTrue(wind.bossHurt(level, winds, level.damageSources().generic(), 10.0F) == 0.0F, "a sleeping Keeper was hurt");
        helper.assertTrue(wind.order() < sun.order() && wind.act() == 6 && sun.act() == 7, "the waking order is wrong");
        helper.assertTrue(winds.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) == 2.0, "the Keeper is not drawn at its size");
        LayerFights.of(level).end(level, wind.boss);
        LayerFights.of(level).end(level, sun.boss);
        winds.discard();
        suns.discard();
        plain.discard();
        helper.succeed();
    }

    /**
     * The flood pours only over a floor ("never into a hole") and only into open air, and the test's ground had
     * neither: the Keeper stands at (1, 2, 1), over thin air but for the runner's barrier cage round the 1-block
     * template, whose roof fills the cells over its walls. So the test lays its hall a floor (seven by seven, clear of
     * the batch's neighbours six blocks off) and opens the cage over it, and takes the floor up again at its end.
     */
    @GameTest(template = "empty", batch = "keepers")
    public static void theKeeperOfTidesTakesNothingInWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = new BlockPos(-2, 1, -2), to = new BlockPos(4, 1, 4);
        Arena.forceLoad(helper, from, to);
        Arena.open(helper, from.above(), to.above(2));
        for (BlockPos p : BlockPos.betweenClosed(from, to)) helper.setBlock(p, Blocks.STONE);
        TestEnd.then(helper, () -> Arena.open(helper, from, to));
        Bogged tides = keeper(helper, EntityType.BOGGED, "tides", new BlockPos(1, 2, 1));
        TideKeeper fight = LayerFights.of(tides, TideKeeper.class);
        helper.assertTrue(fight != null, "the tagged bogged got no fight");
        fight.dormant = false;
        fight.woke(level, tides, level.getGameTime());
        helper.assertTrue(fight.flooded && !fight.water.isEmpty(), "the hall did not flood");
        helper.assertTrue(!fight.plinths.isEmpty(), "no plinth stands");
        helper.assertTrue(tides.getMainHandItem().isEmpty(), "it kept vanilla's bow");
        helper.assertTrue(fight.bossHurt(level, tides, level.damageSources().generic(), 10.0F) == (tides.isInWater() ? 0.0F : 10.0F),
                "the strand rule did not hold");
        List<BlockPos> wet = List.copyOf(fight.water.positions());
        LayerFights.of(level).end(level, fight.boss);
        for (BlockPos p : wet) helper.assertTrue(!level.getBlockState(p).is(Blocks.WATER), "the water was not taken back");
        tides.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "keepers")
    public static void aGlareBurnsOnlyThoseFacingIt(GameTestHelper helper) {
        var player = com.cybersicilian.exile_frontier.gametest.TestPlayers.spawn(helper,
                helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2.0, 1.5)), "gazer");
        net.minecraft.world.phys.Vec3 ahead = player.getEyePosition().add(player.getLookAngle().scale(8.0));
        net.minecraft.world.phys.Vec3 behind = player.getEyePosition().subtract(player.getLookAngle().scale(8.0));
        helper.assertTrue(SunKeeper.facing(player, ahead, 60.0), "a player looking at it was not facing it");
        helper.assertTrue(!SunKeeper.facing(player, behind, 60.0), "a player with their back to it was facing it");
        helper.succeed();
    }
}
