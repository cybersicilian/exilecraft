package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Holds JEI's start off the join (#3009). JEI starts on the render thread as a world opens, and in this pack that
 * took 70-88 s on 9 Dec: nothing drew, and the creation sheet waited behind it. Its screens are off (the Ledger is the
 * viewer, {@link LedgerJeiPlugin}), so only the Ledger's Craft spreads want what other mods told it, and the Ledger reads
 * its own pages without it ({@code RecipeBook.library} is optional). So the start waits at the hold
 * ({@code StartEventObserverHoldMixin}) until the player explicitly requests external methods. The Ledger draws a note,
 * and the next client tick lets JEI start. Other mods' recipes then join the Ledger ({@code RecipeBook#library}).
 *
 * <p>Holds no JEI types, so the Ledger may ask it whether or not JEI is installed: without JEI nothing waits.
 */
public final class JeiHold {
    /** JEI's start observer, waiting at the hold. */
    public interface Waiting {
        /** Starts JEI as if both its start events had just been seen. */
        void exile$release();
    }

    @Nullable
    private static Waiting waiting;
    private static boolean released, asked;
    private static long heldAt;

    private JeiHold() {}

    /** Client setup. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> reset());
    }

    /** JEI is about to start: true to hold it (it waits for {@link #ask}). */
    public static boolean hold(Waiting w) {
        if (released) return false;
        if (waiting == null) {
            heldAt = System.nanoTime();
            ExileCore.LOGGER.info("JEI's start is held until external methods are requested (#3009)");
        }
        waiting = w;
        return true;
    }

    /** Whether JEI has not been let start in this session (its late start for container screens stays off too). */
    public static boolean held() { return !released; }

    /** Whether JEI waits at the hold: the Ledger shows its note while so. */
    public static boolean waiting() { return waiting != null && !released; }

    /** The Ledger wants other mods' recipes: JEI starts on the next client tick, after this frame has shown. */
    public static void ask() { if (waiting()) asked = true; }

    public static boolean requested() { return asked && waiting(); }

    private static void tick() {
        Waiting w = waiting;
        if (!asked || w == null || released) return;
        released = true;
        waiting = null;
        asked = false;
        long start = System.nanoTime();
        w.exile$release();
        ExileCore.LOGGER.info("JEI started for the Ledger in {} s, {} s after it was held",
                String.format("%.1f", (System.nanoTime() - start) / 1e9), String.format("%.0f", (start - heldAt) / 1e9));
    }

    /** Leaving a world: the next one holds JEI again. */
    private static void reset() {
        released = false;
        asked = false;
        waiting = null;
    }
}
