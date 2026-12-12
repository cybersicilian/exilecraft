package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Strikefields Reach (#3299, #2654): rule rate, Keeper's Hall, Fulgurium, and Reach fauna. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StrikefieldsGameTest {
    private StrikefieldsGameTest() {}

    @GameTest(template = "empty")
    public static void strikefieldsRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(StrikefieldsRule.machineRate(level) == 1.0, "overworld runs at full rate");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildStrikefieldsHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.FULGURIUM_ORE.get()),
                "central discharge plinth sits on Fulgurium Ore");
        h.assertTrue(level.getBlockState(center.above(2)).is(Blocks.LIGHTNING_ROD),
                "central plinth is topped by a lightning rod");

        h.assertTrue(ReachFauna.COIL_GRAZER.get().create(level) != null, "Coil Grazer spawns");
        h.assertTrue(ReachFauna.ARC_STALKER.get().create(level) != null, "Arc Stalker spawns");
        h.assertTrue(ReachFauna.SPIRE_RAIDER.get().create(level) != null, "Spire Raider spawns");

        ReachFauna.Sparkcur sparkcur = h.spawnWithNoFreeWill(ReachFauna.SPARKCUR.get(), new BlockPos(1, 1, 1));
        Sheep first = h.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(2, 1, 1));
        Sheep nearby = h.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(4, 1, 1));
        float nearbyBefore = nearby.getHealth();
        sparkcur.doHurtTarget(first);
        h.assertTrue(nearby.getHealth() < nearbyBefore, "Sparkcur bite chains to nearby target within 4 blocks");
        sparkcur.discard();
        first.discard();
        nearby.discard();

        ReachFauna.Stormhound hound = h.spawnWithNoFreeWill(ReachFauna.STORMHOUND.get(), new BlockPos(1, 1, 1));
        Vec3 strikePos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(10, 1, 10)));
        hound.rideStrike(strikePos);
        h.assertTrue(hound.position().distanceToSqr(strikePos) < 1.0, "Stormhound rides lightning strike to destination");
        hound.discard();

        BlockPos rodPos = new BlockPos(6, 1, 6);
        h.setBlock(rodPos, Blocks.LIGHTNING_ROD);
        ReachFauna.Coilgnaw gnaw = h.spawnWithNoFreeWill(ReachFauna.COILGNAW.get(), new BlockPos(5, 1, 6));
        gnaw.gnawNearestRod(level);
        h.assertTrue(h.getBlockState(rodPos).isAir(), "Coilgnaw ungrounds a nearby lightning rod");
        gnaw.discard();

        h.succeed();
    }
}
