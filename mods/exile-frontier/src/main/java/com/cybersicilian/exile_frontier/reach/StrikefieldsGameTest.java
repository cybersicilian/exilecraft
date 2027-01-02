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
    public static void stormGroundPreservesTheStrikeAndPriorityBudgets(GameTestHelper h) {
        var bank = new net.minecraft.nbt.CompoundTag();
        bank.putInt("tier", 2);
        int strike = StrikefieldsRule.STRIKE_FE;
        h.assertTrue(StormBank.capture(bank, 120, 1, strike) == strike, "first rod charges its bank");
        var loaded = bank.copy();
        h.assertTrue(StormBank.capture(loaded, 120, 1, strike) == 0, "a saved rod cannot charge twice");
        h.assertTrue(StormBank.capture(loaded, 120, 2, strike) == strike, "a second module admits a second rod");
        h.assertTrue(StormBank.capture(loaded, 120, 3, strike) == 0, "collector count limits the surge");
        int capacity = 2 * StormBank.CAPACITY;
        loaded.putInt("fe", capacity - 17);
        h.assertTrue(StormBank.capture(loaded, 240, 1, strike) == 17, "only the free capacity is taken");
        h.assertTrue(loaded.getInt("fe") == capacity, "bank remains bounded");
        h.assertTrue(StormBank.allowance(capacity / 5 + 9, 2, false) == 9, "ordinary output stops at the reserve");
        h.assertTrue(StormBank.allowance(capacity / 5, 2, true) == 2 * StormBank.OUTPUT, "priority can use the reserve");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void freightWaitsForAnEntirePallet(GameTestHelper h) {
        var state = Blocks.BARREL.defaultBlockState();
        var source = new net.minecraft.world.level.block.entity.BarrelBlockEntity(BlockPos.ZERO, state);
        var sink = new net.minecraft.world.level.block.entity.BarrelBlockEntity(BlockPos.ZERO, state);
        var iron = net.minecraft.world.item.Items.IRON_INGOT;
        source.setItem(0, new net.minecraft.world.item.ItemStack(iron, 64));
        for (int i = 0; i < sink.getContainerSize(); i++)
            sink.setItem(i, new net.minecraft.world.item.ItemStack(iron, 64));
        sink.getItem(0).shrink(1);
        h.assertTrue(!ReachBatches.ship(source, sink), "partial room stops the shipment");
        h.assertTrue(source.getItem(0).getCount() == 64 && sink.getItem(0).getCount() == 63, "no partial commit");
        sink.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(ReachBatches.ship(source, sink), "one free slot admits the stack");
        h.assertTrue(source.isEmpty() && sink.getItem(0).getCount() == 64 && sink.getItem(1).getCount() == 63,
                "the entire shipment arrives once");
        h.succeed();
    }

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
