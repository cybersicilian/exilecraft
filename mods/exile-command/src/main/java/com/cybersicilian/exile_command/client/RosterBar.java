package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory.Filter;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** This ruler replaces the town totals while finding a person, preserving four rows at the smallest scale. */
final class RosterBar {
    private final Runnable changed;
    final TableSearch<String> find;
    private boolean free;

    RosterBar(Runnable changed) {
        this.changed = changed;
        find = new TableSearch<String>(s -> s, changed).retainOnBack();
    }

    boolean filtered() { return free || find.filtered(); }
    boolean free() { return free; }
    void pinned() { free = false; }
    void reset() { free = false; find.reset(); }

    Filter request(UUID reveal) {
        return new Filter(find.value(), free, Optional.ofNullable(reveal));
    }

    void toggle() {
        free = !free;
        find.blur();
        changed.run();
        announce(List.of(word(free ? "only_free" : "all_workers")));
    }

    record Layout(int width, boolean back) {
        int start() { return back ? TownGrid.HEAD : 0; }
        int clear() { return count() - 17; }
        int count() { return toggle() - Math.min(96, width / 4); }
        int toggle() { return width - 84; }
    }

    void click(int dx, Layout area) {
        if (dx < area.start() || dx >= area.width()) return;
        if (dx < area.clear()) find.start();
        else if (dx < area.count()) {
            if (filtered()) {
                reset();
                changed.run();
            } else find.start();
        } else if (dx >= area.toggle()) toggle();
    }

    static String range(int page, int total) {
        if (total <= SkillNetwork.PAGE) return Integer.toString(total);
        int at = page * SkillNetwork.PAGE;
        return (at + 1) + "–" + Math.min(total, at + SkillNetwork.PAGE) + "/" + total;
    }

    void draw(GuiGraphics g, Font f, Layout a, int x, int y, int mx, int my, SkillNetwork.Book book,
              boolean pending, Component back) {
        int h = TownGrid.HEAD, dx = mx - x;
        boolean hot = dx >= 0 && dx < a.width() && my >= y && my < y + h;
        int start = x + a.start(), count = x + a.count(), toggle = x + a.toggle();
        g.fill(x, y, x + a.width(), y + h - 1, HEAD);
        if (a.back()) {
            g.fill(x, y, start - 1, y + h - 1, hot && mx < start ? SELECT : BED);
            CivicGlyph.BACK.draw(g, x + 3, y + 3);
        }
        g.fill(start, y, count - 1, y + h - 1, find.typing() || hot && mx >= start && mx < count ? SELECT : BED);
        FieldGlyph.SEARCH.center(g, start + 8, y + 8);
        int space = x + a.clear() - start - 19;
        String prompt = word("find_name").getString();
        if (f.width(find.title(prompt)) > space) prompt = TownDesk.t("search").getString();
        label(g, f, find.title(prompt), start + 17, y + 5, space, find.filtered() || find.typing() ? GOLD : INK);
        if (filtered()) g.drawCenteredString(f, "×", count - 9, y + 5, GOLD);
        String value = book == null || pending ? "…" : range(book.header().query().page(), book.header().total());
        int span = toggle - count - 4;
        label(g, f, value, count + 2 + Math.max(0, (span - f.width(value)) / 2), y + 5, span, PALE);
        g.fill(toggle, y, x + a.width(), y + h - 1, free || hot && mx >= toggle ? SELECT : BED);
        CivicGlyph.WORKERS.draw(g, toggle + 4, y + 3);
        String freeLabel = word("free_label").getString();
        if (f.width(freeLabel) > 52) freeLabel = TownDesk.t("tool.free").getString();
        label(g, f, freeLabel, toggle + 18, y + 5, 52, free ? GOLD : INK);
        g.drawCenteredString(f, free ? "✓" : "U", x + a.width() - 8, y + 5, free ? GREEN : DIM);
        if (free) g.fill(toggle, y + h - 3, x + a.width(), y + h - 1, GOLD);
        if (hot) {
            var hint = mx < start ? word("back_to", back)
                    : dx < a.clear() ? word("name_hint")
                    : dx < a.count() ? word("clear_roster")
                    : mx < toggle ? word("page_hint") : word("free_hint");
            g.renderComponentTooltip(f, List.of(hint), mx, my);
        }
    }
}
