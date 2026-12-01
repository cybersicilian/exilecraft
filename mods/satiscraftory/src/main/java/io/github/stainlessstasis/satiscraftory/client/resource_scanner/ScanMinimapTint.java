package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import net.neoforged.fml.InterModComms;

/**
 * The scanner's map filter on Exile Wilderness's minimap (#1329): while a scan's result lasts, each scanned chunk is
 * tinted by richness (amber for the scan's richest, faint for none, nothing where the scan could not read), aligned
 * with the atlas's maps. Offered over IMC with JDK types only, so Satiscraftory never compiles against Wilderness;
 * without it (or without an atlas carried) the scanner's own corner map draws instead ({@link #minimapShown}).
 */
public final class ScanMinimapTint {
    private static final String WILDERNESS = "exile_wilderness";
    /** Over the atlas's maps: light enough that the land still reads underneath. */
    private static final int NONE_ALPHA = 0x40;
    private static final int ORE_ALPHA = 0xA0;

    private static volatile BooleanSupplier minimapShown = () -> false;
    private static int[] maxOf = new int[0];
    private static int max;

    private ScanMinimapTint() {}

    /** Called from InterModEnqueueEvent on the client. */
    public static void enqueue() {
        InterModComms.sendTo(WILDERNESS, "minimap_tint", () -> (IntBinaryOperator) ScanMinimapTint::tint);
        InterModComms.sendTo(WILDERNESS, "minimap_shown",
                () -> (Consumer<BooleanSupplier>) shown -> minimapShown = shown);
    }

    /** Whether Wilderness's minimap drew last frame, so the scanner's own map can step aside. */
    static boolean minimapShown() {
        return minimapShown.getAsBoolean();
    }

    static int tint(int chunkX, int chunkZ) {
        ResourceScanResultPacket scan = ClientResourceScanState.getScan();
        int[] counts = ClientResourceScanState.getCounts();
        if (scan == null || counts.length == 0 || !ClientResourceScanState.isActive()) return 0;
        int side = 2 * scan.radius() + 1;
        int ix = chunkX - (scan.originChunkX() - scan.radius());
        int iz = chunkZ - (scan.originChunkZ() - scan.radius());
        if (ix < 0 || iz < 0 || ix >= side || iz >= side || iz * side + ix >= counts.length) return 0;
        int shade = RichnessMap.shade(counts[iz * side + ix], maxOf(counts));
        if (shade == RichnessMap.UNKNOWN) return 0;
        int alpha = shade == 0 ? NONE_ALPHA : ORE_ALPHA;
        return (alpha << 24) | (ResourceScanMap.color(shade) & 0x00FFFFFF);
    }

    /** The scan's richest count, worked out once per result (asked for every chunk in view, every frame). */
    private static int maxOf(int[] counts) {
        if (counts != maxOf) {
            max = Arrays.stream(counts).max().orElse(0);
            maxOf = counts;
        }
        return max;
    }
}
