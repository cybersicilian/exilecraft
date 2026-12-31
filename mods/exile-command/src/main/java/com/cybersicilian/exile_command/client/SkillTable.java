package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile.rules.work.WorkerSkills;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import static com.cybersicilian.exile_command.client.TownInk.*;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The same six skill columns fit the 298-pixel town page at every GUI scale. */
final class SkillTable {
    private SkillTable() {}
    static Component words(String key, Object... args) {
        return Component.translatable("skills.exile_command." + key, args);
    }

    static Component trade(String id) {
        return id.isEmpty() ? words("idle") : Component.translatable("exile_commons.trade." + id);
    }

    static Component skill(String id) {
        if (id.isEmpty()) return Component.empty();
        String label = Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
        return Component.translatableWithFallback("exile_core.skill." + id, label);
    }

    static String name(Row row) {
        return !row.name().isBlank() ? row.name()
                : words("hand", row.worker().toString().substring(0, 4).toUpperCase(Locale.ROOT)).getString();
    }

    /** An individual and a citizen use the same Ledger art. Unknown pack skills retain a text fallback. */
    static void heading(GuiGraphics g, Font f, String id, int center, int top, int width) {
        var known = Skill.byId(id);
        if (known.isPresent()) {
            int side = Math.min(16, width - 2);
            LedgerHud.skillIcon(g, known.get(), center - side / 2, top + (18 - side) / 2, side);
        } else {
            String title = skill(id).getString();
            if (!title.isEmpty()) g.drawCenteredString(f, title.substring(0, 1), center, top + 5, INK);
        }
    }

    static String speed(String skill, int level) {
        double factor = skill.equals("agility") ? WorkerSkills.carryFactor(level) : StationPace.levelFactor(level);
        return Math.round(factor * 100) + "%";
    }

    static int learningTicks(int multiplier) { return Math.clamp(multiplier, 1, 3) - 1; }

    private static void cell(GuiGraphics g, Font f, Cell c, int x, int y, int h, boolean major) {
        int level = XpCurve.levelForXp(c.xp());
        int n = learningTicks(c.learning());
        g.drawCenteredString(f, Integer.toString(level), x + (n > 0 ? 9 : 11), y + 3, major ? GOLD : INK);
        // One or two ticks mark accelerated learning, independently of the numeric level.
        for (int j = 0; j < n; j++) g.fill(x + 16 + j * 3, y + 5, x + 18 + j * 3, y + 10, GREEN);
        long floor = XpCurve.xpForLevel(level), span = XpCurve.xpForLevel(level + 1) - floor;
        int width = span == 0 ? 18 : Math.clamp(18 * (c.xp() - floor) / span, 0, 18);
        g.fill(x + 2, y + h - 4, x + 20, y + h - 2, RULE);
        if (width > 0) g.fill(x + 2, y + h - 4, x + 2 + width, y + h - 2, major ? GOLD : DIM);
    }

    private static String action(Row r, Query q, boolean edit) {
        if (!edit) return "locked";
        if (q.trade().equals(r.pin())) return "free";
        if (!r.held().isEmpty()) return "locked";
        return r.pin().isEmpty() ? "pin" : "move";
    }

    static List<Component> explain(Row r, Book b, int i, boolean posting) {
        var tip = new ArrayList<Component>();
        var q = b.header().query();
        tip.add(words("worker", name(r), trade(r.job())));
        if (i >= 0 && i < b.skills().size()) {
            String id = b.skills().get(i);
            Cell c = r.cells().get(i);
            int level = XpCurve.levelForXp(c.xp());
            tip.add(words("level", skill(id), level, c.learning()));
            tip.add(words(id.equals("agility") ? "carry" : "pace", speed(id, level)));
            tip.add(level >= XpCurve.MAX_LEVEL ? words("cap") : words("next", c.xp(), XpCurve.xpToNext(c.xp())));
        }
        if (!r.pin().isEmpty()) tip.add(words(r.job().equals(r.pin()) ? "assigned" : "reserved", trade(r.pin())));
        if (posting) tip.add(word("job_person"));
        if (!posting) tip.add(word("inspect_post"));
        else if (!b.header().mayEdit()) tip.add(words("readonly"));
        else if (q.trade().equals(r.pin())) tip.add(words("release"));
        else if (!r.held().isEmpty()) tip.add(words(r.held()));
        else tip.add(words("assign", trade(q.trade())));
        return tip;
    }

