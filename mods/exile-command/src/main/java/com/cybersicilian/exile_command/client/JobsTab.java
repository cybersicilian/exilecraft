package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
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
 *   <li>Use + and − to change a trade's posts. Shift-right-click reviews clearing all of them.</li>
 *   <li>Use the pause control to review a staffed trade before it closes. Reopen it with the play control.</li>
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

    private int width, skill;
    private static WorkDirectory.Catalog catalog;
    private final JobFinder finder = new JobFinder(this::filter);

    public static void received(WorkDirectory.Catalog index) {
        if (TacticalView.active) catalog = index;
    }

    JobNetwork.Book page() { return book; }
    WorkDirectory.Catalog directory(java.util.UUID town) {
        return catalog!=null && catalog.town().equals(town) ? catalog : null;
    }
    WorkDirectory.Trade entry(String trade) { finder.bind(book, catalog); return finder.trade(trade); }
    String target() { return focus; }
    void filterSkill(String skill) { finder.toggle(skill); }
    void available(JobNetwork.Row row) {
        if (row.duty()) return;
        focus = row.trade();
        review.cancel();
        selectedTask = null;
        finder.find.blur();
        skills.candidates(book.town(), focus);
    }

    List<JobNetwork.Row> visible() {
        finder.bind(book, catalog);
        return finder.rows(book);
    }

    TableSearch<?> search() { return skills.open() ? skills.filter() : finder.find; }
    SkillsTab crew() { return skills; }

    private void filter() {
        review.cancel();
        intent.reset();
        selectedTask = null;
        var matches = visible();
        if (focusIndex() < 0) focus = matches.isEmpty() ? "" : matches.getFirst().trade();
        screen.townPage.topOfJobs();
        screen.townPage.resumeJob();
        TownInk.announce(List.of(TownInk.word("trade_matches", matches.size())));
    }

    private void reveal(String trade) {
        if (!trade.isEmpty() && finder.find.filtered() && visible().stream().noneMatch(r -> r.trade().equals(trade)))
            finder.find.clear();
        focus = trade;
    }

    void size(int width) {
        this.width = width;
        int extra = Math.max(0, width - 298);
        hands = 88 + extra / 4;
        posts = hands + 33 + extra / 16;
        open = posts + 45;
        tasks = open + 19;
        taskWidth = 12 + extra / 40;
        // Keep the buttons anchored when a filter hides the busiest profession.
        int slots = book.rows().stream().mapToInt(r -> r.tasks().size()).max().orElse(0);
        int end = tasks + taskWidth * slots + 1;
        lack = Math.max(end, width - Math.min(84, 16 + extra / 2));
        skill = Math.min(lack, tasks + Math.max(20, end - tasks));
        if (catalog == null || !catalog.town().equals(book.town()) || lack - skill < 16) skill = lack;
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
        catalog = null;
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
    private com.cybersicilian.exile_command.net.SkillNetwork.Row candidate;
    private final TableIntent<JobNetwork.Row, JobNetwork.Row> intent = new TableIntent<>(r -> r);
    private final StaffingReview review = new StaffingReview();
    private java.util.UUID paintedTown;
    private String selectedTask;

    private void change(StaffingChange change) {
        if (change == null) return;
        if (change.review()) review.ask(change);
        else send(change.order());
    }

    private void confirm(int at) {
        var order = review.finish(book, visible(), at);
        if (order != null) send(order);
        else screen.toast(TownInk.word("pick_again"));
    }

    void forWorker(com.cybersicilian.exile_command.net.SkillNetwork.Row person) {
        review.cancel();
        selectedTask = null;
        candidate = person;
        reveal(person.pin().isEmpty() ? person.job() : person.pin());
    }

    void tick() { if (skills.open()) skills.tick(); }

    boolean resume(java.util.UUID worker) {
        if (worker == null || focusIndex() < 0) return false;
        return skills.resume(book.town(), focus, worker);
    }

    void refresh() {
        if (skills.open()) skills.refresh();
        else ask();
    }

    private void compare(JobNetwork.Row row) {
        if (row.duty()) return;
        review.cancel();
        selectedTask = null;
        focus = row.trade();
        finder.find.blur();
        screen.townPage.topOfJobs();
        skills.open(book.town(), focus, candidate == null ? null : candidate.worker());
    }

    boolean back() {
        if (review.cancel()) return true;
        if (selectedTask != null) { selectedTask = null; return true; }
        if (!skills.close()) return false;
        screen.townPage.resumeJob();
        ask();
        return true;
    }

    void header(int dx) { header(dx, 0); }

    void header(int dx, int button) {
        if (!skills.open() && dx >= 0 && dx < hands) {
            if (button == 0) finder.find.start();
            else if (button == 1) finder.find.clear();
            return;
        }
        if (button != 0) return;
        if (skills.open()) {
            if (skills.header(dx)) {
                screen.townPage.resumeJob();
                ask();
            }
        } else if (cell(dx) == Cell.HANDS) compare();
    }

    private void compare() {
        int i = focusIndex();
        if (i >= 0 && !visible().get(i).duty()) compare(visible().get(i));
        else if (candidate != null || finder.find.filtered() && visible().isEmpty()) screen.toast(TownInk.word("choose_trade"));
        else visible().stream().filter(r -> r.trade().equals("builder")).findFirst()
                .or(() -> visible().stream().filter(r -> !r.duty()).findFirst()).ifPresent(this::compare);
    }

    boolean comparing() { return skills.open(); }

    boolean refreshed() {
        if (skills.open()) return skills.refreshed();
        if (shown == book) return false;
        if (shown != null && !shown.town().equals(book.town())) {
            candidate = null;
            finder.find.clear();
            review.cancel();
            selectedTask = null;
            intent.reset();
        }
        shown = book;
        if (review.expired(book)) {
            review.cancel();
            screen.toast(TownInk.word("pick_again"));
        }
        if (book.changed()) screen.toast(Component.translatable("city.exile_command.jobs_changed"));
        return true;
    }

    boolean key(int key, int first, int visible) {
        if (review.active()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                int index = focusIndex();
                if (TableIntent.selected(index, first, visible, rows())) confirm(index);
                else review.cancel();
                return true;
            }
            review.cancel();
        }
        if (key == GLFW.GLFW_KEY_V) {
            if (skills.open()) back();
            else compare();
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
            var r = visible().get(Math.clamp(at < 0 ? first : at + delta, 0, rows() - 1));
            focus = r.trade();
            selectedTask = null;
            var voice = new ArrayList<Component>();
            voice.add(Component.translatable("jobs.exile_command.access", SkillTable.trade(focus), r.people(), r.posts()));
            if (!finder.skill(r).isBlank()) voice.add(finder.detail(r));
            if (r.closed()) voice.add(Component.translatable("jobs.exile_command.closed"));
            if (!r.lack().isEmpty()) voice.add(lack(r.lack()));
            if (!r.tasks().isEmpty()) voice.add(Component.translatable("jobs.exile_command.tasks_keys"));
            TownInk.announce(voice);
            return true;
        }
        if (!TableIntent.selected(at, first, visible, visible().size())) return false;
        var row = visible().get(at);
        int t = -1;
        if (selectedTask != null) {
            for (int i = 0; i < row.tasks().size(); i++) {
                if (row.tasks().get(i).id().equals(selectedTask)) { t = i; break; }
            }
        }
        switch (key) {
            case GLFW.GLFW_KEY_S -> finder.toggle(finder.skill(row));
            case GLFW.GLFW_KEY_LEFT_BRACKET, GLFW.GLFW_KEY_RIGHT_BRACKET -> {
                if (row.tasks().isEmpty()) return true;
                int next = key == GLFW.GLFW_KEY_RIGHT_BRACKET ? t + 1 : t < 0 ? -1 : t - 1;
                t = Math.floorMod(next, row.tasks().size());
                selectedTask = row.tasks().get(t).id();
                TownInk.announce(tip(row, Cell.TASK, tasks + t * taskWidth));
            }
            case GLFW.GLFW_KEY_SPACE -> {
                if (t >= 0) click(at, tasks + t * taskWidth, 0);
                else screen.toast(Component.translatable("jobs.exile_command.tasks_keys"));
            }
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> click(at, open - 7, 0);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> click(at, posts, 1);
            case GLFW.GLFW_KEY_X -> click(at, open, 0);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (!row.closed() && !row.lack().isEmpty()) click(at, lack, 0);
                else if (!row.duty()) compare(row);
            }
            default -> { return false; }
        }
        return true;
    }

    void focus(String trade) {
        review.cancel();
        selectedTask = null;
        skills.close();
        reveal(trade);
    }

    void clearFocus() {
        review.cancel();
        selectedTask = null;
        if (skills.open()) skills.unfocus();
        else focus = "";
    }

    void leave() {
        finder.find.blur();
        review.cancel();
        selectedTask = null;
        skills.close();
        candidate = null;
        intent.reset();
    }

    int focusIndex() {
        if (skills.open()) return skills.index();
        if (!focus.isEmpty()) {
            for (int i = 0; i < rows(); i++) if (visible().get(i).trade().equals(focus)) return i;
        }
        return -1;
    }

    int rows() {
        return skills.open() ? skills.rows() : visible().size();
    }

    private static void send(JobNetwork.Order order) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(order);
    }

    /** What a point on a row is over. */
    private enum Cell { NAME, HANDS, POSTS, OPEN, TASK, SKILL, LACK, NONE }

    private Cell cell(int dx) {
        if (dx < 0) return Cell.NONE;
        if (dx < hands) return Cell.NAME;
        if (dx < posts) return Cell.HANDS;
        if (dx < open) return Cell.POSTS;
        if (dx < tasks) return Cell.OPEN;
        if (dx < skill) return Cell.TASK;
        if (dx < lack) return Cell.SKILL;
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
        if (index < 0 || index >= visible().size() || button > 1) return;
        JobNetwork.Row row = visible().get(index);
        if (!book.town().equals(paintedTown) || !intent.accept(index, row)) {
            review.cancel();
            screen.toast(TownInk.word("pick_again"));
            return;
        }
        if (review.active()) {
            if (button == 0 && StaffingChange.confirm(dx, width)) confirm(index);
            else review.cancel();
            return;
        }
        selectedTask = null;
        focus = row.trade();
        if (button == 0 && !row.duty() && (cell(dx) == Cell.HANDS || cell(dx) == Cell.NAME && (candidate != null || screen.selected.isEmpty()))) {
            compare(row);
            return;
        }
        if (cell(dx) == Cell.SKILL) {
            if (button == 0) finder.toggle(finder.skill(row));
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
                followRequirement(row);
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
            case POSTS -> change(StaffingChange.adjust(book, row, dx - posts, button, shift));
            case OPEN -> { if (left) change(StaffingChange.toggle(book, row)); }
            case TASK -> {
                int t = task(row, dx);
                if (left && t >= 0 && !row.closed()) {
                    JobNetwork.Task task = row.tasks().get(t);
                    selectedTask = task.id();
                    send(new JobNetwork.Order(JobNetwork.Act.TASK, task.id(), task.off() ? 0 : 1, List.of(), book.town(), task.off() ? 1 : 0));
                }
            }
            default -> { }
        }
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int cx, int y, int w, int rowH, int scroll, int maxRows, int mouseX, int mouseY) {
        if (skills.open()) {
            skills.size(new TownGrid(w));
            skills.render(g, font, cx, y, w, rowH, scroll, maxRows, mouseX, mouseY);
            return;
        }
        size(w);
        g.fill(cx, y, cx + w, y + rowH - 1, HEAD);
        if (finder.find.typing() || finder.find.filtered()) g.fill(cx, y, cx + hands, y + rowH - 1, TownInk.SELECT);
        TownInk.label(g, font, finder.find.title(Component.translatable("jobs.exile_command.col.trade").getString()),
                cx + 4, y + 5, hands - 7, GOLD);
        g.drawCenteredString(font, TownInk.word("crew"), cx + (hands + posts) / 2, y + 5, GOLD);
        g.drawCenteredString(font, Component.translatable("jobs.exile_command.col.posts"),
                cx + (posts + open) / 2, y + 5, GOLD);
        if (skill - tasks >= 37)
            g.drawString(font, Component.translatable("jobs.exile_command.col.tasks"), cx + tasks, y + 5, GOLD);
        else CivicGlyph.JOBS.draw(g, cx + tasks + 3, y + 3);
        if (candidate != null) {
            TownInk.label(g, font, SkillTable.name(candidate), cx + skill + 1, y + 5, w - skill - 4, GOLD);
        } else if (skill < lack) {
            if (lack - skill >= 40) TownInk.label(g, font, TownInk.word("skill_col").getString(),
                    cx + skill + 2, y + 5, lack - skill - 4, GOLD);
            else CivicGlyph.SKILLS.draw(g, cx + skill + 1, y + 3);
            if (w - lack >= 38) TownInk.label(g, font, TownInk.word("need_col").getString(),
                    cx + lack + 1, y + 5, w - lack - 2, GOLD);
            else CivicGlyph.ROOMS.draw(g, cx + lack + 1, y + 3);
        } else if (book.jobless() >= 0 && (!book.mayEdit() || book.jobless() > 0)) {
            var note = book.mayEdit() ? TownInk.word("unposted", book.jobless()) : SkillTable.words("readonly");
            TownInk.label(g, font, note.getString(), cx + tasks + 41, y + 5, w - tasks - 44, DIM);
        }
        List<JobNetwork.Row> rows = visible();
        int overRow = mouseX < cx || mouseX >= cx + w ? -1 : TableIntent.at(scroll, maxRows, rowH, mouseY - y - rowH);
        paintedTown = book.town();
        intent.paint(rows, scroll, maxRows, overRow, mouseX, mouseY);
        if (rows.isEmpty()) {
            String key = book.jobless() < 0 ? "town_page.exile_command.no_town" : "jobs.exile_command.none";
            g.drawString(font, finder.find.filtered() ? TownInk.word("trade_empty") : Component.translatable(key),
                    cx + 4, y + rowH + 4, DIM);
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
            if (review.draw(g, font, cx, ry, w, rowH, hands, r, i, hov ? dx : -1)) {
                if (hov) tip = review.details();
                continue;
            }
            if (over == Cell.HANDS && !r.duty()) g.fill(cx + hands, ry, cx + posts, ry + rowH - 1, HOVER);
            // A pin can already belong to a working hand. Count only actual appointments.
            String staff = Integer.toString(r.people());
            int mark = r.pinned() > 0 ? 9 : 0;
            int space = posts - hands - mark;
            TownInk.label(g, font, staff, cx + hands + Math.max(1, (space - font.width(staff)) / 2),
                    ry + 5, space - 1, ink);
            if (mark > 0) TownInk.pin(g, cx + posts - 9, ry + 4);
            if (r.duty()) {
                g.drawCenteredString(font, "—", cx + posts + 22, ry + 5, DIM);
            } else {
                if (!r.closed() && book.mayEdit()) {
                    for (int j = 0; j < 2; j++) {
                        int a = cx + posts + j * StaffingChange.PLUS;
                        boolean hot = over == Cell.POSTS && mouseX >= a && mouseX < a + StaffingChange.POST_BUTTON;
                        g.fill(a, ry + 2, a + StaffingChange.POST_BUTTON, ry + rowH - 2, hot ? TownInk.SELECT : TownInk.HEAD);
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
                if (focus.equals(r.trade()) && task.id().equals(selectedTask))
                    g.renderOutline(tx - 1, ry + 1, taskWidth, rowH - 3, GOLD);
                if (task.off() || r.closed()) g.fill(tx - 1, ry + 7, tx + 9, ry + 9, STRUCK);
            }

            var specialty = finder.skill(r);
            if (skill < lack && !specialty.isEmpty()) {
                if (over == Cell.SKILL) g.fill(cx + skill, ry, cx + lack, ry + rowH - 1, HOVER);
                String name = SkillTable.skill(specialty).getString();
                int room = lack - skill, text = font.width(name);
                // Keep the whole name where it fits. The icon, tooltip and narration cover narrow columns.
                if (text + 19 <= room || text + 4 > room)
                    SkillTable.heading(g, font, specialty, cx + skill + 8, ry, 16);
                if (text + 4 <= room)
                    g.drawString(font, name, cx + skill + (text + 19 <= room ? 17 : 2), ry + 5, TEXT, false);
            }
            if (!r.closed() && !r.lack().isEmpty() && (active || hov || finder.find.filtered())) {
                if (w - lack >= 44) TownInk.label(g, font, missing(r.lack()), cx + lack + 1, ry + 5,
                        w - lack - 2, active ? WARN : DIM);
                else TownInk.icon(g, r.lack().startsWith("no_room:") ? net.minecraft.world.item.Items.OAK_DOOR
                        : net.minecraft.world.item.Items.MAP, cx + lack + 8, ry + 9);
            }
            if (hov) tip = tip(r, over, dx);
        }
        if (tip != null && !tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
        else if (mouseX >= cx && mouseX < cx + hands && mouseY >= y && mouseY < y + rowH)
            g.renderComponentTooltip(font, List.of(TownInk.word("trade_find"), TownInk.word("trade_matches", rows.size()),
                    TownInk.word("filter_clear")), mouseX, mouseY);
        else if (mouseX >= cx && mouseX < cx + w && mouseY >= y && mouseY < y + rowH)
            g.renderComponentTooltip(font, List.of(Component.translatable("city.exile_command.job_keys"),
                    SkillTable.words("hint"), Component.translatable("jobs.exile_command.tasks_keys"),
                    Component.translatable("city.exile_command.job_plan")), mouseX, mouseY);
    }

    /** Words on hover: the row's trade, and how the cell under the pointer answers clicks. */
    private List<Component> tip(JobNetwork.Row r, Cell over, int dx) {
        List<Component> tip = new ArrayList<>();
        Component trade = Component.translatable("exile_commons.trade." + r.trade());
        if (!finder.skill(r).isBlank() && (over == Cell.NAME || over == Cell.SKILL)) {
            tip.add(finder.detail(r));
            tip.add(TownInk.word("same_skill", SkillTable.skill(finder.skill(r))));
        }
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
    void followRequirement(JobNetwork.Row row) {
        String[] need = row.lack().split(":");
        if (need.length < 2 || need[1].isBlank() || row.closed() || !book.rows().contains(row)) return;
        if (need[0].equals("no_room")) screen.stamps.forRoom(need[1]);
        else if (need[0].equals("no_district")) DistrictKind.of(need[1]).ifPresent(screen.districts::forJob);
    }

    static String missing(String lack) {
        var words = lack.split(":");
        if (words.length < 2 || words[1].isEmpty()) return lack(lack).getString();
        String id = words[1];
        if (words[0].equals("no_district")) return Component.translatable("district.exile_command." + id).getString();
        return Component.translatableWithFallback("room.exile_commons." + id,
                id.substring(0,1).toUpperCase(Locale.ROOT)+id.substring(1).replace('_',' ')).getString();
    }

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
