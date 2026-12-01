package io.github.stainlessstasis.satiscraftory.item;

import com.jamming_dino.jd_resource_nodes.api.NodeFinder;
import com.jamming_dino.jd_resource_nodes.strain.Purity;
import io.github.stainlessstasis.manifold.util.MessageUtil;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.SatiscraftoryConfig;
import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.resource_node.ResourceNodePurity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The resource scanner. It finds Resource Nodes' nodes (#1271): a scan target is a kind of node, keyed by what it
 * yields ({@link NodeFinder.Kind#item()}), and a scan lists the nearest known nodes of that kind from Resource Nodes'
 * node index (nodes whose chunks have loaded; nothing is loaded or scanned). Satiscraftory's own node index, which no
 * longer grows (its node worldgen is off, #1141), is not read.
 */
public class ResourceScannerItem extends Item {
    private static final int MAX_RESULTS = 24;

    public ResourceScannerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void performScan(ServerPlayer player, ServerLevel level, NodeFinder.Kind kind) {
        int range = SatiscraftoryConfig.RESOURCE_SCANNER_RANGE.get();
        var results = NodeFinder.nearest(level, player.blockPosition(), range, kind.item(), MAX_RESULTS);

        if (results.isEmpty()) {
            MessageUtil.warnPlayer(player, Satiscraftory.MODID + ".resource_scanner.no_nodes_found", kind.icon().getHoverName());
            return;
        }

        var scannedNodes = results.stream()
                .map(found -> new ResourceScanResultPacket.ScannedNode(found.pos(), purity(found.purity())))
                .toList();
        PacketDistributor.sendToPlayer(player, new ResourceScanResultPacket(kind.item(), scannedNodes));
    }

    /** Resource Nodes' purity as the scanner's HUD shows it (same three names). */
    public static ResourceNodePurity purity(Purity purity) {
        return ResourceNodePurity.valueOf(purity.name());
    }
}