    static void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int first, int count, int mx, int my,
                     Query q, Book b, int focus, int keyboard, boolean pending, boolean posting) {
        var grid = new SkillGrid(w);
        int dx = mx - x, over = grid.slot(dx);
        boolean in = keyboard < 0 && dx >= 0 && dx < w;
        boolean head = in && my >= y && my < y + h;
        int rate = grid.rate(), action = grid.action();
        int paceX = x + (rate + action) / 2, actX = x + (action + w) / 2;
        g.fill(x, y, x + w, y + h - 1, HEAD);
        if (head && dx < grid.left()) g.fill(x, y, x + grid.left(), y + h - 1, SELECT);
        CivicGlyph.BACK.draw(g, x + 3, y + 3);
        String back = posting ? trade(q.trade()).getString() : TownBar.title(TownPage.Tab.WORKERS).getString();
        label(g, f, back, x + 17, y + 5, grid.left() - 21, GOLD);
        if (b == null) {
            g.drawString(f, words("loading"), x + 3, y + h + 4, DIM);
            return;
        }
        var tip = List.<Component>of();
        if (head) tip = List.of(posting ? words("back") : word("back_workers"),
                posting ? words("keys") : word("inspect_post"), words("pages"));
        for (int i = 0; i < b.skills().size(); i++) {
            String id = b.skills().get(i);
            int sx = x + grid.start(i), cx = sx + grid.col() / 2;
            if (head && over == i) {
                g.fill(sx, y, sx + grid.col() - 1, y + h - 1, SELECT);
                tip = List.of(words("sort", skill(id), i + 1), words("ticks"),
                        posting ? words("keys") : word("inspect_post"));
            }
            heading(g, f, id, cx, y, grid.col());
            if (i == q.sort()) g.fill(sx + 2, y + h - 3, sx + grid.col() - 2, y + h - 1, GOLD);
        }
        int pages = Math.max(1, Math.ceilDiv(b.header().total(), SkillNetwork.PAGE));
        if (b.header().groups() > 1) {
            g.drawCenteredString(f, "‹", x + rate + 6, y + 4, q.group() > 0 ? GOLD : DIM);
            g.drawCenteredString(f, "›", x + action - 7, y + 4, q.group() + 1 < b.header().groups() ? GOLD : DIM);
            if (action - rate >= 44) g.drawCenteredString(f, q.group() + 1 + "/" + b.header().groups(), paceX, y + 4, INK);
        } else g.drawCenteredString(f, "%", paceX, y + 4, INK);
        if (pages > 1) {
            g.drawCenteredString(f, "↑", x + action + 9, y + 4, q.page() > 0 ? GOLD : DIM);
            g.drawCenteredString(f, "↓", x + w - 10, y + 4, q.page() + 1 < pages ? GOLD : DIM);
        } else g.drawCenteredString(f, pending ? "…" : Integer.toString(b.header().total()), actX, y + 4, DIM);
        if (head && dx >= rate) tip = List.of(words("groups", q.group() + 1, b.header().groups()),
                words("roster", q.page() + 1, pages, b.header().total()), words("pages"));
        if (b.people().isEmpty()) g.drawString(f, words("empty"), x + 3, y + h + 4, DIM);
        for (int i = first; i < Math.min(first + count, b.people().size()); i++) {
            Row r = b.people().get(i);
            int ry = y + (i - first + 1) * h;
            boolean hover = in && my >= ry && my < ry + h;
            row(g, x, ry, w, h - 1, i, hover, focus == i);
            JobsTab.jobIcon(g, r.job(), x + 4, ry + 4);
            label(g, f, name(r), x + 15, ry + 5, grid.left() - 18, r.held().isEmpty() ? INK : DIM);
            for (int k = 0; k < r.cells().size(); k++) {
                int sx = x + grid.start(k);
                cell(g, f, r.cells().get(k), sx + (grid.col() - 23) / 2, ry, h, k == q.sort());
                if (focus == i && keyboard == k) g.renderOutline(sx, ry, grid.col(), h, GOLD);
            }
            String speed = speed(b.skills().get(q.sort()), XpCurve.levelForXp(r.cells().get(q.sort()).xp()));
            g.drawCenteredString(f, speed, paceX, ry + 4, PALE);
            String act = posting ? action(r, q, b.header().mayEdit()) : "jobs";
            if (hover && dx >= action) g.fill(x + action, ry, x + w, ry + h - 1, HEAD);
            String title = (posting ? words(act) : word("short.jobs")).getString();
            int available = w - action - 4;
            label(g, f, title, actX - Math.min(available, f.width(title)) / 2, ry + 4, available,
                    act.equals("locked") ? DIM : GOLD);
            if (hover) tip = explain(r, b, dx >= rate && dx < action ? q.sort() : over, posting);
            else if (focus == i && keyboard >= 0) {
                tip = explain(r, b, keyboard, posting);
                mx = x + grid.start(keyboard) + grid.col() / 2;
                my = ry + h;
            }
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(f, tip, mx, my);
    }
}
