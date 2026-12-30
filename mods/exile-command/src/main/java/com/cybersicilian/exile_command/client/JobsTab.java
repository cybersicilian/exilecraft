package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile.rules.district.DistrictKind;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The town page's Jobs tab (docs/townsfolk-jobs.md): one row per trade, with who works it, the posts the town keeps at
 * it, whether it is open, and its tasks, each an icon with the goods it gives on hover.
 * <ul>
 *   <li>Click a row's posts to keep one more person at the trade; right-click for one fewer, shift-right-click for none.</li>
 *   <li>Click its lamp to close the trade (its people are let go and nobody takes it) or open it again.</li>
 *   <li>Click a task to stop it for the whole town, or start it again.</li>
 *   <li>With townsfolk selected in the view, click a row's name to pin them to that trade; shift-click lets the
 *       selected go back to the job market.</li>
 * </ul>
 * Every order is answered with the town's sheets, so the table shows what the server holds.
 */
public final class JobsTab {
    /** Column starts, from the body's left edge. */
    private static final int X_NAME = 12, X_HANDS = 104, X_POSTS = 132, X_OPEN = 160, X_TASKS = 182, X_LACK = 284;
    private static final int TASK_W = 12;
    private static final int HEAD = 0xFF2A2218, LINE = 0x30FFFFFF, HOVER = 0x28FFFFFF, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A,
            GOLD = 0xFFFFD27F, GOOD = 0xFF55DD55, WARN = 0xFFFFB030, BAD = 0xFFFF6050, STRUCK = 0xC0FF6050;

    private static JobNetwork.Book book = JobNetwork.Book.NONE;

    private final TacticalScreen screen;
    private final SkillsTab skills;

    JobsTab(TacticalScreen screen) {
        this.screen = screen;
        this.skills = new SkillsTab(screen);
    }

    /** The server's sheets, kept while a view is open. */
    public static void received(JobNetwork.Book msg) {
        if (TacticalView.active) book = msg;
    }

    public static void received(com.cybersicilian.exile_command.net.SkillNetwork.Book msg) {
        if (TacticalView.active) SkillsTab.received(msg);
    }

    /** The view closed: forget the town's sheets. */
    static void end() {
        book = JobNetwork.Book.NONE;
        SkillsTab.end();
    }

    /** Asks the server for the town's sheets (the tab was opened). */
    static void ask() {
        send(JobNetwork.Order.ask());
    }

    private String focus = "";
    private JobNetwork.Book shown;

    void refresh() {
        if (skills.open()) skills.refresh();
        else ask();
    }

    private void compare(JobNetwork.Row row) {
        if (row.duty()) return;
        focus = row.trade();
        screen.townPage.topOfJobs();
        skills.open(book.town(), focus);
    }

    boolean back() {
        if (!skills.close()) return false;
        screen.townPage.resumeJob();
        ask();
        return true;
    }

    void header(int dx) {
        if (skills.open()) {
            if (skills.header(dx)) {
                screen.townPage.resumeJob();
                ask();
            }
        } else if (cell(dx) == Cell.HANDS) compare();
    }

    private void compare() {
        int i = focusIndex();
        if (i >= 0 && !book.rows().get(i).duty()) compare(book.rows().get(i));
        else book.rows().stream().filter(r -> r.trade().equals("builder")).findFirst()
                .or(() -> book.rows().stream().filter(r -> !r.duty()).findFirst()).ifPresent(this::compare);
    }

    boolean comparing() { return skills.open(); }

    boolean refreshed() {
        if (skills.open()) return skills.refreshed();
        if (shown == book) return false;
        shown = book;
        if (book.changed()) screen.toast(Component.translatable("city.exile_command.jobs_changed"));
        return true;
    }

    boolean key(int key, int first, int visible) {
        if (key == GLFW.GLFW_KEY_V) {
            if (!back()) compare();
            return true;
        }
        if (skills.open()) return skills.key(key, first, visible);
        if (key == GLFW.GLFW_KEY_R) { ask(); return true; }
        int delta = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        if (rows() == 0) return false;
        int at = focusIndex();
        if (delta != 0) {
            focus = book.rows().get(Math.clamp(at < 0 ? first : at + delta, 0, rows() - 1)).trade();
            return true;
        }
        if (at < 0 || at < first || at >= first + visible) return false;
        switch (key) {
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> click(at, X_POSTS, 0);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> click(at, X_POSTS, 1);
            case GLFW.GLFW_KEY_X -> click(at, X_OPEN, 0);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> click(at, X_LACK, 0);
            default -> { return false; }
        }
        return true;
    }

