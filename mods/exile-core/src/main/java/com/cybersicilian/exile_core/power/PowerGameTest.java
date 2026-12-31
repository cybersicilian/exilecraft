package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A lever lights a lamp only while a charged cell touches it; a cell's signal is its charge; mined cells keep it. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PowerGameTest {
    private static final BlockPos CELL = new BlockPos(0, 2, 1);
    private static final BlockPos LEVER = new BlockPos(1, 2, 1);
    private static final BlockPos LAMP = new BlockPos(2, 2, 1);

    private PowerGameTest() {}

    private static BlockState cell(int charge) {
        return Blocks.REDSTONE_BLOCK.defaultBlockState().setValue(PowerCells.CHARGE, charge);
    }

    @GameTest(template = "empty")
    public static void aLegacyObserverStackCannotBePlaced(GameTestHelper helper) {
        var level = helper.getLevel();
        var at = helper.absolutePos(LEVER);
        var player = MockPlayers.join(helper, "legacy_eye");
        try {
            var before = BlockSnapshot.create(level.dimension(), level, at);
            helper.setBlock(LEVER, Blocks.OBSERVER);
            var event = new BlockEvent.EntityPlaceEvent(before, level.getBlockState(at.below()), player);
            helper.assertTrue(NeoForge.EVENT_BUS.post(event).isCanceled(), "observer placement allowed");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty")
    public static void aLegacyObserverCannotPulseEvenBesideACell(GameTestHelper helper) {
        helper.setBlock(CELL, cell(PowerCells.FULL));
        var level = helper.getLevel();
        var at = helper.absolutePos(LEVER);
        helper.assertTrue(PowerCells.touchesPower(level, at), "missing neighbouring supply");
        var pulse = Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.POWERED, true);
        for (Direction face : Direction.values()) {
            var state = pulse.setValue(ObserverBlock.FACING, face);
            helper.assertTrue(state.getSignal(level, at, face) == 0 && state.getDirectSignal(level, at, face) == 0,
                    "legacy observer powered " + face);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLeverPassesOnlyThePowerItIsGiven(GameTestHelper helper) {
        helper.setBlock(LEVER.below(), Blocks.STONE);
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true));
        helper.setBlock(LAMP, Blocks.REDSTONE_LAMP);
        helper.runAfterDelay(2, () -> {
            helper.assertBlockProperty(LAMP, RedstoneLampBlock.LIT, false);
            helper.setBlock(CELL, cell(PowerCells.FULL));
            helper.runAfterDelay(2, () -> {
                helper.assertBlockProperty(LAMP, RedstoneLampBlock.LIT, true);
                helper.setBlock(CELL, cell(0)); // ran flat
                helper.succeedWhen(() -> helper.assertBlockProperty(LAMP, RedstoneLampBlock.LIT, false));
            });
        });
    }

    @GameTest(template = "empty")
    public static void aCellsSignalIsItsChargeAndItRunsDown(GameTestHelper helper) {
        helper.setBlock(CELL, cell(5));
        BlockPos at = helper.absolutePos(CELL);
        int signal = helper.getLevel().getSignal(at, Direction.EAST);
        if (signal != 5) helper.fail("A cell of charge 5 gave signal " + signal);
        if (!helper.getBlockState(CELL).isRandomlyTicking()) helper.fail("A charged cell should decay on random ticks");
        if (!Blocks.REDSTONE_BLOCK.defaultBlockState().getValue(PowerCells.CHARGE).equals(PowerCells.FULL)) helper.fail("A new cell should be full");
        helper.setBlock(CELL, cell(1));
        PowerCells.decayOne(helper.getLevel(), at);
        helper.assertBlockProperty(CELL, PowerCells.CHARGE, 0);
        if (helper.getBlockState(CELL).isRandomlyTicking()) helper.fail("A spent cell should not tick");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMinedCellKeepsItsCharge(GameTestHelper helper) {
        helper.setBlock(CELL, cell(7));
        BlockPos at = helper.absolutePos(CELL);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(CELL), helper.getLevel(), at, null);
        Integer kept = drops.size() == 1
                ? drops.get(0).getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(PowerCells.CHARGE)
                : null;
        if (kept == null || kept != 7) helper.fail("Mined cell of charge 7 dropped " + drops + " (charge " + kept + ")");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chargedCellsAreRadioactiveAndSpentOnesAreNot(GameTestHelper helper) {
        BlockPos stand = helper.absolutePos(LAMP);
        helper.setBlock(CELL, cell(3));
        if (!ExilePower.nearCharged(helper.getLevel(), stand, 2)) helper.fail("A charged cell 2 blocks away should make you sick");
        helper.setBlock(CELL, cell(0));
        if (ExilePower.nearCharged(helper.getLevel(), stand, 2)) helper.fail("A spent cell should be harmless");
        helper.succeed();
    }
}
