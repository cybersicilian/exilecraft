package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.AdvancementsPage.fit;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Step;
import com.cybersicilian.exile_core.ledger.client.AdvancementsPage.Tab;
import com.cybersicilian.exile_core.ledger.client.ProgressIndex.Role;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The right leaf. Plot the same server positions at both scales, with the main trail inked last. */
final class AdvancementChart {
    private static final String[] CHECK = {".......##", "......##.", ".....##..", "##..##...", ".####....", "..##....."};
    private static final String[] COMPASS = {
            ".......#.......", ".......#.......", "......###......", "...#..###..#...", "....#.###.#....",
            ".....##.##.....", "..####...####..", "#####.....#####", "..####...####..", ".....##.##.....",
            "....#.###.#....", "...#..###..#...", "......###......", ".......#.......", ".......#......."};
    private static final String[] MAP = {"...##.....#", ".##..##.###", "#..#...#..#", "#..#...#..#", "#..#...#..#",
            "#..#...#..#", "#..##..#..#", "###..##..##", "#.....###.."};
    private static final String[] LENS = {".####....", "#....#...", "#....#...", "#....#...", "#....#...", ".#####...", ".....##..", "......##.", ".......##"};
    private static final List<Role> ORDER = List.of(Role.SIDE, Role.CHOICE, Role.MAIN);
    private final ChartCamera camera;
    private boolean keyboard;

    void keyboard(boolean keyboard) {
        this.keyboard = keyboard;
    }

    private List<Step> steps = List.of();

    AdvancementChart(ChartCamera camera) { this.camera = camera; }

