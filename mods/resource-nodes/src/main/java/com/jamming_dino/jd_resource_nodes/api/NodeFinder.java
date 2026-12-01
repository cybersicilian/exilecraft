package com.jamming_dino.jd_resource_nodes.api;

import com.jamming_dino.jd_resource_nodes.ResourceNodeData;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.strain.Purity;
import com.jamming_dino.jd_resource_nodes.world.NodeIndex;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Finding nodes, for a scanner, a command or a map: the kinds of node there are, and the nearest known nodes of a kind.
 * "Known" means in the level's node index: every node whose chunk has loaded at least once, kept while it is
 * unloaded. No chunk is loaded or scanned. Friendsgiving fork (FORK.md, change 9).
 */
public final class NodeFinder {
    private NodeFinder() {}

    /** A kind of node: its category name ({@code iron}, {@code tin}), what it yields (the key), and an icon. */
    public record Kind(String name, ResourceLocation item, ItemStack icon) {}

    /** A known node: where it is, what it yields and its purity. */
    public record Found(BlockPos pos, ResourceLocation item, Purity purity) {}

    /** Every kind with at least one node enabled in the config, one per yield, in registration order. Either side. */
    public static List<Kind> kinds() {
        Map<ResourceLocation, Kind> kinds = new LinkedHashMap<>();
        for (ResourceNodeData data : ResourceNodeData.getAllCategories()) {
            boolean enabled = false;
            for (Block node : data.getNodes()) {
                enabled |= ResourceNodesConfig.isNodeGloballyEnabled(BuiltInRegistries.BLOCK.getKey(node).toString());
            }
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(data.getOutputItem());
            if (enabled) kinds.putIfAbsent(item, new Kind(data.getCategory(), item, data.getDisplayStack().copy()));
        }
        return List.copyOf(kinds.values());
    }

    public static Optional<Kind> byItem(ResourceLocation item) {
        return kinds().stream().filter(k -> k.item().equals(item)).findFirst();
    }

    public static Optional<Kind> byName(String name) {
        return kinds().stream().filter(k -> k.name().equals(name)).findFirst();
    }

    /**
     * The known nodes yielding {@code item} (any, when null) within {@code range} blocks of {@code from} (any distance
     * when {@code range <= 0}), nearest first, at most {@code max}. An entry whose chunk is loaded but holds no node any
     * more is dropped from the index on the way.
     */
    public static List<Found> nearest(ServerLevel level, BlockPos from, int range, ResourceLocation item, int max) {
        NodeIndex index = NodeIndex.get(level);
        double rangeSqr = range <= 0 ? Double.MAX_VALUE : (double) range * range;
        List<Found> found = new ArrayList<>();
        LongArrayList stale = new LongArrayList();
        for (Long2ObjectMap.Entry<NodeIndex.Entry> e : index.entries().long2ObjectEntrySet()) {
            NodeIndex.Entry entry = e.getValue();
            if (item != null && !item.equals(entry.item())) continue;
            BlockPos pos = BlockPos.of(e.getLongKey());
            if (pos.distSqr(from) > rangeSqr) continue;
            if (level.isLoaded(pos) && !NodeStrainAccess.isNode(level, pos)) {
                stale.add(e.getLongKey());
                continue;
            }
            found.add(new Found(pos, entry.item(), entry.purity()));
        }
        for (int i = 0; i < stale.size(); i++) index.remove(BlockPos.of(stale.getLong(i)));
        found.sort(Comparator.comparingDouble(f -> f.pos().distSqr(from)));
        return found.size() > max ? List.copyOf(found.subList(0, max)) : found;
    }
}
