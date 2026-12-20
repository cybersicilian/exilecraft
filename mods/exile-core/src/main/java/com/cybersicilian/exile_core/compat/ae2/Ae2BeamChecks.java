package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGrid;
import appeng.api.networking.spatial.ISpatialService;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.blockentity.spatial.SpatialIOPortBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.cluster.implementations.QuantumCluster;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.cyber.CyberData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import javax.annotation.Nullable;

/** The bodies of {@link Ae2BeamGameTest}; only loaded when AE2 is. Charges are set directly: no Oritech in Core's run. */
final class Ae2BeamChecks {
    private static final long LINK_CAPACITY = LaserPower.buffer(LaserPower.QUANTUM_LINK_FE_PER_TICK);
    /** Twenty ticks of link: enough to see it form, short enough to see it drop. */
    private static final long SHORT_CHARGE = 20L * LaserPower.QUANTUM_LINK_FE_PER_TICK;

    /** A creative cell with three 3-long pylon arms running east, up and south from it, as AE2's own spatial plots. */
    private static final BlockPos FRAME = new BlockPos(2, 1, 2);
    private static final BlockPos PORT = FRAME.west();
    private static final BlockPos PORT_SIGNAL = PORT.above();
    /** In the 2×2×2 the arms enclose, (3..4, 2..3, 3..4): what a transfer carries off. */
    private static final BlockPos INSIDE = new BlockPos(3, 2, 3);

    private Ae2BeamChecks() {}

