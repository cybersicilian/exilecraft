package io.github.stainlessstasis.satiscraftory.item;

import io.github.stainlessstasis.manifold.util.Cues;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.GroundScan;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import io.github.stainlessstasis.satiscraftory.SatiscraftoryConfig;
import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.resource_scan.OreKinds;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import io.github.stainlessstasis.satiscraftory.resource_scan.ScanReading;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The resource scanner (#1271). It reads the real ground: for the kind of ore picked on its radial, it counts that
 * ore in every loaded chunk within range, from each section's palette (nothing is loaded, nothing walked block by
 * block), and sends the counts as a map filter: the HUD draws them top-down, north up, and marks the chunks that
 * stand out from the country round them (a deposit under its surface tell) on its bearing bar. Until the player can
 * read richness ({@link ScanReading}, #2370) it reports presence only: every chunk with the kind alike, none marked.
 */
public class ResourceScannerItem extends Item {
    /** Chunks each way the map can cover, whatever the configured range: 33 by 33 at most. */
    public static final int MAX_RADIUS_CHUNKS = 16;

    public ResourceScannerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void performScan(ServerPlayer player, ServerLevel level, OreKinds.Kind kind) {
        int radius = Math.max(1, Math.min(MAX_RADIUS_CHUNKS, SatiscraftoryConfig.RESOURCE_SCANNER_RANGE.get() >> 4));
        int originX = SectionPos.blockToSectionCoord(player.getBlockX());
        int originZ = SectionPos.blockToSectionCoord(player.getBlockZ());
        List<Integer> counts = new ArrayList<>((2 * radius + 1) * (2 * radius + 1));
        boolean any = false;
        boolean richness = ScanReading.readsRichness(player);
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(originX + dx, originZ + dz);
                int count = chunk == null ? RichnessMap.UNKNOWN : OreKinds.countInChunk(chunk, kind.name());
                any |= count > 0;
                counts.add(richness ? count : RichnessMap.presence(count));
            }
        }
        if (!any) Cues.no(player); // none in range: the knock in the hands, and a dark grid on the screen
        int localOre = richness ? GroundScan.preview(level, player.blockPosition(), kind.name()) : OreRichness.PRESENCE_ONLY;
        PacketDistributor.sendToPlayer(player, new ResourceScanResultPacket(
                kind.name(), originX, originZ, radius, counts, localOre));
    }
}
