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
    private static final int X_NAME = 16;
    private int hands = 88, posts = 121, open = 166, tasks = 185, lack = 282, taskWidth = 12;

    void size(int width) {
        int extra = Math.max(0, width - 298);
        hands = 88 + extra / 4;
        posts = hands + 33 + extra / 16;
        open = posts + 45;
        tasks = open + 19;
        taskWidth = 12 + extra / 40;
        lack = tasks + taskWidth * JobNetwork.MAX_TASKS + 1;
    }
    private static final int HEAD = TownInk.HEAD, LINE = TownInk.RULE, HOVER = 0x28FFFFFF, TEXT = TownInk.INK, DIM = TownInk.DIM,
            GOLD = TownInk.GOLD, GOOD = TownInk.GREEN, WARN = TownInk.WARN, BAD = 0xFFFF6050, STRUCK = 0xC0FF6050;

    private static JobNetwork.Book book = JobNetwork.Book.NONE;

    private final TacticalScreen screen;
    private final SkillsTab skills;

    JobsTab(TacticalScreen screen) {
        this.screen = screen;
        this.skills = new SkillsTab(screen);
    }

    /** The server's sheets, kept while a view is open. */
    public static void received(JobNetwork.Book msg) {
        if (!TacticalView.active) return;
        // Keep rows under the pointer while confirmations arrive. Order the first sheet by actual commitments.
        var positions = new java.util.HashMap<String, Integer>();
        if (book.town().equals(msg.town()))
            for (int i = 0; i < book.rows().size(); i++) positions.put(book.rows().get(i).trade(), i);
        var rows = msg.rows().stream().sorted(java.util.Comparator.comparingInt((JobNetwork.Row row) ->
                positions.getOrDefault(row.trade(), JobNetwork.MAX_ROWS + (row.posts() > 0 || row.pinned() > 0 ? 0
                        : row.people() > 0 ? 1 : 2)))).toList();
        book = new JobNetwork.Book(msg.town(), msg.jobless(), rows, msg.mayEdit(), msg.changed(), msg.pinVersion());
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

    static java.util.Optional<java.util.UUID> town() {
        return book.jobless() >= 0 ? java.util.Optional.of(book.town()) : java.util.Optional.empty();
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
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> click(at, open - 7, 0);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> click(at, posts, 1);
            case GLFW.GLFW_KEY_X -> click(at, open, 0);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> click(at, lack, 0);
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

    private Cell cell(int dx) {
        if (dx < 0) return Cell.NONE;
        if (dx < hands) return Cell.NAME;
        if (dx < posts) return Cell.HANDS;
        if (dx < open) return Cell.POSTS;
        if (dx < tasks) return Cell.OPEN;
        if (dx < lack) return Cell.TASK;
        return Cell.LACK;
    }

    /** The task under {@code dx} on {@code row}, or -1. */
    private int task(JobNetwork.Row row, int dx) {
        int i = (dx - tasks) / taskWidth;
        return dx >= tasks && i < row.tasks().size() ? i : -1;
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
                send(new JobNetwork.Order(JobNetwork.Act.PIN, shift ? "" : row.trade(), 0, units, book.town(), book.pinVersion()));
            }
            case POSTS -> {
                if (row.duty() || row.closed()) return;
                boolean remove = !left || dx < posts + 14;
                int target = remove ? shift ? 0 : Math.max(0, row.posts() - 1) : row.posts() + 1;
                if (target != row.posts()) send(new JobNetwork.Order(JobNetwork.Act.POSTS, row.trade(), target, List.of(), book.town(), row.posts()));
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
        size(w);
        g.fill(cx, y, cx + w, y + rowH - 1, HEAD);
        TownInk.label(g, font, Component.translatable("jobs.exile_command.col.trade").getString(),
                cx + 4, y + 5, hands - 7, GOLD);
        g.drawCenteredString(font, TownInk.word("crew"), cx + (hands + posts) / 2, y + 5, GOLD);
        g.drawCenteredString(font, Component.translatable("jobs.exile_command.col.posts"),
                cx + (posts + open) / 2, y + 5, GOLD);
        g.drawString(font, Component.translatable("jobs.exile_command.col.tasks"), cx + tasks, y + 5, GOLD);
        if (book.jobless() >= 0 && (!book.mayEdit() || book.jobless() > 0)) {
            var note = book.mayEdit() ? TownInk.word("unposted", book.jobless()) : SkillTable.words("readonly");
            TownInk.label(g, font, note.getString(), cx + tasks + 41, y + 5, w - tasks - 44, DIM);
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
            boolean active = r.posts() > 0 || r.people() > 0 || r.pinned() > 0;
            TownInk.row(g, cx, ry, w, rowH - 1, i, hov, r.trade().equals(focus));
            int ink = r.closed() || !active ? DIM : TEXT;
            icon(g, r.icon(), cx + 4, ry + 5);
            TownInk.label(g, font, Component.translatable("exile_commons.trade." + r.trade()).getString(),
                    cx + X_NAME, ry + 5, hands - X_NAME - 4, ink);
            if (over == Cell.HANDS && !r.duty()) g.fill(cx + hands, ry, cx + posts, ry + rowH - 1, HOVER);
            String staff = r.pinned() > 0 ? r.people() + "+" + r.pinned() : Integer.toString(r.people());
            int staffWidth = font.width(staff);
            TownInk.label(g, font, staff, cx + hands + Math.max(1, (posts - hands - staffWidth) / 2),
                    ry + 5, posts - hands - 1, r.pinned() > 0 ? GOLD : ink);
            if (r.duty()) {
                g.drawCenteredString(font, "—", cx + posts + 22, ry + 5, DIM);
            } else {
                if (!r.closed() && book.mayEdit()) {
                    for (int j = 0; j < 2; j++) {
                        int a = cx + posts + j * 31;
                        boolean hot = over == Cell.POSTS && mouseX >= a && mouseX < a + 14;
                        g.fill(a, ry + 2, a + 14, ry + rowH - 2, hot ? TownInk.SELECT : TownInk.HEAD);
                        g.drawCenteredString(font, j > 0 ? "+" : "−", a + 7, ry + 5, j == 0 && r.posts() == 0 ? DIM : GOLD);
                    }
                }
                g.drawCenteredString(font, Integer.toString(r.posts()), cx + posts + 22, ry + 5,
                        r.posts() > r.people() && !r.closed() ? WARN : ink);
                if (over == Cell.OPEN) g.fill(cx + open, ry, cx + tasks - 1, ry + rowH - 1, HOVER);
                if (r.closed() || active || over == Cell.OPEN) {
                    if (r.closed()) g.drawCenteredString(font, "▶", cx + open + 9, ry + 5, GOLD);
                    else {
                        g.fill(cx + open + 6, ry + 6, cx + open + 8, ry + 12, DIM);
                        g.fill(cx + open + 10, ry + 6, cx + open + 12, ry + 12, DIM);
                    }
                }
            }

            for (int t = 0; t < r.tasks().size(); t++) {
                JobNetwork.Task task = r.tasks().get(t);
                int tx = cx + tasks + t * taskWidth;
                if (over == Cell.TASK && task(r, dx) == t) g.fill(tx - 1, ry, tx + taskWidth - 1, ry + rowH - 1, HOVER);
                icon(g, task.icon(), tx, ry + 4);
                if (task.off() || r.closed()) g.fill(tx - 1, ry + 7, tx + 9, ry + 9, STRUCK);
            }

            if (!r.closed() && !r.lack().isEmpty() && (active || hov)) {
                if (w - lack >= 44) TownInk.label(g, font, lack(r.lack()).getString(), cx + lack + 1, ry + 5,
                        w - lack - 2, active ? WARN : DIM);
                else TownInk.icon(g, r.lack().startsWith("no_room:") ? net.minecraft.world.item.Items.OAK_DOOR
                        : net.minecraft.world.item.Items.MAP, cx + lack + 8, ry + 9);
            }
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