    void focus(String trade) {
        skills.close();
        focus = trade;
        ask();
    }

    void clearFocus() {
        if (skills.open()) skills.unfocus();
        else focus = "";
    }

    void leave() { skills.close(); focus = ""; }

    int focusIndex() {
        if (skills.open()) return skills.index();
        if (!focus.isEmpty()) {
            for (int i = 0; i < rows(); i++) if (book.rows().get(i).trade().equals(focus)) return i;
        }
        return -1;
    }

    int rows() {
        return skills.open() ? skills.rows() : book.rows().size();
    }

    private static void send(JobNetwork.Order order) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(order);
    }

    /** What a point on a row is over. */
    private enum Cell { NAME, HANDS, POSTS, OPEN, TASK, LACK, NONE }

    private static Cell cell(int dx) {
        if (dx < 0) return Cell.NONE;
        if (dx < X_HANDS) return Cell.NAME;
        if (dx < X_POSTS) return Cell.HANDS;
        if (dx < X_OPEN) return Cell.POSTS;
        if (dx < X_TASKS) return Cell.OPEN;
        if (dx < X_LACK) return Cell.TASK;
        return Cell.LACK;
    }

    /** The task under {@code dx} on {@code row}, or -1. */
    private static int task(JobNetwork.Row row, int dx) {
        int i = (dx - X_TASKS) / TASK_W;
        return dx >= X_TASKS && i < row.tasks().size() ? i : -1;
    }

    /** A click on row {@code index}, {@code dx} from the body's left edge. */
    void click(int index, int dx, int button) {
        if (skills.open()) {
            skills.click(index, dx, button);
            return;
        }
        if (index < 0 || index >= book.rows().size() || button > 1) return;
        JobNetwork.Row row = book.rows().get(index);
        focus = row.trade();
        if (button == 0 && !row.duty() && (cell(dx) == Cell.HANDS || cell(dx) == Cell.NAME && screen.selected.isEmpty())) {
            compare(row);
            return;
        }
        if (!book.mayEdit() && cell(dx) != Cell.LACK) {
            screen.toast(Component.translatable("city.exile_command.rank"));
            return;
        }
        boolean left = button == 0, shift = Screen.hasShiftDown();
        switch (cell(dx)) {
            case LACK -> {
                if (!left || row.lack().isEmpty()) return;
                String[] need = row.lack().split(":");
                if (need.length < 2) return;
                if (need[0].equals("no_room")) screen.stamps.forRoom(need[1]);
                else if (need[0].equals("no_district")) DistrictKind.of(need[1]).ifPresent(screen.districts::forJob);
            }
            case NAME -> {
                if (!left) return;
                List<Integer> units = new ArrayList<>(screen.selected);
                if (units.isEmpty()) {
                    screen.toast(Component.translatable("jobs.exile_command.select_first"));
                    return;
                }
                if (units.size() > JobNetwork.MAX_UNITS) units = units.subList(0, JobNetwork.MAX_UNITS);
                send(new JobNetwork.Order(JobNetwork.Act.PIN, shift ? "" : row.trade(), 0, units, book.town(), 0));
            }
            case POSTS -> {
                if (row.duty() || row.closed()) return;
                int posts = left ? row.posts() + 1 : shift ? 0 : Math.max(0, row.posts() - 1);
                if (posts != row.posts()) send(new JobNetwork.Order(JobNetwork.Act.POSTS, row.trade(), posts, List.of(), book.town(), row.posts()));
            }
            case OPEN -> {
                if (left && !row.duty()) send(new JobNetwork.Order(JobNetwork.Act.CLOSE, row.trade(), row.closed() ? 0 : 1, List.of(), book.town(), row.closed() ? 1 : 0));
            }
            case TASK -> {
                int t = task(row, dx);
                if (left && t >= 0) {
                    JobNetwork.Task task = row.tasks().get(t);
                    send(new JobNetwork.Order(JobNetwork.Act.TASK, task.id(), task.off() ? 0 : 1, List.of(), book.town(), task.off() ? 1 : 0));
                }
            }
            default -> { }
        }
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int cx, int y, int w, int rowH, int scroll, int maxRows, int mouseX, int mouseY) {
        if (skills.open()) {
            skills.render(g, font, cx, y, w, rowH, scroll, maxRows, mouseX, mouseY);
            return;
        }
        g.fill(cx, y, cx + w, y + rowH - 1, HEAD);
        g.drawString(font, Component.translatable("jobs.exile_command.col.trade"), cx + 3, y + 4, GOLD);
        g.drawString(font, SkillTable.words("title"), cx + X_HANDS, y + 4, GOLD);
        g.drawString(font, Component.translatable("jobs.exile_command.col.posts"), cx + X_POSTS, y + 4, GOLD);
        g.drawString(font, Component.translatable("jobs.exile_command.col.tasks"), cx + X_TASKS, y + 4, GOLD);
        if (!book.mayEdit() && book.jobless() >= 0) {
            g.drawString(font, "View Only", cx + w - 53, y + 4, DIM);
        } else if (book.jobless() > 0) {
            String idle = Component.translatable("jobs.exile_command.jobless", book.jobless()).getString();
            g.drawString(font, idle, cx + w - 3 - font.width(idle), y + 4, WARN);
        }
        List<JobNetwork.Row> rows = book.rows();
        if (rows.isEmpty()) {
            String key = book.jobless() < 0 ? "town_page.exile_command.no_town" : "jobs.exile_command.none";
            g.drawString(font, Component.translatable(key), cx + 4, y + rowH + 4, DIM);
            return;
        }
        List<Component> tip = null;
        int end = Math.min(rows.size(), scroll + maxRows);
        for (int i = scroll; i < end; i++) {
            JobNetwork.Row r = rows.get(i);
            int ry = y + rowH * (i - scroll + 1);
            boolean hov = mouseX >= cx && mouseX < cx + w && mouseY >= ry && mouseY < ry + rowH;
            int dx = mouseX - cx;
            Cell over = hov ? cell(dx) : Cell.NONE;
            g.fill(cx, ry + rowH - 1, cx + w, ry + rowH, LINE);
            if (r.trade().equals(focus)) g.renderOutline(cx, ry, w, rowH, GOLD);
            int ink = r.closed() ? DIM : r.people() > 0 ? TEXT : DIM;

            if (over == Cell.NAME) g.fill(cx, ry, cx + X_HANDS - 2, ry + rowH - 1, HOVER);
            icon(g, r.icon(), cx + 2, ry + 4);
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("exile_commons.trade." + r.trade()).getString(), X_HANDS - X_NAME - 4),
                    cx + X_NAME, ry + 4, ink);

            if (over == Cell.HANDS && !r.duty()) g.fill(cx + X_HANDS, ry, cx + X_POSTS, ry + rowH - 1, HOVER);
            g.drawString(font, Integer.toString(r.people()), cx + X_HANDS, ry + 4, ink);
            if (r.pinned() > 0) g.drawString(font, "+" + r.pinned(), cx + X_HANDS + font.width(Integer.toString(r.people())) + 2, ry + 4, GOLD);

            if (over == Cell.POSTS && !r.duty() && !r.closed()) g.fill(cx + X_POSTS - 2, ry, cx + X_OPEN - 2, ry + rowH - 1, HOVER);
            String posts = r.duty() ? "*" : r.posts() > 0 ? Integer.toString(r.posts()) : "-";
            g.drawString(font, posts, cx + X_POSTS, ry + 4, r.duty() ? DIM : r.posts() > r.people() ? WARN : r.posts() > 0 ? GOLD : DIM);

            if (!r.duty()) {
                if (over == Cell.OPEN) g.fill(cx + X_OPEN - 2, ry, cx + X_TASKS - 2, ry + rowH - 1, HOVER);
                g.drawString(font, r.closed() ? "×" : "✔", cx + X_OPEN + 2, ry + 4, r.closed() ? BAD : GOOD);
            }

            for (int t = 0; t < r.tasks().size(); t++) {
                JobNetwork.Task task = r.tasks().get(t);
                int tx = cx + X_TASKS + t * TASK_W;
                if (over == Cell.TASK && task(r, dx) == t) g.fill(tx - 1, ry, tx + TASK_W - 1, ry + rowH - 1, HOVER);
                icon(g, task.icon(), tx, ry + 4);
                if (task.off() || r.closed()) g.fill(tx - 1, ry + 7, tx + 9, ry + 9, STRUCK);
            }

            if (!r.lack().isEmpty()) g.drawString(font, "!", cx + X_LACK + 4, ry + 4, WARN);
            if (hov) tip = tip(r, over, dx);
        }
        if (tip != null && !tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
        else if (mouseX >= cx && mouseX < cx + w && mouseY >= y && mouseY < y + rowH)
            g.renderComponentTooltip(font, List.of(Component.translatable("city.exile_command.job_keys"),
                    SkillTable.words("hint"), Component.translatable("city.exile_command.job_plan")), mouseX, mouseY);
    }

    /** Words on hover: the row's trade, and how the cell under the pointer answers clicks. */
    private List<Component> tip(JobNetwork.Row r, Cell over, int dx) {
        List<Component> tip = new ArrayList<>();
        Component trade = Component.translatable("exile_commons.trade." + r.trade());
        switch (over) {
            case NAME -> {
                tip.add(trade);
                if (!r.duty()) tip.add(screen.selected.isEmpty() ? SkillTable.words("hint")
                        : Component.translatable("jobs.exile_command.pin_click", screen.selected.size()));
            }
            case HANDS -> {
                tip.add(Component.translatable("jobs.exile_command.hands", r.people()));
                if (!r.duty()) tip.add(SkillTable.words("hint"));
                if (r.pinned() > 0) tip.add(Component.translatable("jobs.exile_command.pinned", r.pinned()));
            }
            case POSTS -> tip.add(Component.translatable(r.duty() ? "jobs.exile_command.duty"
                    : r.closed() ? "jobs.exile_command.closed" : "jobs.exile_command.posts_click", r.posts()));
            case OPEN -> {
                if (!r.duty()) tip.add(Component.translatable(r.closed() ? "jobs.exile_command.closed" : "jobs.exile_command.open"));
            }
            case TASK -> {
                int t = task(r, dx);
                if (t >= 0) {
                    JobNetwork.Task task = r.tasks().get(t);
                    tip.add(Component.translatable("work_goal.exile_command." + task.id()));
                    for (String good : task.yields()) {
                        tip.add(Component.translatable("jobs.exile_command.gives", Component.translatable("exile_commons.good." + good)));
                    }
                    tip.add(Component.translatable(task.off() ? "jobs.exile_command.task_off" : "jobs.exile_command.task_on"));
                }
            }
            case LACK -> {
                if (!r.lack().isEmpty()) {
                    tip.add(lack(r.lack()));
                    tip.add(Component.translatable("city.exile_command.job_plan"));
                }
            }
            default -> { }
        }
        return tip;
    }

    /** A lack's words: {@code no_room:<room>[:<building>]} (the building an outline raises for the trade) or {@code no_district:<kind>}. */
    private static Component lack(String lack) {
        String[] parts = lack.split(":");
        String kind = parts[0], what = parts.length > 1 ? parts[1] : "";
        if (kind.equals("no_district")) {
            return Component.translatable("jobs.exile_command.no_district", Component.translatable("district.exile_command." + what));
        }
        String room = what.isEmpty() ? "" : what.substring(0, 1).toUpperCase(Locale.ROOT) + what.substring(1).replace('_', ' ');
        if (parts.length > 2) {
            return Component.translatable("jobs.exile_command.no_building", room, Component.translatable("commission.exile_command.kind." + parts[2]));
        }
        return Component.translatable("jobs.exile_command.no_room", room);
    }

    static void jobIcon(GuiGraphics g, String trade, int x, int y) {
        for (var row : book.rows()) if (row.trade().equals(trade)) {
            icon(g, row.icon(), x, y);
            return;
        }
    }

    /** An item id drawn small; nothing when it names no item. */
    private static void icon(GuiGraphics g, String id, int x, int y) {
        ResourceLocation rl = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) DefenceIcons.small(g, new ItemStack(BuiltInRegistries.ITEM.get(rl)), x, y);
    }
}
