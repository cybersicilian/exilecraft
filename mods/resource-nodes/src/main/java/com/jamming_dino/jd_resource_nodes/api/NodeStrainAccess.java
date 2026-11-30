package com.jamming_dino.jd_resource_nodes.api;

import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.block.entity.ResourceNodeBlockEntity;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The open way to read and remediate a node's strain, for any system (Ian, 2026-11-30: "solutions to problems
 * shouldn't be specific, but allow creativity"). A magic ritual, a fertilizer, a Create contraption or a machine calls
 * {@link #relieve} with relief in harvests of strain; the node pressurizer is only the first caller, turning FE into
 * relief with {@link NodeStrain#reliefFromPower}. Gates belong to the caller (the pressurizer's Act 7 recipe and
 * skill), never to this API. Server side only; on the client every read is empty. Friendsgiving fork (FORK.md, change 3).
 */
public final class NodeStrainAccess {
    private NodeStrainAccess() {}

    /** Whether the block at {@code pos} is a resource node (ready, refilling or spent). */
    public static boolean isNode(Level level, BlockPos pos) {
        return node(level, pos) != null;
    }

    /** The node's strain in harvests, or empty when there is no node there. */
    public static OptionalDouble strain(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? OptionalDouble.empty() : OptionalDouble.of(node.getStrain());
    }

    /** Harvests the node holds from fresh (its purity's reserve), or 0 when there is no node there. */
    public static int reserve(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? 0 : ResourceNodesConfig.strain().reserve(node.purity());
    }

    /** Whether the node is spent (stays its base block until relief takes strain below its reserve). */
    public static boolean isSpent(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node != null && node.isSpent();
    }

    /**
     * Takes up to {@code relief} harvests of strain off the node at {@code pos}. Returns the strain actually removed
     * (0 when there is no node, no strain, or the relief is not positive), so a caller can charge only for what it did.
     */
    public static double relieve(Level level, BlockPos pos, double relief) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? 0 : node.relieve(relief);
    }

    /** The strain rule and its numbers, for callers that price their own relief. */
    public static NodeStrain rule() {
        return ResourceNodesConfig.strain();
    }

    private static ResourceNodeBlockEntity node(Level level, BlockPos pos) {
        if (level == null || level.isClientSide || !level.isLoaded(pos)) return null;
        return level.getBlockEntity(pos) instanceof ResourceNodeBlockEntity node ? node : null;
    }
}
