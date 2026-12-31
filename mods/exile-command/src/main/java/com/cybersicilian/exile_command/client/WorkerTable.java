package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile.rules.work.job.WorkPlan.Work;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.Book;
import com.cybersicilian.exile_command.net.SkillNetwork.Row;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** People on rows, kinds of work on columns. The lower strip describes the hovered or selected cell. */
final class WorkerTable {
    static final Work[] WORK = Work.values();
    private static final CivicGlyph[] NEEDS = {CivicGlyph.MEALS, CivicGlyph.BEDS, CivicGlyph.JOBS,
            CivicGlyph.SHIELD, CivicGlyph.WORKERS, CivicGlyph.EFFORT};
    private static final String[] LABELS = {"food", "home", "work", "safety", "company", "effort"};

    private WorkerTable() {}

    private static int[] values(Row r) {
        var n = r.state().needs();
        return new int[]{n.food(), n.home(), n.work(), n.safety(), n.community(), r.state().profile().effort()};
    }

    static Component activity(Row r) {
        var s = r.state();
        String key = s.task().activityKey(s.duty());
        return Component.translatable(net.minecraft.client.resources.language.I18n.exists(key) ? key : s.task().langKey());
    }

    private static Component title(Row row) {
        return word("person", SkillTable.name(row), word("nature." + row.state().profile().nature()),
                SkillTable.trade(row.job()));
    }

    private static Component thought(Row row) {
        var note = row.state().profile().outlook();
        return !note.message().isEmpty() && net.minecraft.client.resources.language.I18n.exists(note.message())
                ? Component.translatable(note.message(), note.detail()) : Component.empty();
    }

    private static Component detail(Row row, int i) {
        var profile = row.state().profile();
        var work = WORK[i];
        var rank = new WorkPlan(row.state().plan()).rank(work);
        var job = word("work." + work.id());
        String skill = work.skill(profile.tradeSkill());
        if (profile.work().size() <= i || skill.isEmpty()) return word("choice", job, rank(rank));
        var cell = profile.work().get(i);
        return word("experience", job, rank(rank), SkillTable.skill(skill), XpCurve.levelForXp(cell.xp()), cell.learning());
    }

    static List<Component> describe(Row r, int i, boolean mayEdit) {
        var list = new ArrayList<Component>();
        list.add(title(r));
        list.add(word("doing", activity(r), r.state().needs().mood()));
        var note = r.state().profile().outlook();
        var line = thought(r);
        if (!line.getString().isBlank()) list.add(note.warning() ? word("attention", line) : line);
        if (!note.lesson().isEmpty()) list.add(word("lesson", SkillTable.skill(note.lesson())));
        if (!r.pin().isEmpty()) list.add(SkillTable.words(r.job().equals(r.pin()) ? "assigned" : "reserved",
                SkillTable.trade(r.pin())));
        if (i >= 0) {
            list.add(detail(r, i));
            var profile = r.state().profile();
            var skill = WORK[i].skill(profile.tradeSkill());
            if (!skill.isEmpty() && i < profile.work().size()) {
                int level = XpCurve.levelForXp(profile.work().get(i).xp());
                list.add(SkillTable.words(skill.equals("agility") ? "carry" : "pace", SkillTable.speed(skill, level)));
            }
            if (!mayEdit) list.add(SkillTable.words("readonly"));
            else if (!r.held().isEmpty()) list.add(SkillTable.words(r.held()));
            else list.add(word("priority_hint"));
            list.add(word("priority_keys"));
        } else {
            var n = values(r);
            for (int j = 0; j < n.length; j += 2) list.add(word("need_pair",
                    word("need." + LABELS[j]), n[j], word("need." + LABELS[j + 1]), n[j + 1]));
            String friend = r.state().profile().friend();
            if (!friend.isEmpty()) list.add(word(note.tie().equals("neighbour") ? "friend" : "tie." + note.tie(), friend));
            list.add(word("view_skills"));
            list.add(word("open_posts"));
            list.add(word("find_worker"));
        }
        return list;
    }

    private static String rate(Row r, int index) {
        var p = r.state().profile();
        var skill = WORK[index].skill(p.tradeSkill());
        if (skill.isEmpty() || index >= p.work().size()) return "";
        int level = XpCurve.levelForXp(p.work().get(index).xp());
        return word(skill.equals("agility") ? "carry_rate" : "base_rate", SkillTable.speed(skill, level)).getString();
    }

