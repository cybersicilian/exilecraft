package com.cybersicilian.exile_core.compat.ae2;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.blockentity.spatial.SpatialIOPortBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.cluster.implementations.QuantumCluster;
import com.cybersicilian.exile.rules.units.LaserPower;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/** The bodies of {@link Ae2BeamGameTest}; only loaded when AE2 is. Charges are set directly: no Oritech in Core's run. */
final class Ae2BeamChecks {
    private static final long LINK_CAPACITY = LaserPower.buffer(LaserPower.QUANTUM_LINK_FE_PER_TICK);
    /** Twenty ticks of link: enough to see it form, short enough to see it drop. */
    private static final long SHORT_CHARGE = 20L * LaserPower.QUANTUM_LINK_FE_PER_TICK;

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
}
