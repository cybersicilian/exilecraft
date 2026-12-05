package com.cybersicilian.exile_wilderness.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/**
 * Per-chunk tints other mods lay over the minimap (#1329), offered over IMC so neither side compiles against the other.
 * Only JDK types cross:
 * <ul>
 *   <li>{@code "minimap_tint"}: a supplier of an {@link IntBinaryOperator}, (chunk x, chunk z) to an ARGB colour, 0 for
 *   none. It is asked once per chunk in view each frame the minimap draws, in world chunk coordinates, north up.</li>
 *   <li>{@code "minimap_shown"}: a supplier of a {@code Consumer<BooleanSupplier>}; it is handed a supplier that says
 *   whether the minimap drew last frame (an atlas is carried and the HUD is on), so a mod can keep a map of its own
 *   for when the minimap is not there.</li>
 * </ul>
 * Satiscraftory's resource scanner uses both (its richness filter). The atlas screen draws them too, with Exile Core's
 * {@code MapLayers} ({@link AtlasLayers}, #2105).
 */
public final class MinimapTints {
    private static final List<IntBinaryOperator> TINTS = new CopyOnWriteArrayList<>();
    private static volatile boolean shown;

    private MinimapTints() {
    }

    @SuppressWarnings("unchecked")
    static void onImc(InterModProcessEvent event) {
        event.getIMCStream("minimap_tint"::equals).forEach(msg -> {
            if (msg.messageSupplier().get() instanceof IntBinaryOperator tint) TINTS.add(tint);
        });
        event.getIMCStream("minimap_shown"::equals).forEach(msg -> {
            if (msg.messageSupplier().get() instanceof Consumer<?> c) ((Consumer<BooleanSupplier>) c).accept(() -> shown);
        });
    }

    static void shown(boolean drawn) {
        shown = drawn;
    }

    /**
     * Fills each chunk in view with every layer's tint. {@code x0, y0} is the square's corner, {@code size} its side
     * in pixels, {@code (px, pz)} the world point at its centre and {@code perBlock} pixels per block.
     */
    static void draw(GuiGraphics g, int x0, int y0, int size, double px, double pz, float perBlock) {
        if (TINTS.isEmpty()) return;
        double half = size / 2.0 / perBlock;
        int cx0 = (int) Math.floor((px - half) / 16), cx1 = (int) Math.floor((px + half) / 16);
        int cz0 = (int) Math.floor((pz - half) / 16), cz1 = (int) Math.floor((pz + half) / 16);
        double midX = x0 + size / 2.0, midY = y0 + size / 2.0;
        for (IntBinaryOperator tint : TINTS) {
            for (int cz = cz0; cz <= cz1; cz++) {
                int top = (int) Math.round(midY + (cz * 16 - pz) * perBlock);
                int bottom = (int) Math.round(midY + (cz * 16 + 16 - pz) * perBlock);
                for (int cx = cx0; cx <= cx1; cx++) {
                    int argb = tint.applyAsInt(cx, cz);
                    if ((argb >>> 24) == 0) continue;
                    int left = (int) Math.round(midX + (cx * 16 - px) * perBlock);
                    int right = (int) Math.round(midX + (cx * 16 + 16 - px) * perBlock);
                    g.fill(left, top, right, bottom, argb);
                }
            }
        }
    }
}