    void draw(LedgerCtx c, Tab tab, List<Step> visible, Step selected, Step next, int foot,
              boolean focus, Runnable follow, Runnable locate) {
        int x = c.rx(), right = x + w(), y = c.top();
        var g = c.g();
        steps = visible;
        boolean small = camera.overview();
        Component scale = tr(small ? "advancements.detail" : "advancements.overview");
        int toggle = right - c.font().width(scale) - 16;
        c.header(fit(c, tab.display().getTitle(), (toggle - x - 8) * 4 / 5), x);
        LedgerInk.glyph(g, small ? LENS : MAP, toggle + 5, y + 6, RED_INK);
        c.text(scale, toggle + 16, y + 2, RED_INK);
        c.hot().add(toggle - 3, y - 2, right - toggle + 3, 14, small ? locate : () -> camera.overview(true),
                List.of(scale, tr(small ? "advancements.choose" : "advancements.pan")));
        y += 21;
        int pen = x;
        for (Role role : Role.values()) {
            Component name = label(role);
            int width = c.font().width(name) + 13;
            if (pen + width > right) { pen = x; y += 12; }
            badge(g, role, pen + 4, y + 4);
            c.text(name, pen + 12, y, INK);
            pen += width + 9;
        }
        y += 15;
        int base = foot - 23;
        // The compass always points back to automatic guidance, even after the reader wandered off the page.
        LedgerInk.glyph(g, COMPASS, x + 8, base + 11, BRASS_DARK);
        g.fill(x + 7, base + 10, x + 10, base + 13, RED_INK);
        Component lead = tr(next.earned() ? "advancements.beginning" : "advancements.compass");
        Component heading = lead.copy().append("  ·  ").append(next.display().getTitle());
        c.text(fit(c, heading, w() - 22), x + 22, base + 7, RED_INK);
        c.hot().add(x, base + 2, w(), 18, follow, List.of(lead, next.display().getTitle(), next.display().getDescription()));

        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Step s : steps) {
            minX = Math.min(minX, s.display().getX()); maxX = Math.max(maxX, s.display().getX());
            minY = Math.min(minY, s.display().getY()); maxY = Math.max(maxY, s.display().getY());
        }
        camera.layout(x + 2, y + 2, w() - 4, base - y - 4, minX, minY, maxX, maxY,
                selected.display().getX(), selected.display().getY(), focus);
        border(g, x, y, right, base);
        var page = g.pose().last().pose();
        g.enableScissor(Math.round(page.m30() + (x + 2) * page.m00()), Math.round(page.m31() + (y + 2) * page.m11()),
                Math.round(page.m30() + (right - 2) * page.m00()), Math.round(page.m31() + (base - 2) * page.m11()));
        Step hover = camera.dragging() ? null : at(c.mouseX(), c.mouseY());
        try {
            for (Role role : ORDER) for (Step s : steps) {
                AdvancementNode parent = s.node().parent();
                if (s.role() != role || parent == null || parent.holder().value().display().isEmpty()) continue;
                var from = parent.holder().value().display().get();
                int px = camera.x(from.getX()), py = camera.y(from.getY());
                int cx = cx(s), cy = cy(s);
                if (cx < x || px > right || Math.max(py, cy) < y || Math.min(py, cy) > base) continue;
                trail(g, px, py, cx, cy, role, small, y, base);
            }
            for (Step s : steps) {
                int cx = cx(s), cy = cy(s);
                if (cx < x - 16 || cx > right + 16 || cy < y - 16 || cy > base + 16) continue;
                if (small) pin(g, s, cx, cy);
                else marker(g, s, cx, cy, s == selected || s == hover);
                if (!AdvancementGuide.get().opens(s.node().holder().id()).isEmpty()) {
                    if (small) g.fill(cx - 2, cy + 3, cx + 3, cy + 4, BRASS_DARK);
                    else key(g, cx + 9, cy + 9);
                }
            }
            if (keyboard) brackets(g, cx(selected), cy(selected), small ? 7 : 16, INK);
            brackets(g, cx(selected), cy(selected), small ? 5 : 14, RED_INK);
            if (hover != null && hover != selected) brackets(g, cx(hover), cy(hover), small ? 4 : 13, BRASS_DARK);
        } finally {
            g.disableScissor();
        }
        if (hover != null) {
            List<Component> tip = new java.util.ArrayList<>();
            tip.add(hover.display().getTitle());
            tip.add(label(hover.role()).copy().append(" · ").append(hover.state()));
            var guide = AdvancementGuide.get();
            for (var id : guide.opens(hover.node().holder().id())) tip.add(tr("advancements.unlock", guide.title(id)));
            tip.add(hover.display().getDescription());
            c.hot().add(x + 2, y + 2, w() - 4, base - y - 4, null, tip);
        }
    }

    static void key(GuiGraphics g, int x, int y) {
        g.fill(x - 5, y - 4, x + 6, y + 4, PAPER);
        LedgerInk.outline(g, x - 5, y - 3, 6, 6, BRASS_DARK);
        g.fill(x, y - 1, x + 5, y + 1, BRASS_DARK);
        g.fill(x + 3, y, x + 5, y + 3, BRASS_DARK);
    }

    private int cx(Step s) { return camera.x(s.display().getX()); }
    private int cy(Step s) { return camera.y(s.display().getY()); }

    @Nullable Step at(double x, double y) {
        if (!camera.contains(x, y)) return null;
        Step nearest = null;
        double best = Double.MAX_VALUE;
        int r = camera.overview() ? 5 : 12;
        for (Step s : steps) {
            double dx = cx(s) - x, dy = cy(s) - y;
            if (Math.abs(dx) > r || Math.abs(dy) > r) continue;
            double distance = dx * dx + dy * dy;
            if (distance < best) { nearest = s; best = distance; }
        }
        return nearest;
    }

    private static void border(GuiGraphics g, int x, int y, int right, int base) {
        LedgerInk.outline(g, x, y, right - x, base - y, PAPER_EDGE);
        for (int i = x + 12; i < right - 5; i += 12) {
            g.fill(i, y, i + 1, y + 3, PAPER_EDGE);
            g.fill(i, base - 3, i + 1, base, PAPER_EDGE);
        }
        for (int i = y + 12; i < base - 5; i += 12) {
            g.fill(x, i, x + 3, i + 1, PAPER_EDGE);
            g.fill(right - 3, i, right, i + 1, PAPER_EDGE);
        }
        brackets(g, x, y, right - 1, base - 1, 8, BRASS_DARK);
    }

    private static void brackets(GuiGraphics g, int x, int y, int r, int ink) {
        brackets(g, x - r, y - r, x + r, y + r, r > 6 ? 6 : 3, ink);
    }

    private static void brackets(GuiGraphics g, int x, int y, int right, int base, int n, int ink) {
        for (int i = 0; i < 2; i++) {
            int at = i == 0 ? x : right - n + 1;
            g.fill(at, y, at + n, y + 1, ink);
            g.fill(at, base, at + n, base + 1, ink);
            int row = i == 0 ? y : base - n + 1;
            g.fill(x, row, x + 1, row + n, ink);
            g.fill(right, row, right + 1, row + n, ink);
        }
    }

    private static void trail(GuiGraphics g, int x, int y, int end, int row, Role role, boolean small, int top, int bottom) {
        int mid = (x + end) / 2;
        int a = Math.max(top, Math.min(y, row)), b = Math.min(bottom, Math.max(y, row));
        if (role == Role.SIDE && !small) {
            for (int i = x; i < mid; i += 5) g.fill(i, y, Math.min(mid, i + 3), y + 1, FADED);
            for (int i = a; i <= b; i += 5) g.fill(mid, i, mid + 1, Math.min(b + 1, i + 3), FADED);
            for (int i = mid; i < end; i += 5) g.fill(i, row, Math.min(end, i + 3), row + 1, FADED);
        } else {
            int ink = role == Role.MAIN ? RED_INK : role == Role.CHOICE ? INK : FADED;
            int width = role == Role.MAIN && !small ? 2 : 1;
            g.fill(x, y, mid + width, y + width, ink);
            g.fill(mid, a, mid + width, b + width, ink);
            g.fill(mid, row, end, row + width, ink);
        }
    }

    private static void pin(GuiGraphics g, Step s, int x, int y) {
        int colour = s.role() == Role.MAIN ? RED_INK : INK;
        g.fill(x - 2, y - 2, x + 3, y + 3, PAPER);
        switch (s.role()) {
            case MAIN -> diamond(g, x, y, 2, colour);
            case SIDE -> LedgerInk.outline(g, x - 2, y - 2, 5, 5, colour);
            case CHOICE -> {
                g.fill(x - 2, y - 2, x - 1, y, colour);
                g.fill(x + 2, y - 2, x + 3, y, colour);
                g.fill(x - 1, y - 1, x + 2, y, colour);
                g.fill(x, y, x + 1, y + 3, colour);
            }
        }
        if (s.earned()) g.fill(x - 1, y - 1, x + 2, y + 2, colour);
        else if (s.role() == Role.MAIN) diamond(g, x, y, 1, PAPER);
    }

    private static void marker(GuiGraphics g, Step s, int x, int y, boolean active) {
        AdvancementType type = s.display().getType();
        int line = type == AdvancementType.CHALLENGE ? BRASS_DARK : s.earned() ? INK : FADED;
        g.fill(x - 10, y - 10, x + 11, y + 11, active ? 0xFFF9E9BB : s.earned() ? PAPER_SHADE : PAPER);
        if (type == AdvancementType.GOAL) {
            for (int i = -10; i <= 10; i++) {
                int r = Math.min(10, 16 - Math.abs(i));
                g.fill(x - r, y + i, x - r + 1, y + i + 1, line);
                g.fill(x + r, y + i, x + r + 1, y + i + 1, line);
            }
            g.fill(x - 6, y - 10, x + 7, y - 9, line);
            g.fill(x - 6, y + 10, x + 7, y + 11, line);
        } else {
            LedgerInk.outline(g, x - 10, y - 10, 21, 21, line);
            if (type == AdvancementType.CHALLENGE) LedgerInk.outline(g, x - 12, y - 12, 25, 25, GOLD);
        }
        if (s.earned() || active) g.renderItem(s.display().getIcon(), x - 8, y - 8);
        else LedgerInk.silhouette(g, s.display().getIcon(), x - 8, y - 8);
        badge(g, s.role(), x + 9, y - 9);
        if (s.earned()) {
            diamond(g, x - 9, y + 8, 6, RED_INK);
            check(g, x - 9, y + 8, PAPER);
        }
    }

    static void seal(GuiGraphics g, int x, int y, boolean earned) {
        int ink = earned ? RED_INK : BRASS_DARK;
        for (int i = -12; i <= 12; i++) {
            int r = Math.min(12, 17 - Math.abs(i));
            g.fill(x - r, y + i, x + r + 1, y + i + 1, ink);
            if (Math.abs(i) < 11) g.fill(x - r + 2, y + i, x + r - 1, y + i + 1, PAPER_SHADE);
        }
        if (earned) {
            diamond(g, x + 9, y + 8, 6, RED_INK);
            check(g, x + 9, y + 8, PAPER);
        }
    }

    static void ribbon(GuiGraphics g, int x, int y, int width, int height) {
        for (int i = 0; i < height; i++) {
            int notch = Math.min(i, height - i - 1);
            g.fill(x, y + i, x + width - notch, y + i + 1, RED_INK);
        }
        g.fill(x + 1, y + 1, x + 2, y + height - 1, BRASS);
    }

    static void check(GuiGraphics g, int x, int y, int ink) {
        LedgerInk.glyph(g, CHECK, x, y, ink);
    }

    private static void diamond(GuiGraphics g, int x, int y, int size, int ink) {
        for (int i = -size; i <= size; i++) {
            int r = size - Math.abs(i);
            g.fill(x - r, y + i, x + r + 1, y + i + 1, ink);
        }
    }

    static Component label(Role role) {
        return tr(switch (role) {
            case MAIN -> "advancements.main";
            case CHOICE -> "advancements.choice";
            case SIDE -> "advancements.side";
        });
    }

    /** Filled diamond, fork and hollow square stay legible on monochrome parchment. */
    static void badge(GuiGraphics g, Role role, int x, int y) {
        g.fill(x - 4, y - 4, x + 5, y + 5, PAPER);
        switch (role) {
            case MAIN -> diamond(g, x, y, 3, RED_INK);
            case CHOICE -> {
                g.fill(x, y, x + 1, y + 4, INK);
                for (int i = 1; i <= 3; i++) {
                    g.fill(x - i, y - i, x - i + 2, y - i + 1, INK);
                    g.fill(x + i - 1, y - i, x + i + 1, y - i + 1, INK);
                }
            }
            case SIDE -> LedgerInk.outline(g, x - 3, y - 3, 7, 7, INK);
        }
    }

}
