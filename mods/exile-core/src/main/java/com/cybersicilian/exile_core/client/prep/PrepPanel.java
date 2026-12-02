package com.cybersicilian.exile_core.client.prep;

import com.cybersicilian.exile_core.world.prep.PrepLog;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_core.world.prep.WorldPrep.Row;
import com.cybersicilian.exile_core.world.prep.WorldPrep.Snapshot;
import com.cybersicilian.exile_core.world.prep.WorldPrep.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

/**
 * The loading screen's account of making a world, in place of vanilla's chunk square and its percentage (which only
 * counts the spawn area, so it sat at 0% through minutes of work before it): one bar for the whole, the stage being
 * waited on with its own count and time left, every stage with its time, the mod at work and the server's latest line.
 * Draws only while {@link WorldPrep} has a prep to show; otherwise the vanilla screen stands.
 */
public final class PrepPanel {
    private static final int PAPER = 0xFFEDE3CF;
    private static final int DIM = 0xFF9C9180;
    private static final int FAINT = 0xFF746B5E;
    private static final int BRASS = 0xFFD9B26A;
    private static final int RIM = 0xFF8A7350;
    private static final int GROUND = 0xFF1E1A14;
    private static final int DONE = 0xFF9BC46E;
    private static final int SHADE = 0xB0100D0A;
    private static final int PAD = 8;
    private static final int ROW = 10;

    private PrepPanel() {
    }

    /** True when there's a prep to draw (and so vanilla's square and percentage should stay hidden). */
    public static boolean showing() {
        Snapshot s = WorldPrep.snapshot();
        return s.running() || s.finished() && Minecraft.getInstance().getSingleplayerServer() != null;
    }

    public static void render(GuiGraphics g, Font font, int width, int height) {
        Snapshot s = WorldPrep.snapshot();
        List<Row> rows = new ArrayList<>();
        for (Row r : s.rows()) {
            if (r.state() != State.SKIPPED) {
                rows.add(r);
            }
        }
        int w = Math.min(300, width - 32);
        int x = (width - w) / 2;
        String atWork = s.running() ? ModAtWork.of(serverThread()) : null;
        String line = PrepLog.last();
        int h = PAD + 9 + 4 + 10 + 6 + 9 + 2 + 9 + 6 + rows.size() * ROW + (atWork != null ? 12 : 0) + (line != null ? 11 : 0) + PAD - 2;
        int y = Math.max(4, (height - h) / 2 - 12);
        g.fill(x - PAD, y, x + w + PAD, y + h, SHADE);
        outline(g, x - PAD, y, w + 2 * PAD, h, RIM);
        int cy = y + PAD;

        String title = (s.finished() ? "Entering the world" : "Making the world") + "  ·  " + clock(s.millis());
        g.drawString(font, title, x, cy, PAPER, false);
        String pct = Math.round(s.fraction() * 100) + "%";
        g.drawString(font, pct, x + w - font.width(pct), cy, BRASS, false);
        cy += 9 + 4;
        bar(g, x, cy, w, 10, s.fraction(), s.headline() != null && !s.headline().counted());
        cy += 10 + 6;

        Row head = s.headline();
        Component headLabel = head != null ? head.label() : Component.literal(s.finished() ? "Ready" : "Starting");
        g.drawCenteredString(font, headLabel, x + w / 2, cy, PAPER);
        cy += 9 + 2;
        String detail = head == null ? "" : headDetail(head, s.headlineSecondsLeft());
        g.drawCenteredString(font, font.plainSubstrByWidth(detail, w), x + w / 2, cy, DIM);
        cy += 9 + 6;

        for (Row r : rows) {
            stageRow(g, font, r, x, cy, w);
            cy += ROW;
        }
        if (atWork != null) {
            cy += 3;
            g.drawCenteredString(font, "Working in " + atWork, x + w / 2, cy, DIM);
            cy += 9;
        }
        if (line != null) {
            cy += 2;
            String fit = font.width(line) > w ? font.plainSubstrByWidth(line, w - font.width("…")) + "…" : line;
            g.drawString(font, fit, x + (w - font.width(fit)) / 2, cy, FAINT, false);
        }
    }

    private static void stageRow(GuiGraphics g, Font font, Row r, int x, int y, int w) {
        String mark;
        int color;
        String right;
        switch (r.state()) {
            case DONE -> { mark = "✔"; color = DONE; right = seconds(r.millis()); }
            case ACTIVE -> { mark = "▶"; color = BRASS; right = r.counted() ? Math.round(r.fraction() * 100) + "%" : seconds(r.millis()); }
            default -> { mark = "·"; color = FAINT; right = ""; }
        }
        int text = r.state() == State.ACTIVE ? PAPER : r.state() == State.DONE ? DIM : FAINT;
        g.drawString(font, mark, x + 2, y, color, false);
        int labelW = w - 14 - font.width(right) - 6;
        g.drawString(font, font.substrByWidth(r.label(), labelW).getString(), x + 14, y, text, false);
        g.drawString(font, right, x + w - font.width(right), y, r.state() == State.ACTIVE ? BRASS : FAINT, false);
    }

    private static String headDetail(Row head, double secondsLeft) {
        List<String> parts = new ArrayList<>();
        if (head.detail() != null) {
            parts.add(head.detail().getString());
        }
        if (head.counted()) {
            parts.add(String.format(Locale.ROOT, "%,d / %,d", head.done(), head.total()));
            parts.add(Math.round(head.fraction() * 100) + "%");
            if (secondsLeft >= 0) {
                parts.add("about " + duration(secondsLeft) + " left");
            }
        } else if (head.detail() == null) {
            parts.add(seconds(head.millis()));
        }
        return String.join("  ·  ", parts);
    }

    /** The bar: brass over dark ground; a light sweeps the fill so the bar reads as alive while uncounted work runs. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, boolean sweep) {
        outline(g, x, y, w, h, RIM);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, GROUND);
        int fill = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fill > 0) {
            g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, BRASS);
            g.fill(x + 1, y + 1, x + 1 + fill, y + 2, 0x40FFFFFF);
        }
        if (sweep) {
            int band = 16;
            int span = Math.max(1, w - 2 + band);
            int at = (int) (Util.getMillis() / 8 % span) - band;
            int a = Math.max(x + 1, x + 1 + at);
            int b = Math.min(x + w - 1, x + 1 + at + band);
            if (b > a) {
                g.fill(a, y + 1, b, y + h - 1, 0x30FFFFFF);
            }
        }
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static @Nullable Thread serverThread() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : server.getRunningThread();
    }

    private static String clock(long millis) {
        long s = millis / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private static String seconds(long millis) {
        return millis < 10_000 ? String.format(Locale.ROOT, "%.1f s", millis / 1000.0) : duration(millis / 1000.0);
    }

    private static String duration(double seconds) {
        long s = Math.round(seconds);
        return s < 60 ? s + " s" : String.format(Locale.ROOT, "%d min %02d s", s / 60, s % 60);
    }
}
