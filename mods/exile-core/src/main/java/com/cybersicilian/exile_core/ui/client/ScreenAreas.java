package com.cybersicilian.exile_core.ui.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;

/**
 * Panels a container screen draws outside its own {@code getGuiLeft}..{@code getXSize} box (Tinkers' tool picker and
 * side chest, say). What we pin beside a window (the purse) asks here so it stands clear of them instead of on top.
 * Other mods' screens get a source from their compat code through {@link #register}; a source answers null for a
 * screen it does not know.
 */
public final class ScreenAreas {
    private static final List<Function<Screen, List<Rect2i>>> SOURCES = new CopyOnWriteArrayList<>();

    private ScreenAreas() {}

    /** Adds a source of extra panels. Client side; call it during client setup. */
    public static void register(Function<Screen, List<Rect2i>> source) { SOURCES.add(source); }

    /**
     * The leftmost screen x of the window and every extra panel that reaches left of it and overlaps the rows
     * {@code top} (inclusive) to {@code bottom} (exclusive); {@code left} when none does.
     */
    public static int left(AbstractContainerScreen<?> s, int left, int top, int bottom) {
        int out = left;
        for (Function<Screen, List<Rect2i>> source : SOURCES) {
            List<Rect2i> areas = source.apply(s);
            if (areas == null) continue;
            for (Rect2i r : areas) {
                if (r.getY() >= bottom || r.getY() + r.getHeight() <= top) continue;
                out = Math.min(out, r.getX());
            }
        }
        return out;
    }
}
