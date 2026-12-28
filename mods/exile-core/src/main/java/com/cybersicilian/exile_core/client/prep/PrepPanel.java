package com.cybersicilian.exile_core.client.prep;

import static com.cybersicilian.exile_core.client.prep.LoadPanel.BIG;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.DIM;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.FAINT;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.GROUND;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.PAD;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.PAPER;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.THIN;

import com.cybersicilian.exile_core.world.prep.PrepLog;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_core.world.prep.WorldPrep.Row;
import com.cybersicilian.exile_core.world.prep.WorldPrep.Snapshot;
import com.cybersicilian.exile_core.world.prep.WorldPrep.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

/**
 * The loading screen while a world is made, in the manner of Terraria's world generation (Ian, 2026-12-01), in place of
 * vanilla's chunk square and its percentage (which counts only the spawn area, so it sat at 0% through minutes of work
 * before it): the step under way in large type, a wide bar for the whole wait with its percentage, a thin bar under it
 * for the step itself, the step's count and time left, and in small type the step's place in the list, the mod at work
 * and the server's latest line. Draws only while {@link WorldPrep} has a prep to show; otherwise the vanilla screen
 * stands. Its look ({@link LoadPanel}) is shared with the terrain screen that follows ({@link TerrainPanel}).
 */
public final class PrepPanel {
    private PrepPanel() {
    }

    /** True when there's a prep to draw (and so vanilla's square and percentage should stay hidden). */
    public static boolean showing() {
        Snapshot s = WorldPrep.snapshot();
        return s.running() || s.finished() && Minecraft.getInstance().getSingleplayerServer() != null;
    }

    public static void render(GuiGraphics g, Font font, int width, int height) {
        Snapshot s = WorldPrep.snapshot();
        Row head = s.headline();
        int w = LoadPanel.width(width);
        int x = (width - w) / 2;
        String atWork = s.running() ? ModAtWork.of(serverThread()) : null;
        String line = PrepLog.last();
        Component title = head != null ? head.label()
                : Component.literal(s.finished() ? "Entering the world" : "Making the world");
        float scale = LoadPanel.titleScale(font, title, w);
        int titleH = LoadPanel.titleHeight(scale);
        int h = PAD + titleH + 8 + BIG + 3 + THIN + 6 + 9 + 8 + 9 + (atWork != null ? 11 : 0) + (line != null ? 11 : 0)
                + PAD - 2;
        int y = LoadPanel.top(height, h);
        LoadPanel.frame(g, x, y, w, h);
        LoadingDiscoveries.draw(g, font, x, w, y + h, height, false);
        int cy = y + PAD;

        LoadPanel.title(g, font, title, x, cy, w, scale);
        cy += titleH + 8;

        int fill = LoadPanel.bar(g, x, cy, w, BIG, s.fraction(), false);
        percentInBar(g, font, Math.round(s.fraction() * 100) + "%", x, cy, w, x + 1 + fill);
        cy += BIG + 3;
        double step = head != null ? head.fraction() : s.finished() ? 1 : 0;
        LoadPanel.bar(g, x, cy, w, THIN, step, head != null && !head.counted());
        cy += THIN + 6;

        String detail = head == null ? "" : headDetail(head, s.headlineSecondsLeft());
        g.drawCenteredString(font, font.plainSubstrByWidth(detail, w), x + w / 2, cy, DIM);
        cy += 9 + 8;
        g.drawCenteredString(font, footer(s, head), x + w / 2, cy, FAINT);
        cy += 9;
        if (atWork != null) {
            cy += 2;
            g.drawCenteredString(font, "Working in " + atWork, x + w / 2, cy, FAINT);
            cy += 9;
        }
        if (line != null) {
            cy += 2;
            String fit = font.width(line) > w ? font.plainSubstrByWidth(line, w - font.width("…")) + "…" : line;
            g.drawString(font, fit, x + (w - font.width(fit)) / 2, cy, FAINT, false);
        }
    }

    /** "Step 4 of 7  ·  1:23": the step's place among the steps this world takes, and the wait so far. */
    private static String footer(Snapshot s, @Nullable Row head) {
        List<Row> steps = new ArrayList<>();
        for (Row r : s.rows()) {
            if (r.state() != State.SKIPPED) {
                steps.add(r);
            }
        }
        int at = -1;
        for (int i = 0; head != null && i < steps.size(); i++) {
            if (steps.get(i).id().equals(head.id())) {
                at = i + 1;
            }
        }
        String clock = LoadPanel.clock(s.millis());
        return at > 0 ? "Step " + at + " of " + steps.size() + "  ·  " + clock : clock;
    }

    private static String headDetail(Row head, double secondsLeft) {
        List<String> parts = new ArrayList<>();
        if (head.detail() != null) {
            parts.add(head.detail().getString());
        }
        if (head.counted()) {
            if (head.tally()) {
                parts.add(String.format(Locale.ROOT, "%,d / %,d", head.done(), head.total()));
            }
            if (secondsLeft >= 0) {
                parts.add("about " + duration(secondsLeft) + " left");
            }
        } else if (head.detail() == null) {
            parts.add(seconds(head.millis()));
        }
        return String.join("  ·  ", parts);
    }

    /** The percentage centred in the big bar: dark over the brass fill, light over the empty ground. */
    private static void percentInBar(GuiGraphics g, Font font, String pct, int x, int y, int w, int split) {
        int tx = x + (w - font.width(pct)) / 2;
        int ty = y + (BIG - 7) / 2;
        g.enableScissor(x, y, split, y + BIG);
        g.drawString(font, pct, tx, ty, GROUND, false);
        g.disableScissor();
        g.enableScissor(split, y, x + w, y + BIG);
        g.drawString(font, pct, tx, ty, PAPER, false);
        g.disableScissor();
    }

    private static @Nullable Thread serverThread() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : server.getRunningThread();
    }

    private static String seconds(long millis) {
        return millis < 10_000 ? String.format(Locale.ROOT, "%.1f s", millis / 1000.0) : duration(millis / 1000.0);
    }

    private static String duration(double seconds) {
        long s = Math.round(seconds);
        return s < 60 ? s + " s" : String.format(Locale.ROOT, "%d min %02d s", s / 60, s % 60);
    }
}