    /** A 3×3 quantum ring standing in the x/y plane at {@code z}, chamber in the middle; returns the chamber. */
    private static QuantumBridgeBlockEntity bridge(GameTestHelper helper, int z, ItemStack singularity) {
        for (int x = 1; x <= 3; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(new BlockPos(x, y, z), (x == 2 && y == 2 ? AEBlocks.QUANTUM_LINK : AEBlocks.QUANTUM_RING).block());
            }
        }
        QuantumBridgeBlockEntity chamber = helper.getBlockEntity(new BlockPos(2, 2, z));
        chamber.getInternalInventory().setItemDirect(0, singularity);
        return chamber;
    }

    private static ItemStack[] pair() {
        ItemStack a = AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack();
        QuantumBridgeBlockEntity.assignFrequency(a);
        return new ItemStack[] {a, a.copy()};
    }

    private static boolean linked(QuantumBridgeBlockEntity chamber) {
        QuantumCluster cluster = chamber.getCluster();
        return cluster != null && ((LinkedCluster) (Object) cluster).exile$linked();
    }

    static void linkRunsWhileTheBeamLasts(GameTestHelper helper) {
        ItemStack[] pair = pair();
        QuantumBridgeBlockEntity a = bridge(helper, 1, pair[0]);
        QuantumBridgeBlockEntity b = bridge(helper, 5, pair[1]);
        BeamCharge.fill(a, SHORT_CHARGE, LINK_CAPACITY);
        BeamCharge.fill(b, SHORT_CHARGE, LINK_CAPACITY);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(linked(a) && linked(b), "The charged bridges never linked"))
                .thenExecute(() -> {
                    var node = a.getMainNode().getNode();
                    helper.assertTrue(node != null && node.getIdlePowerUsage() == 0, "The chamber still draws grid power");
                })
                .thenWaitUntil(() -> helper.assertFalse(linked(a) || linked(b), "The link outlived its beam"))
                .thenExecute(() -> helper.assertTrue(BeamCharge.get(a) < LaserPower.QUANTUM_LINK_FE_PER_TICK,
                        "The link dropped with " + BeamCharge.get(a) + " FE left"))
                .thenSucceed();
    }

    static void linkWaitsForBothBeams(GameTestHelper helper) {
        ItemStack[] pair = pair();
        QuantumBridgeBlockEntity a = bridge(helper, 1, pair[0]);
        QuantumBridgeBlockEntity b = bridge(helper, 5, pair[1]);
        BeamCharge.fill(a, LINK_CAPACITY, LINK_CAPACITY);
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(a.getCluster() != null && b.getCluster() != null, "The rings never formed");
                    helper.assertFalse(linked(a) || linked(b), "A bridge linked to one with no beam");
                    helper.assertTrue(BeamCharge.get(a) == LINK_CAPACITY, "An unlinked chamber drew its charge");
                    BeamCharge.fill(b, LINK_CAPACITY, LINK_CAPACITY);
                })
                .thenWaitUntil(() -> helper.assertTrue(linked(a) && linked(b), "The second beam never made the link"))
                .thenSucceed();
    }

    static void spatialPortTakesTheBeam(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 2, 1);
        helper.setBlock(spot, AEBlocks.SPATIAL_IO_PORT.block());
        if (!(helper.getBlockEntity(spot) instanceof SpatialIOPortBlockEntity port)) {
            helper.fail("No spatial IO port");
            return;
        }
        long took = BeamCharge.fill(port, Long.MAX_VALUE, LaserPower.SPATIAL_CHARGE_FE);
        helper.assertTrue(took == LaserPower.SPATIAL_CHARGE_FE, "A port took " + took);
        helper.assertTrue(BeamCharge.fill(port, 1, LaserPower.SPATIAL_CHARGE_FE) == 0, "A full port took more");
        helper.assertTrue(BeamCharge.drain(port, LaserPower.spatialBeamFe(LaserPower.LARGEST_SPATIAL_AE)) == took,
                "The largest transfer did not cost the whole charge");
        helper.succeed();
    }

    /**
     * A real spatial transfer (#1248, {@code SpatialIOPortBeamMixin}): a pylon frame around a gold block, a 2³ cell in
     * the port, the grid fed by a creative cell. With no beam charge a signal moves nothing, though the grid has power
     * to spare; with the charge it carries the gold off, puts the cell out, and drains exactly
     * {@link LaserPower#spatialBeamFe} of AE2's cost from the charge.
     */
    static void spatialTransferRunsOnTheBeam(GameTestHelper helper) {
        helper.setBlock(FRAME, AEBlocks.CREATIVE_ENERGY_CELL.block());
        for (int i = 1; i <= 3; i++) {
            helper.setBlock(FRAME.east(i), AEBlocks.SPATIAL_PYLON.block());
            helper.setBlock(FRAME.above(i), AEBlocks.SPATIAL_PYLON.block());
            helper.setBlock(FRAME.south(i), AEBlocks.SPATIAL_PYLON.block());
        }
        helper.setBlock(INSIDE, Blocks.GOLD_BLOCK);
        helper.setBlock(PORT, AEBlocks.SPATIAL_IO_PORT.block());
        if (!(helper.getBlockEntity(PORT) instanceof SpatialIOPortBlockEntity port)) {
            helper.fail("No spatial IO port");
            return;
        }
        // A new capture needs a registered port owner with a floor in Cyberspace (#2375).
        var server = helper.getLevel().getServer();
        UUID owner = UUID.fromString("f38abe45-bcff-45cd-97b5-40030404ea2a");
        CyberData.get(server).anchorOnce(owner, new BlockPos(128, 1, 128));
        port.getMainNode().setOwningPlayerId(IPlayerRegistry.getMapping(server).getPlayerId(owner));
        port.getInternalInventory().insertItem(0, AEItems.SPATIAL_CELL2.stack(), false);
        long[] cost = new long[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(region(port) != null, "The pylon frame never made a region"))
                .thenExecute(() -> {
                    cost[0] = LaserPower.spatialBeamFe(region(port).requiredPower());
                    helper.assertTrue(cost[0] > 0 && cost[0] <= LaserPower.SPATIAL_CHARGE_FE,
                            "A 2-block transfer costs " + cost[0] + " FE of beam");
                    helper.setBlock(PORT_SIGNAL, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.GOLD_BLOCK, INSIDE);
                    helper.assertTrue(AEItems.SPATIAL_CELL2.is(port.getInternalInventory().getStackInSlot(0)),
                            "A port with no beam charge moved the region on grid power");
                    helper.setBlock(PORT_SIGNAL, Blocks.AIR);
                    BeamCharge.fill(port, LaserPower.SPATIAL_CHARGE_FE, LaserPower.SPATIAL_CHARGE_FE);
                })
                .thenIdle(2)
                .thenExecute(() -> helper.setBlock(PORT_SIGNAL, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(AEItems.SPATIAL_CELL2.is(port.getInternalInventory().getStackInSlot(1)),
                        "The charged port never made the transfer"))
                .thenExecute(() -> {
                    helper.assertBlockNotPresent(Blocks.GOLD_BLOCK, INSIDE);
                    long took = LaserPower.SPATIAL_CHARGE_FE - BeamCharge.get(port);
                    helper.assertTrue(took == cost[0], "The transfer took " + took + " FE of beam, not " + cost[0]);
                })
                .thenSucceed();
    }

    /** The port's grid's spatial region once the grid is up and the frame valid; null before. */
    @Nullable
    private static ISpatialService region(SpatialIOPortBlockEntity port) {
        IGrid grid = port.getMainNode().getGrid();
        if (grid == null || !port.getMainNode().isActive()) return null;
        ISpatialService spatial = grid.getSpatialService();
        return spatial.hasRegion() && spatial.isValidRegion() ? spatial : null;
    }
}
