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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** People on rows, kinds of work on columns. The lower strip describes the hovered or selected cell. */
final class WorkerTable {
    static final Work[] WORK = Work.values();
    private static final Item[] NEEDS = {Items.BREAD, Items.WHITE_BED, Items.IRON_AXE, Items.SHIELD,
            Items.BELL, Items.LEATHER_BOOTS};
    private static final String[] LABELS = {"food", "home", "work", "safety", "company", "effort"};

    private WorkerTable() {}

    private static Item item(Work job) {
        return switch (job) {
            case HAUL -> Items.CHEST_MINECART;
            case BUILD -> Items.BRICKS;
            case MAKE -> Items.CRAFTING_TABLE;
            case FELL -> Items.IRON_AXE;
            case DIG -> Items.IRON_PICKAXE;
            case FARM -> Items.WHEAT;
            case TRADE -> Items.SMITHING_TABLE;
        };
    }

    private static int[] values(Row r) {
        var n = r.state().needs();
        return new int[]{n.food(), n.home(), n.work(), n.safety(), n.community(), r.state().profile().effort()};
    }

    static Component activity(Row r) {
        var s = r.state();
        if (s.duty().equals("sleeping") || s.duty().equals("away") || s.duty().equals("arriving"))
            return word("now." + s.duty());
        if (s.task().showActivity()) return Component.translatable(s.task().langKey());
        if (s.task() == Task.IDLE && s.duty().equals("off_shift")) return word("now.off_shift");
        if (s.duty().equals("available") || s.duty().equals("off_shift")) return Component.translatable(s.task().langKey());
        return word("now." + s.duty());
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
            list.add(word("find_worker"));
        }
        return list;
    }

    private static void workCell(GuiGraphics g, Font f, int x, int y, int w, int h, Row worker, int index,
                                 WorkPriority rank, boolean edit, boolean selected, boolean compare) {
        var profile = worker.state().profile();
        var skill = WORK[index].skill(profile.tradeSkill());
        var cell = skill.isEmpty() || index >= profile.work().size() ? null : profile.work().get(index);
        if (compare) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, selected ? SELECT : HEAD);
            String level = cell == null ? "–" : Integer.toString(XpCurve.levelForXp(cell.xp()));
            g.drawCenteredString(f, level, x + w / 2, y + 4, cell == null ? DIM : PALE);
        } else priority(g, f, x, y, w, h, rank, edit, selected);
        if (cell == null) return;
        for (int tick = 0; tick < cell.learning() - 1; tick++) {
            int a = x + 3 + tick * 4;
            g.fill(a, y + h - 5, a + 2, y + h - 2, edit ? GREEN : DIM);
        }
    }

    static void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int first, int count, int mx, int my,
                     Book book, int focus, int selected, boolean keys, boolean pending) {
        var grid = new TownGrid(w);
        boolean compare = net.minecraft.client.gui.screens.Screen.hasShiftDown();
        int dx = mx - x, dy = my - y;
        int cell = grid.dutyAt(dx);
        boolean in = !keys && dx >= 0 && dx < w;
        boolean head = in && dy >= 0 && dy < h;
        int over = in && dy >= h && dy < (count + 1) * h ? first + dy / h - 1 : -1;
        int inspect = cell >= 0 && over >= first ? cell : selected;
        g.fill(x, y, x + w, y + h - 1, HEAD);
        label(g, f, word(compare ? "skill_levels" : "skills").getString(), x + 4, y + 5, grid.activity() - 6, GOLD);
        label(g, f, word("now").getString(), x + grid.activity(), y + 5, grid.mood() - grid.activity(), INK);
        icon(g, Items.CAKE, x + grid.mood() + 11, y + 9);
        for (int i = 0; i < WORK.length; i++) {
            int left = x + grid.duty(i);
            if (head && i == cell) g.fill(left, y, left + grid.col(), y + h - 1, SELECT);
            icon(g, item(WORK[i]), left + grid.col() / 2, y + h / 2);
            if (book != null && WORK[i].id().equals(book.header().query().work())) {
                int cx = left + grid.col() / 2;
                g.fill(cx - 4, y + h - 3, cx + 5, y + h - 2, GOLD);
                g.fill(cx - 2, y + h - 2, cx + 3, y + h - 1, GOLD);
                g.fill(cx, y + h - 1, cx + 1, y + h, GOLD);
            }
        }
        int limit = Math.min(first + count, book == null ? 0 : book.people().size());
        if (limit <= first) {
            label(g, f, (book == null ? SkillTable.words("loading") : word("no_workers")).getString(),
                    x + 4, y + h + 5, w - 8, DIM);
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
                    r.state().task().free() ? DIM : PALE);
            int mood = r.state().needs().mood();
            g.drawCenteredString(f, Integer.toString(mood), x + grid.mood() + 12, top + 3, tone(mood));
            meter(g, x + grid.mood() + 3, top + h - 5, 18, mood, tone(mood));
            var plan = new WorkPlan(r.state().plan());
            boolean edit = header.mayEdit() && r.held().isEmpty();
            for (int i = 0; i < WORK.length; i++)
                workCell(g, f, x + grid.duty(i), top, grid.col(), h, r, i, plan.rank(WORK[i]), edit,
                        over == j && i == cell || over < first && j == focus && i == selected, compare);
            var outlook = r.state().profile().outlook();
            if (outlook.warning()) g.drawString(f, "!", x + grid.end() + 2, top + 5, WARN, false);
            else if (!outlook.lesson().isEmpty()) g.drawString(f, "+", x + grid.end() + 1, top + 5, GREEN, false);
            if (over == j && dx >= grid.end()) target(g, x + w - 16, top + h / 2, GOLD);
            else if (!edit) icon(g, Items.IRON_BARS, x + w - 16, top + h / 2);
            else if (!r.pin().isEmpty()) icon(g, Items.NAME_TAG, x + w - 16, top + h / 2);
            else if (!r.job().isEmpty()) JobsTab.jobIcon(g, r.job(), x + w - 20, top + 5);
        }
        int displayed = over >= first && over < limit ? over : focus >= first && focus < limit ? focus : first;
        var r = book.people().get(displayed);
        int bottom = y + (count + 1) * h + 2;
        g.fill(x, bottom, x + w, bottom + 1, SEAM);
        var focusText = r.held().isEmpty() ? detail(r, inspect) : SkillTable.words(r.held());
        var thought = thought(r);
        if (inspect < 0 && r.held().isEmpty() && !thought.getString().isBlank()) focusText = thought;
        String note = SkillTable.name(r) + "   " + focusText.getString();
        label(g, f, note, x + 4, bottom + 5, w - 8, GOLD);
        var nums = values(r);
        for (int i = 0; i < nums.length; i++) {
            int a = x + grid.tab(i, nums.length), span = grid.tab(i + 1, nums.length) - grid.tab(i, nums.length);
            icon(g, NEEDS[i], a + 9, bottom + 24);
            int color = tone(i == 5 ? 100 - nums[i] : nums[i]);
            g.drawString(f, Integer.toString(nums[i]), a + 18, bottom + 18, color, false);
            meter(g, a + 18, bottom + 28, span - 22, nums[i], color);
        }
        if (keys && focus >= first && focus < limit)
            g.renderComponentTooltip(f, describe(r, selected, header.mayEdit()), x - 3, y + (focus - first + 1) * h);
        else if (over >= first && over < limit) g.renderComponentTooltip(f, dx >= grid.end()
                ? describe(r, -1, header.mayEdit()) : describe(r, cell, header.mayEdit()), mx, my);
        else if (head) {
            var hint = cell >= 0 ? List.of(word("work." + WORK[cell].id()), word("sort_work"), word("levels"), word("compare_work"))
                    : dx >= grid.end() ? List.of(SkillTable.words("roster", page + 1, pages, header.total()))
                    : List.of(word("view_skills"), word("levels"));
            g.renderComponentTooltip(f, hint, mx, my);
        } else if (in && my >= bottom + 15 && my < bottom + 33) {
            int i = grid.tabAt(dx, nums.length);
            g.renderComponentTooltip(f, List.of(title(r), word("need." + LABELS[i])), mx, my);
        }
    }
}
