package com.jamming_dino.jd_resource_nodes.gametest;

import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.jamming_dino.jd_resource_nodes.api.NodeFinder;
import com.jamming_dino.jd_resource_nodes.block.ResourceNodeBlock;
import com.jamming_dino.jd_resource_nodes.strain.Purity;
import com.jamming_dino.jd_resource_nodes.world.OreNodeFeature;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Friendsgiving fork (FORK.md, changes 7 and 9): the ore-node feature turns a listed ore into its node, and a loaded
 * node is in the node index until it leaves the world. Written 2026-11-30, not yet run (no game runs that day).
 */
@GameTestHolder(ResourceNodes.MODID)
@PrefixGameTestTemplate(false)
public final class NodePlacementGameTest {
    private static final BlockPos ORE = new BlockPos(1, 1, 1);
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");

    private NodePlacementGameTest() {}

    @GameTest(template = "empty")
    public static void theOreNodeFeatureTurnsAListedOreIntoItsNode(GameTestHelper helper) {
        helper.setBlock(ORE, Blocks.LAPIS_ORE);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(ORE);
        var config = new OreNodeFeature.Config(HolderSet.direct(Blocks.LAPIS_ORE.builtInRegistryHolder()));
        if (!ResourceNodes.ORE_NODE.get().place(config, level, level.getChunkSource().getGenerator(), level.getRandom(), at)) {
            helper.fail("The feature placed nothing, with a lapis ore in its chunk");
        }
        if (!(level.getBlockState(at).getBlock() instanceof ResourceNodeBlock node) || node.getOriginalOre() != Blocks.LAPIS_ORE) {
            helper.fail("The lapis ore should be a lapis node, not " + level.getBlockState(at));
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLoadedNodeIsFoundUntilItLeavesTheWorld(GameTestHelper helper) {
        helper.setBlock(ORE, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ResourceNodes.MODID, "node_iron_normal")));
        BlockPos at = helper.absolutePos(ORE);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    List<NodeFinder.Found> found = NodeFinder.nearest(helper.getLevel(), at, 8, RAW_IRON, 1);
                    if (found.isEmpty() || !found.get(0).pos().equals(at) || found.get(0).purity() != Purity.NORMAL) {
                        helper.fail("The node should be the nearest known normal iron node, got " + found);
                    }
                })
                .thenExecute(() -> helper.setBlock(ORE, Blocks.AIR))
                .thenExecute(() -> {
                    if (NodeFinder.nearest(helper.getLevel(), at, 8, RAW_IRON, 1).stream().anyMatch(f -> f.pos().equals(at))) {
                        helper.fail("A node broken for good should leave the index");
                    }
                })
                .thenSucceed();
    }
}
