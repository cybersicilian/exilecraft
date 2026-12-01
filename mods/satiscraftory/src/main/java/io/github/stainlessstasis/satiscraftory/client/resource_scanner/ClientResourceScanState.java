package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.registry.SCSounds;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The last resource scan on this client (#1271): its richness map, drawn on the scanner's tube (ScannerDeviceScreen),
 * and the rich chunks blipped on the bearing bar.
 */
public final class ClientResourceScanState {
    public static final int RESULT_LIFETIME_TICKS = 20 * 120; // how long results stay visible before the bar stops showing them
    public static final double PING_SPEED_BLOCKS_PER_TICK = 300d / 20d;
    private static final int MAX_MARKERS = 24;

    private static volatile @Nullable ResourceScanResultPacket scan = null;
    private static volatile int[] counts = new int[0];
    private static volatile List<BlockPos> markers = List.of();
    private static volatile long receivedAtTick = -1;
    private static volatile long receivedAtMillis = -1;
    private static volatile double originX = 0;
    private static volatile double originZ = 0;

    private ClientResourceScanState() {}

    public static void setResults(ResourceScanResultPacket packet) {
        scan = packet;
        counts = packet.counts().stream().mapToInt(Integer::intValue).toArray();
        int side = 2 * packet.radius() + 1;
        markers = RichnessMap.richCells(counts, MAX_MARKERS).stream()
                .map(i -> new BlockPos(
                        SectionPos.sectionToBlockCoord(packet.originChunkX() - packet.radius() + i % side, 8), 0,
                        SectionPos.sectionToBlockCoord(packet.originChunkZ() - packet.radius() + i / side, 8)))
                .toList();

        ClientLevel level = Minecraft.getInstance().level;
        receivedAtTick = level != null ? level.getGameTime() : 0;
        receivedAtMillis = System.currentTimeMillis();

        LocalPlayer player = Minecraft.getInstance().player;
        originX = player != null ? player.getX() : 0;
        originZ = player != null ? player.getZ() : 0;
        if (player != null) {
            ScanEffectRenderer.INSTANCE.ping(player.position());
        }

        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SCSounds.RESOURCE_SCANNER_SCAN.value(), 1f));
    }

    public static void clear() {
        scan = null;
        counts = new int[0];
        markers = List.of();
        receivedAtTick = -1;
    }

    public static @Nullable ResourceScanResultPacket getScan() {
        return scan;
    }

    /** The scan's counts as ints, row by row from the north-west (RichnessMap.UNKNOWN for unloaded chunks). */
    public static int[] getCounts() {
        return counts;
    }

    /** The rich chunks' centres, richest first. */
    public static List<BlockPos> getMarkers() {
        return markers;
    }

    /** Wall-clock time the last scan came in: the tube's sweep ring and the device's sweep lamp. */
    public static long getReceivedAtMillis() {
        return receivedAtMillis;
    }

    public static long getReceivedAtTick() {
        return receivedAtTick;
    }

    public static boolean isActive() {
        if (scan == null) return false;
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        return level.getGameTime() - receivedAtTick <= RESULT_LIFETIME_TICKS;
    }

    public static double getPingDelayTicks(BlockPos pos) {
        double dx = (pos.getX() + 0.5) - originX;
        double dz = (pos.getZ() + 0.5) - originZ;
        return Math.sqrt(dx * dx + dz * dz) / PING_SPEED_BLOCKS_PER_TICK + 15;
    }
}
