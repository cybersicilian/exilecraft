package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** A temporary spread within the open Ledger. The reader and its scroll position stay underneath. */
public final class LedgerFilm {
    public interface Source {
        /** Null while a lookup still has work left for a later tick. */
        Clip find(Request request);
    }

    public interface Library extends Source {
        GuideLessons lessons();
    }

    public record Request(String chapter, String process, ResourceLocation station, boolean demonstrationsOnly) {
        static Request demonstration(ResourceLocation item) { return new Request(null, null, item, true); }
        static Request chapter(String key) { return new Request(key, null, null, false); }
        static Request process(String id) { return new Request(null, id, null, false); }
        static Request station(ResourceLocation item) { return new Request(null, null, item, false); }
    }

    public interface Clip {
        String title();
        int position();
        int duration();
        boolean finished();
        void advance();
        void restart();
        void render(GuiGraphics graphics, int width, int height, float partial);
        int number();
        int count();
        void change(int delta);
        void release();
    }

    private final Source source;
    private final Request request;
    private final Runnable back;
    private Clip clip;
    private boolean paused, failed;
    private float lastPartial;

    LedgerFilm(Source source, Request request, Runnable back) {
        this.source = source;
        this.request = request;
        this.back = back;
    }

    void tick() {
        if (failed) return;
        try {
            if (clip == null) clip = source.find(request);
            if (clip != null && !paused && !clip.finished()) clip.advance();
        } catch (RuntimeException | LinkageError ex) {
            fail(ex);
        }
    }

    private void fail(Throwable ex) {
        failed = true;
        release();
        ExileCore.LOGGER.warn("Journal scene unavailable for {}", request, ex);
    }

    void release() {
        if (clip == null) return;
        try {
            clip.release();
        } catch (RuntimeException | LinkageError ex) {
            ExileCore.LOGGER.warn("Could not release journal scene {}", request, ex);
        } finally {
            clip = null;
        }
    }

    private void toggle() {
        if (clip == null) return;
        if (clip.finished()) restart();
        else paused = !paused;
    }

    private void restart() {
        if (clip == null) return;
        try {
            clip.restart();
            paused = false;
            lastPartial = 0;
        } catch (RuntimeException | LinkageError ex) {
            fail(ex);
        }
    }

    private void change(int delta) {
        if (clip == null || clip.count() <= 1) return;
        try {
            clip.change(delta);
            lastPartial = 0;
            paused = false;
        } catch (RuntimeException | LinkageError ex) {
            fail(ex);
        }
    }

    boolean key(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_BACKSPACE -> back.run();
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> toggle();
            case GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_R -> restart();
            case GLFW.GLFW_KEY_LEFT -> change(-1);
            case GLFW.GLFW_KEY_RIGHT -> change(1);
            default -> { return false; }
        }
        return true;
    }

    void draw(LedgerCtx c, float partial) {
        int left = c.lx(), right = c.rx() + LedgerCtx.w(), top = c.top(), bottom = c.bottom();
        Component label = tr("guides.scene.back");
        int backWidth = c.font().width(label);
        c.right(label.getString(), right, top + 2, RED_INK);
        c.hot().add(right - backWidth - 2, top, backWidth + 2, 13, back, List.of(label));
        if (clip == null) {
            c.wrap(tr(failed ? "guides.scene.missing" : "guides.scene.loading"), left, top + 25, INK);
            return;
        }
        int width = right - left, y = top + 20, h = bottom - y - 24;
        if (width < 1 || h < 1) return;
        String title = clip.title();
        c.header(Component.literal(GuidesPage.fit(c, title, (width - backWidth - 12) * 4 / 5)), left);
        c.hot().add(left, top, width - backWidth - 12, 14, null, List.of(Component.literal(title)));
        var g = c.g();
        g.fill(left - 2, y - 2, right + 2, y + h + 2, PAPER_EDGE);
        g.fill(left, y, right, y + h, 0xffe3cfab);
        g.flush();
        var page = g.pose().last().pose();
        g.enableScissor(Math.round(page.m30() + left * page.m00()), Math.round(page.m31() + y * page.m11()),
                Math.round(page.m30() + right * page.m00()), Math.round(page.m31() + (y + h) * page.m11()));
        g.pose().pushPose();
        try {
            g.pose().translate(left, y, 0);
            if (!paused && !clip.finished()) lastPartial = partial;
            clip.render(g, width, h, lastPartial);
        } catch (RuntimeException | LinkageError ex) {
            fail(ex);
            return;
        } finally {
            g.pose().popPose();
            g.disableScissor();
        }

        int row = bottom - 12;
        String action = clip.finished() ? "replay" : paused ? "play" : "pause";
        Component control = tr("guides.scene." + action);
        c.text(control, left, row, RED_INK);
        c.hot().add(left, row - 2, c.font().width(control) + 4, 13, this::toggle, List.of(control));
        c.hot().add(left, y, width, h, this::toggle, null);
        if (!clip.finished()) {
            Component replay = tr("guides.scene.replay");
            int replayX = left + Math.max(72, c.font().width(control) + 12);
            c.text(replay, replayX, row, RED_INK);
            c.hot().add(replayX, row - 2, c.font().width(replay) + 3, 13, this::restart, List.of(replay));
        }
        int total = clip.duration(), time = clip.position();
        LedgerInk.bar(g, left, bottom - 20, width, 4, total == 0 ? 0 : Math.clamp(time / (float) total, 0f, 1f), BRASS_DARK);
        c.right(clock(time) + " / " + clock(total), right, row, FADED);
        if (clip.count() > 1) {
            int mid = (left + right) / 2;
            c.text(Component.literal("◀"), mid - 47, row, RED_INK);
            c.text(Component.literal("▶"), mid + 39, row, RED_INK);
            c.hot().add(mid - 52, row - 2, 20, 13, () -> change(-1), List.of(tr("guides.scene.previous")));
            c.hot().add(mid + 34, row - 2, 20, 13, () -> change(1), List.of(tr("guides.scene.next")));
            g.drawCenteredString(c.font(), clip.number() + " / " + clip.count(), mid, row, FADED);
        }
    }

    private static String clock(int ticks) {
        int seconds = ticks / 20 % 60;
        return ticks / 1200 + (seconds < 10 ? ":0" : ":") + seconds;
    }
}
