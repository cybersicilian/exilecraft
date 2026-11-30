package com.jamming_dino.jd_resource_nodes.gametest;

import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import com.jamming_dino.jd_resource_nodes.block.ResourceNodeBlock;
import com.jamming_dino.jd_resource_nodes.block.entity.ResourceNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Friendsgiving fork (FORK.md, change 5): a node slows with every harvest, then is spent and stays spent; a powered
 * node pressurizer holds a node at its base rate and revives a spent one.
 */
@GameTestHolder(ResourceNodes.MODID)
@PrefixGameTestTemplate(false)
public final class NodeStrainGameTest {
    private static final BlockPos NODE = new BlockPos(1, 1, 1);
    private static final BlockPos PRESSURIZER = NODE.above();

    private NodeStrainGameTest() {}

    @GameTest(template = "empty")
    public static void aNodeSlowsThenIsSpent(GameTestHelper helper) {
        ResourceNodeBlockEntity node = placeNode(helper, "node_iron_impure");
        int base = ResourceNodesConfig.getRegenerateTicks();
        int reserve = ResourceNodesConfig.strain().reserve(node.purity());

        harvest(helper);
        if (node.getTimer() != base) helper.fail("A fresh node should refill in " + base + " ticks, not " + node.getTimer());
        helper.assertBlockProperty(NODE, ResourceNodeBlock.REGENERATING, true);

        int previous = node.getTimer();
        for (int i = 1; i < reserve - 1; i++) {
            harvest(helper);
            if (node.getTimer() <= previous) helper.fail("Harvest " + (i + 1) + " should refill slower than " + previous + ", got " + node.getTimer());
            previous = node.getTimer();
        }
        if (node.isSpent()) helper.fail("The node is spent one harvest early");
        harvest(helper);
        if (!node.isSpent() || node.getTimer() != 0) helper.fail("After " + reserve + " harvests the node should be spent with no refill timer");

        helper.runAfterDelay(40, () -> {
            helper.assertBlockProperty(NODE, ResourceNodeBlock.REGENERATING, true);
            if (node.getTimer() != 0 || !node.isSpent()) helper.fail("A spent node must never start refilling");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPoweredPressurizerHoldsANodeAtItsBaseRate(GameTestHelper helper) {
        ResourceNodeBlockEntity node = placeNode(helper, "node_iron_pure");
        helper.setBlock(PRESSURIZER, ResourceNodes.NODE_PRESSURIZER.get());
        int base = ResourceNodesConfig.getRegenerateTicks();
        int rated = ResourceNodesConfig.strain().rules().ratedDrawFe();
        helper.onEachTick(() -> energy(helper).receiveEnergy(rated, false));

        helper.startSequence()
                .thenExecute(() -> {
                    harvest(helper);
                    if (node.getTimer() != base) helper.fail("A fresh node should refill in " + base + " ticks");
                })
                .thenWaitUntil(() -> {
                    helper.assertBlockProperty(NODE, ResourceNodeBlock.REGENERATING, false);
                    if (node.getStrain() > 0) helper.fail("Strain left: " + node.getStrain());
                })
                .thenExecute(() -> {
                    harvest(helper);
                    if (node.getTimer() != base) helper.fail("A pressurized node should still refill in " + base + " ticks, got " + node.getTimer());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void aPoweredPressurizerRevivesASpentNode(GameTestHelper helper) {
        ResourceNodeBlockEntity node = placeNode(helper, "node_iron_impure");
        int reserve = ResourceNodesConfig.strain().reserve(node.purity());
        for (int i = 0; i < reserve; i++) harvest(helper);
        if (!node.isSpent()) helper.fail("The node should be spent");

        helper.setBlock(PRESSURIZER, ResourceNodes.NODE_PRESSURIZER.get());
        energy(helper).receiveEnergy(ResourceNodesConfig.strain().rules().ratedDrawFe() * 4, false);
        helper.succeedWhen(() -> {
            if (node.isSpent()) helper.fail("Still spent at strain " + node.getStrain());
            if (node.getTimer() <= 0) helper.fail("A revived node should be refilling");
        });
    }

    @GameTest(template = "empty")
    public static void anyRoadCanReviveASpentNodeThroughTheApi(GameTestHelper helper) {
        ResourceNodeBlockEntity node = placeNode(helper, "node_iron_normal");
        BlockPos at = helper.absolutePos(NODE);
        int reserve = NodeStrainAccess.reserve(helper.getLevel(), at);
        for (int i = 0; i < reserve; i++) harvest(helper);
        if (!NodeStrainAccess.isSpent(helper.getLevel(), at)) helper.fail("The node should be spent");
        // A ritual, a fertilizer or a contraption delivers relief in harvests, with no pressurizer and no power.
        double taken = NodeStrainAccess.relieve(helper.getLevel(), at, 2.5);
        if (Math.abs(taken - 2.5) > 1e-9) helper.fail("The API should report the relief it applied, got " + taken);
        if (NodeStrainAccess.relieve(helper.getLevel(), at.above(), 5) != 0) helper.fail("Relief on a non-node applies nothing");
        helper.succeedWhen(() -> {
            if (node.isSpent()) helper.fail("Still spent at strain " + node.getStrain());
            if (node.getTimer() <= 0) helper.fail("A revived node should be refilling");
        });
    }

    private static ResourceNodeBlockEntity placeNode(GameTestHelper helper, String id) {
        helper.setBlock(NODE, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ResourceNodes.MODID, id)));
        if (!(helper.getBlockEntity(NODE) instanceof ResourceNodeBlockEntity node)) {
            throw new IllegalStateException(id + " has no node block entity");
        }
        return node;
    }

    private static void harvest(GameTestHelper helper) {
        ResourceNodeBlock block = (ResourceNodeBlock) helper.getBlockState(NODE).getBlock();
        block.deplete(helper.getLevel(), helper.absolutePos(NODE), helper.getBlockState(NODE));
    }

    private static IEnergyStorage energy(GameTestHelper helper) {
        IEnergyStorage storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(PRESSURIZER), null);
        if (storage == null) throw new IllegalStateException("The pressurizer exposes no FE capability");
        return storage;
    }
}