    private static void workCell(GuiGraphics g, Font f, int x, int y, int w, int h, Row worker, int index,
                                 WorkPriority rank, boolean edit, boolean selected, boolean compare) {
        var profile = worker.state().profile();
        var skill = WORK[index].skill(profile.tradeSkill());
        var cell = skill.isEmpty() || index >= profile.work().size() ? null : profile.work().get(index);
        String level = cell == null ? "–" : Integer.toString(XpCurve.levelForXp(cell.xp()));
        // At the minimum width each cell still fits the five-pixel mark and a two-digit level.
        int inset = compare ? 0 : Math.max(7, (w - 12) / 2 + 3);
        int base = !compare && rank == WorkPriority.FIRST && edit ? 0xFF48371C : BED;
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, selected ? SELECT : base);
        int left = x + inset + Math.max(0, (w - inset - f.width(level)) / 2);
        if (!compare) order(g, x + (inset + 1) / 2, y + 8, rank, edit);
        g.drawString(f, level, left, y + 4, cell == null || !compare && rank == WorkPriority.OFF ? DIM : compare ? PALE : INK, false);
        if (cell != null) for (int tick = 0; tick < SkillTable.learningTicks(cell.learning()); tick++) {
            int a = x + w - 6 - tick * 4;
            g.fill(a, y + h - 5, a + 2, y + h - 3, edit || compare ? GREEN : DIM);
        }
        if (selected) g.renderOutline(x, y, w, h - 1, GOLD);
    }

    static void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int first, int count, int mx, int my,
                     Book book, int focus, int selected, boolean keys, boolean pending, boolean compare, boolean needs, int details) {
        var grid = new TownGrid(w);
        int dx = mx - x, dy = my - y;
        int cell = needs ? grid.needAt(dx) : grid.dutyAt(dx);
        boolean in = !keys && dx >= 0 && dx < w;
        boolean head = in && dy >= 0 && dy < h;
        int over = in && dy >= h && dy < (count + 1) * h ? first + dy / h - 1 : -1;
        int inspect = cell >= 0 && over >= first ? cell : Math.clamp(selected, 0, (needs ? NEEDS.length : WORK.length) - 1);
        g.fill(x, y, x + w, y + h - 1, HEAD);
        if (head && dx < grid.mood()) {
            int left = dx < grid.activity() ? 0 : grid.activity();
            int end = dx < grid.activity() ? grid.activity() : grid.mood();
            g.fill(x + left, y, x + end - 1, y + h - 1, SELECT);
        }
        var full = grid.activity() >= 69;
        if (full) CivicGlyph.SKILLS.draw(g, x + 3, y + 3);
        int inset = full ? 17 : 4;
        label(g, f, word("skills").getString(), x + inset, y + 5, grid.activity() - inset - 2, GOLD);
        String mode = word(needs ? "needs" : compare ? "skill_levels" : "now").getString();
        int room = grid.mood() - grid.activity() - 2;
        if (!needs && room >= f.width(mode) + 13) mode += "  Q";
        label(g, f, mode, x + grid.activity(), y + 5, room, compare ? PALE : GOLD);
        if (compare) g.fill(x + grid.activity(), y + h - 3, x + grid.mood() - 3, y + h - 1, PALE);
        int moodX = x + grid.mood();
        if (needs || head && dx >= grid.mood() && dx < grid.duty(0))
            g.fill(moodX, y, x + grid.duty(0) - 1, y + h - 1, SELECT);
        CivicGlyph.MOOD.draw(g, moodX + 3, y + 3);
        g.drawString(f, "I", moodX + 18, y + 5, needs ? GOLD : DIM, false);
        if (needs) {
            for (int i = 0; i < NEEDS.length; i++) {
                int a = x + grid.need(i), right = x + grid.need(i + 1);
                if (head && i == cell) g.fill(a, y, right - 1, y + h - 1, SELECT);
                NEEDS[i].draw(g, (a + right) / 2 - 5, y + 3);
            }
        } else for (int i = 0; i < WORK.length; i++) {
            int left = x + grid.duty(i);
            if (head && i == cell) g.fill(left, y, left + grid.col(), y + h - 1, SELECT);
            FieldGlyph.of(WORK[i]).center(g, left + grid.col() / 2, y + h / 2);
            if (book != null && WORK[i].id().equals(book.header().query().work())) {
                int cx = left + grid.col() / 2;
                g.fill(cx - 4, y + h - 3, cx + 5, y + h - 2, GOLD);
                g.fill(cx - 2, y + h - 2, cx + 3, y + h - 1, GOLD);
                g.fill(cx, y + h - 1, cx + 1, y + h, GOLD);
            }
        }
        int limit = Math.min(first + count, book == null ? 0 : book.people().size());
        if (limit <= first) {
            if (book == null || pending) label(g, f, SkillTable.words("loading").getString(),
                    x + 4, y + h + 5, w - 8, DIM);
            else {
                boolean hover = in && dy >= h && dy < 2 * h;
                row(g, x, y + h, w, h - 1, 0, hover, false);
                CivicGlyph.CAMP.draw(g, x + 4, y + h + 3);
                label(g, f, word("no_workers").getString(), x + 20, y + h + 5, w - 84, INK);
                label(g, f, word("camp_link").getString(), x + w - 61, y + h + 5, 59, GOLD);
            }
            return;
        }
        var header = book.header();
        int pages = Math.ceilDiv(header.total(), SkillNetwork.PAGE), page = header.query().page();
        if (pages > 1) {
            g.drawCenteredString(f, "‹", x + w - 24, y + 5, page > 0 ? GOLD : DIM);
            g.drawCenteredString(f, "›", x + w - 8, y + 5, page + 1 < pages ? GOLD : DIM);
        } else g.drawCenteredString(f, pending ? "…" : Integer.toString(header.total()), x + w - 16, y + 5, GOLD);
        for (int j = first; j < limit; j++) {
            int top = y + (j - first + 1) * h;
            var r = book.people().get(j);
            row(g, x, top, w, h - 1, j, j == over, j == focus);
            label(g, f, SkillTable.name(r), x + 4, top + 5, grid.activity() - 7, j == focus ? GOLD : INK);
            label(g, f, activity(r).getString(), x + grid.activity(), top + 5, grid.mood() - grid.activity() - 2,
                    r.state().task().free() && r.held().isEmpty() ? DIM : PALE);
            int mood = r.state().needs().mood();
            g.drawCenteredString(f, Integer.toString(mood), x + grid.mood() + 12, top + 3, tone(mood));
            meter(g, x + grid.mood() + 3, top + h - 5, 18, mood, tone(mood));
            boolean edit = header.mayEdit() && r.held().isEmpty();
            int highlight = over == j ? cell : over < first && j == focus ? selected : -1;
            if (needs) {
                int[] nums = values(r);
                for (int i = 0; i < nums.length; i++) {
                    int a = x + grid.need(i), span = grid.need(i + 1) - grid.need(i);
                    int color = needTone(i, nums[i]);
                    if (i == highlight) g.renderOutline(a, top, span - 1, h - 1, GOLD);
                    g.drawCenteredString(f, Integer.toString(nums[i]), a + span / 2, top + 3, color);
                    meter(g, a + 3, top + h - 5, span - 7, nums[i], color);
                }
            } else {
                var plan = new WorkPlan(r.state().plan());
                for (int i = 0; i < WORK.length; i++)
                    workCell(g, f, x + grid.duty(i), top, grid.col(), h, r, i, plan.rank(WORK[i]), edit,
                            i == highlight, compare);
            }
            var outlook = r.state().profile().outlook();
            if (outlook.warning()) g.drawString(f, "!", x + grid.end() + 2, top + 5, WARN, false);
            else if (!outlook.lesson().isEmpty()) g.drawString(f, "+", x + grid.end() + 1, top + 5, GREEN, false);
            if (over == j && dx >= grid.end()) target(g, x + w - 16, top + h / 2, GOLD);
            else if (Task.DAY_HIRE.equals(r.held())) CivicGlyph.CLOCK.draw(g, x + w - 22, top + 3);
            else if (!edit) icon(g, Items.IRON_BARS, x + w - 16, top + h / 2);
            else if (!r.pin().isEmpty()) pin(g, x + w - 19, top + 4);
            else if (!r.job().isEmpty()) JobsTab.jobIcon(g, r.job(), x + w - 20, top + 5);
        }
        int displayed = over >= first && over < limit ? over : focus >= first && focus < limit ? focus : first;
        var r = book.people().get(displayed);
        int bottom = y + (count + 1) * h + 2;
        if (details > 0) {
            g.fill(x, bottom, x + w, bottom + 1, SEAM);
            if (needs) needsSummary(g, f, x, bottom, w, r, inspect, details);
            else workSummary(g, f, x, bottom, w, grid, r, inspect, details, over >= first && over < limit && cell < 0);
        }
        int pointed = over >= first && over < limit ? cell : selected;
        if (needs && (keys && focus >= first && focus < limit || over >= first && over < limit)) {
            g.renderComponentTooltip(f, health(r, pointed), keys ? x - 3 : mx, keys ? bottom - h : my);
            return;
        }
        if (keys && focus >= first && focus < limit)
            g.renderComponentTooltip(f, describe(r, selected, header.mayEdit()), x - 3, y + (focus - first + 1) * h);
        else if (over >= first && over < limit) g.renderComponentTooltip(f, dx >= grid.end()
                ? describe(r, -1, header.mayEdit()) : describe(r, cell, header.mayEdit()), mx, my);
        else if (head) {
            var hint = cell >= 0 && needs ? List.of(word("need." + LABELS[cell]), word("needs_key"))
                    : cell >= 0 ? List.of(word("work." + WORK[cell].id()), word("sort_work"), word("levels"),
                    word(!compare ? "split_cell" : "compare_work"))
                    : dx >= grid.end() ? List.of(SkillTable.words("roster", page + 1, pages, header.total()))
                    : dx >= grid.mood() ? List.of(word("need_mood"), word("needs_key"))
                    : dx >= grid.activity() ? List.of(word("compare_work"), word("open_posts"))
                    : List.of(word("view_skills"), word("levels"));
            g.renderComponentTooltip(f, hint, mx, my);
        } else if (!needs && details == TownGrid.DETAILS && in && my >= bottom + 15 && my < bottom + 33) {
            int i = grid.tabAt(dx, NEEDS.length);
            g.renderComponentTooltip(f, List.of(title(r), word("need." + LABELS[i])), mx, my);
        }
    }

    /** The effort meter fills with work done, so its warning end is the high end. */
    private static int needTone(int i, int value) { return tone(i == 5 ? 100 - value : value); }

    static List<Component> health(Row person, int cell) {
        var lines = new ArrayList<Component>();
        lines.add(title(person));
        var n = values(person);
        if (cell >= 0 && cell < n.length)
            lines.add(word("need_value", word("need." + LABELS[cell]), n[cell]));
        for (int j = 0; j < n.length; j += 2)
            lines.add(word("need_pair", word("need." + LABELS[j]), n[j], word("need." + LABELS[j + 1]), n[j + 1]));
        var note = thought(person);
        if (!note.getString().isBlank()) lines.add(note);
        lines.add(word("needs_key"));
        return List.copyOf(lines);
    }

    private static void needsSummary(GuiGraphics g, Font f, int x, int y, int w, Row r, int i, int details) {
        String fact = word("need_value", word("need." + LABELS[i]), values(r)[i]).getString();
        int cut = Math.clamp(w - f.width(fact) - 14, w / 3, w - 12);
        label(g, f, SkillTable.name(r), x + 4, y + 5, cut - 10, GOLD);
        label(g, f, fact, x + cut, y + 5, w - cut - 4, INK);
        if (details < TownGrid.DETAILS) return;
        var note = thought(r);
        if (note.getString().isBlank()) note = word("doing", activity(r), r.state().needs().mood());
        label(g, f, note.getString(), x + 4, y + 20, w - 8, r.state().profile().outlook().warning() ? WARN : PALE);
    }

    private static void workSummary(GuiGraphics g, Font f, int x, int bottom, int w, TownGrid grid,
                                    Row r, int inspect, int details, boolean person) {
        var focusText = r.held().isEmpty() ? detail(r, inspect) : SkillTable.words(r.held());
        var thought = thought(r);
        if (person && r.held().isEmpty())
            focusText = thought.getString().isBlank() ? SkillTable.trade(r.job()) : thought;
        String note = SkillTable.name(r) + "   " + focusText.getString();
        String factor = person || !r.held().isEmpty() ? "" : rate(r, inspect);
        int reserve = factor.isEmpty() ? 0 : f.width(factor) + 9;
        int detailWidth = w - 8 - reserve;
        if (reserve > 0 && f.width(note) > detailWidth) {
            var work = WORK[inspect];
            var profile = r.state().profile();
            var skill = work.skill(profile.tradeSkill());
            var selectedWork = profile.work().get(inspect);
            String shortDetail = word("brief", rank(new WorkPlan(r.state().plan()).rank(work)), SkillTable.skill(skill),
                    XpCurve.levelForXp(selectedWork.xp()), selectedWork.learning()).getString();
            String name = SkillTable.name(r);
            int space = detailWidth - f.width(shortDetail) - 8;
            if (f.width(name) > space) name = f.plainSubstrByWidth(name, Math.max(0, space - f.width("…"))) + "…";
            note = space < 20 ? shortDetail : name + "  " + shortDetail;
        }
        label(g, f, note, x + 4, bottom + 5, detailWidth, GOLD);
        if (!factor.isEmpty()) g.drawString(f, factor, x + w - reserve + 4, bottom + 5, PALE, false);
        if (details < TownGrid.DETAILS) return;
        var nums = values(r);
        for (int i = 0; i < nums.length; i++) {
            int a = x + grid.tab(i, nums.length), span = grid.tab(i + 1, nums.length) - grid.tab(i, nums.length);
            NEEDS[i].draw(g, a + 3, bottom + 18);
            int color = needTone(i, nums[i]);
            g.drawString(f, Integer.toString(nums[i]), a + 18, bottom + 18, color, false);
            meter(g, a + 18, bottom + 28, span - 22, nums[i], color);
        }
    }
}
