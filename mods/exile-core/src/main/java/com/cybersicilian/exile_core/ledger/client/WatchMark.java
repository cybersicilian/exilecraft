package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.hints.client.HowToKey;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The Ledger's "▶ Watch it done" line (#2631), for any page that names something with a Ponder scene: a process, a
 * skill ({@code skill_<id>}), a room kind ({@code room_<id>}) or a formed frame ({@code frame_<group>}). Written in red
 * ink as the Processes page first did, so every page reads the same; a click plays the scene inside the Ledger.
 */
record WatchMark(LedgerFilm.Request request) implements Runnable {
    @Override
    public void run() {
        if (Minecraft.getInstance().screen instanceof LedgerScreen ledger) ledger.watch(request);
    }

    /** Draws the mark at x, y when {@code scene} exists; returns the y below it (y unchanged when there is none). */
    static int draw(LedgerCtx c, String scene, int x, int y) {
        if (!HowToKey.hasScene(scene)) return y;
        String label = "▶ " + tr("processes.watch").getString();
        c.g().drawString(c.font(), label, x, y, RED_INK, false);
        c.hot().add(x, y - 1, c.font().width(label), 10, new WatchMark(LedgerFilm.Request.process(scene)),
                List.<Component>of(tr("processes.watch"), tr("processes.watch_tip")));
        return y + 12;
    }

    /** Draws only the ▶, for a cell too narrow for words; returns whether it drew. */
    static boolean mark(LedgerCtx c, String scene, int x, int y) {
        if (!HowToKey.hasScene(scene)) return false;
        c.g().drawString(c.font(), "▶", x, y, RED_INK, false);
        c.hot().add(x - 1, y - 1, c.font().width("▶") + 2, 10, new WatchMark(LedgerFilm.Request.process(scene)),
                List.<Component>of(tr("processes.watch"), tr("processes.watch_tip")));
        return true;
    }
}
