package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory;
import com.cybersicilian.exile_command.net.SkillNetwork.*;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A comparison inside Jobs. Keep the trade and the focused resident across a live resort. */
final class SkillsTab {
    private static SkillsTab active;
    private static int serial;
    private final TacticalScreen screen;
    private Query query;
    private Book book;
    private UUID focus;
    private final RosterBar bar = new RosterBar(this::filterChanged);
    private int wait;
    private boolean queryChanged, pinning;
    private UUID sought;

    private static boolean supported() {
        var c = Minecraft.getInstance().getConnection();
        return c != null && c.hasChannel(WorkDirectory.Find.TYPE);
    }

    RosterBar bar() { return open() && supported() ? bar : null; }
    TableSearch<?> filter() { return bar() == null ? null : bar.find; }
    Book sheet() { return book; }
    boolean busy() { return pending || queryChanged; }
    boolean noMatches() { return bar.filtered() && book != null && book.people().isEmpty() && !busy(); }

    private void filterChanged() {
        if (!open()) return;
        wait = bar.find.typing() ? 3 : 0;
        queryChanged = true;
        intent.reset();
        search = null;
        focus = null;
        keyboard = false;
        screen.townPage.topOfJobs();
        tick();
    }

    /** Coalesce typing while never discarding the acknowledgment of an earlier edit. */
    void tick() {
        if (!open() || !queryChanged || pending || wait > 0 && --wait > 0) return;
        queryChanged = false;
        query = new Query(query.town(), query.trade(), query.group(), query.sort(), 0, query.work());
        book = null;
        refresh();
    }

    private RosterSearch search;
    private int column, pointerX, pointerY;
    private boolean pending, reveal, keyboard, matrix;
    private record Assignment(UUID worker, String job, String pin, String held, int plan) {
        Assignment(Row person) {
            this(person.worker(), person.job(), person.pin(), person.held(), person.state().plan());
        }
    }
    private final TableIntent<Row, Assignment> intent = new TableIntent<>(Assignment::new);
    private enum View { WORK, LEVELS, NEEDS, SKILLS }
    private boolean posting, levels, needs;
    private View drawn;
    private int need;
    private String workSort = "";
    private int job;
    private TownGrid grid = new TownGrid(298);

    SkillsTab(TacticalScreen screen) { this.screen = screen; }

    static void received(Book result) {
        if (active != null && active.pending && result.serial() == serial) active.accept(result);
    }

    static void end() {
        if (active != null) active.close();
    }

    boolean open() { return this == active; }

    void open(UUID town, String trade, UUID person) {
        end();
        active = this;
        matrix = false;
        posting = true;
        if (query == null || !town.equals(query.town()) || person != null) bar.reset();
        focus = person;
        search = person == null ? null : new RosterSearch();
        query = new Query(town, trade, 0, 0, 0);
        refresh();
    }

    /** Filter before pagination and before the first query. Preserve a name when revisiting the same job. */
    void candidates(UUID town, String trade) {
        end();
        boolean same = query != null && posting && town.equals(query.town()) && query.trade().equals(trade);
        if (!same) bar.reset();
        active = this;
        posting = true;
        matrix = levels = needs = false;
        query = new Query(town, trade, 0, 0, 0);
        focus = null;
        if (supported() && !bar.free()) bar.toggle();
        else refresh();
    }

    static boolean canPost() {
        var c = Minecraft.getInstance().getConnection();
        return supported() && c.hasChannel(com.cybersicilian.exile_command.net.PostingNetwork.Post.TYPE)
                && c.hasChannel(com.cybersicilian.exile_command.net.PostingNetwork.Follow.TYPE)
                && c.hasChannel(com.cybersicilian.exile_command.net.PostingNetwork.Reading.TYPE);
    }

    void select(Row person) {
        if (person == null || busy()) return;
        focus = person.worker();
        keyboard = true;
    }

    void post(PostingReview review) {
        if (busy() || !posting || !canPost() || !bar.free() || book == null || !book.header().mayEdit()
                || !query.town().equals(review.town()) || !query.trade().equals(review.trade())
                || index() < 0 || !review.matches(book.people().get(index()))) return;
        var change = new Change(review.id(), "", false);
        var find = new WorkDirectory.Find(new Request(++serial, query, Optional.of(change)), bar.request(review.id()));
        pending = pinning = true;
        screen.townPage.posting.expect(new com.cybersicilian.exile_command.net.PostingNetwork.Follow(
                query.town(), review.id(), query.trade(), serial), review.name());
        PacketDistributor.sendToServer(new com.cybersicilian.exile_command.net.PostingNetwork.Post(find,review.opening()));
    }

    void turnPage(int by) {
        if (book == null || busy()) return;
        focus=null;
        search=null;
        change(query.group(), query.sort(), query.page()+by);
    }
    void skillGroup(int by) {
        if (book == null || busy()) return;
        if (focus != null && supported()) search=new RosterSearch();
        change(Math.floorMod(query.group()+by, book.header().groups()), 0, 0);
    }
    boolean showSkill(int at) {
        if (posting || matrix || book==null || busy() || at<0 || !WorkDirectory.ROSTER.equals(query.trade())
                || at/SkillNetwork.WIDTH>=book.header().groups()) return false;
        if (focus!=null && supported()) search=new RosterSearch();
        change(at/SkillNetwork.WIDTH, at%SkillNetwork.WIDTH, 0);
        return true;
    }
    void sortSkill(int cell) {
        if (book != null && !busy() && cell >= 0 && cell < book.skills().size()) change(query.group(),cell,0);
    }
    void arrange(int col) { if (!busy()) sortBy(col); }
    void prefer(Row person, int col, int step) { order(person, col, -1, step); }

    /** Restore an explicit inspection without replacing its search, free filter, skill group or order. */
    boolean resume(UUID town, String trade, UUID person) {
        if (query == null || !posting || !query.town().equals(town) || !query.trade().equals(trade)) return false;
        end();
        active = this;
        matrix = false;
        focus = person;
        search = new RosterSearch();
        refresh();
        return true;
    }

    void roster(UUID town) {
        if (open()) return;
        var prior = query;
        var who = focus;
        boolean same = prior != null && prior.town().equals(town);
        end();
        active = this;
        matrix = true;
        posting = false;
        if (!same) { bar.reset(); levels = needs = false; job = need = 0; workSort = ""; }
        // The protocol requires an existing trade to request the groups. Browse mode may never pin to it.
        query = same ? prior : new Query(town, WorkDirectory.ROSTER, 0, 0, 0);
        if (same && !workSort.equals(query.work()))
            query = new Query(town, query.trade(), query.group(), query.sort(), query.page(), workSort);
        focus = same ? who : null;
        if (focus != null && supported()) search = new RosterSearch();
        refresh();
    }

    /** Browsing from the ground cannot assign a post. Follow the UUID across a refresh. */
    void inspect(UUID town, UUID worker) {
        if (open() && !town.equals(query.town())) close();
        if (bar.filtered()) {
            bar.reset();
            if (pending) queryChanged = true;
        }
        roster(town);
        focus = worker;
        search = new RosterSearch();
        intent.reset();
        book = null;
        keyboard = reveal = true;
        refresh();
    }

    void directory(UUID town, boolean skills, boolean free) {
        roster(town);
        matrix = !skills;
        needs = false;
        levels = false;
        if (free && supported()) {
            bar.reset();
            bar.toggle();
        }
        intent.reset();
    }

    boolean matrix() { return matrix; }
    boolean empty() { return book != null && !busy() && book.people().isEmpty() && !bar.filtered(); }

    private boolean comparing() {
        return levels || net.minecraft.client.gui.screens.Screen.hasShiftDown();
    }

    private View view() {
        if (!matrix) return View.SKILLS;
        return needs ? View.NEEDS : comparing() ? View.LEVELS : View.WORK;
    }

    private void toggleNeeds() {
        intent.reset();
        needs = !needs;
        TownInk.announce(java.util.List.of(TownInk.word(needs ? "needs" : comparing() ? "skill_levels" : "priorities"),
                TownInk.word("needs_key")));
    }

    private void toggleLevels() {
        intent.reset();
        levels = needs || !levels;
        needs = false;
        TownInk.announce(java.util.List.of(TownInk.word(levels ? "skill_levels" : "priorities"),
                TownInk.word(levels ? "sort_work" : "levels")));
    }
    void size(TownGrid size) { grid = size; }

    void flip() {
        if (busy() || posting || book == null) return;
        intent.reset();
        matrix = !matrix;
        String order = matrix ? workSort : "";
        if (!order.equals(query.work())) {
            query = new Query(query.town(), query.trade(), query.group(), query.sort(), query.page(), order);
            if (focus != null) search = new RosterSearch();
            refresh();
        }
        reveal = true;
        keyboard = false;
    }

    boolean close() {
        if (!open()) return false;
        active = null;
        bar.find.blur();
        queryChanged = pinning = false;
        sought = null;
        wait = 0;
        book = null;
        search = null;
        drawn = null;
        column = 0;
        intent.reset();
        pending = keyboard = false;
        return true;
    }

    void refresh() {
        if (open() && !busy()) send(Optional.empty());
    }

    private void send(Optional<Change> change) {
        if (Minecraft.getInstance().getConnection() == null) return;
        request(new Request(++serial, query, change));
    }

    private void request(Request request) {
        pending = true;
        pinning = request.change().filter(c -> !c.release()).isPresent();
        sought = supported() && search != null ? focus : null;
        if (sought != null || bar.filtered() && supported()) {
            var filter = bar.request(sought);
            PacketDistributor.sendToServer(new WorkDirectory.Find(request, filter));
        } else PacketDistributor.sendToServer(request);
    }

    private void readFocus() {
        int row = index();
        if (!keyboard || book == null || row < 0 || row >= rows()) return;
        var resident = book.people().get(row);
        TownInk.announce(view() == View.NEEDS ? WorkerTable.health(resident, need)
                : matrix ? WorkerTable.describe(resident, job, book.header().mayEdit())
                : SkillTable.explain(resident, book, column, posting));
    }

    private void accept(Book result) {
        pending = false;
        if (result.header().changed() && pinning && screen.townPage.posting.waiting()) screen.townPage.posting.clear();
        if (result.header().changed()) screen.toast(Component.translatable("city.exile_command.jobs_changed"));
        if (!result.header().query().town().equals(query.town()) || result.skills().isEmpty()) {
            close();
            JobsTab.ask();
            return;
        }
        if (queryChanged) { tick(); return; }
        if (pinning && !result.header().changed()) bar.pinned();
        pinning = false;
        query = result.header().query();
        boolean followed = search != null;
        if (followed) {
            boolean found = result.people().stream().anyMatch(person -> person.worker().equals(focus));
            if (!found && !focus.equals(sought) && supported()) {
                refresh();
                return;
            }
            var next = search.after(query.page(), result.header().total(), SkillNetwork.PAGE, found || sought != null);
            if (next.isPresent()) {
                query = new Query(query.town(), query.trade(), query.group(), query.sort(), next.getAsInt(), query.work());
                refresh(); // Only read the next page. Never repeat a priority change or a hiring request.
                return;
            }
            search = null;
            if (found) keyboard = true;
            else {
                focus = null;
                keyboard = false;
                var message = TownInk.word("worker_missing");
                screen.toast(message);
                TownInk.announce(java.util.List.of(message));
            }
        }
        book = result;
        column = Math.min(column, book.skills().size() - 1);
        // Keep the identity across a reorder. If absent, a key may select but never edit a replacement.
        if (focus != null && index() < 0 && keyboard) {
            keyboard = false;
            TownInk.announce(java.util.List.of(TownInk.word("pick_again")));
        }
        if (followed || result.header().changed()) readFocus();
        reveal = true;
    }

    boolean refreshed() {
        boolean changed = reveal;
        reveal = false;
        return changed;
    }

    int rows() { return book == null ? 0 : book.people().size(); }

    int index() {
        if (focus != null) for (int i = 0; i < rows(); i++)
            if (focus.equals(book.people().get(i).worker())) return i;
        return -1;
    }

    void unfocus() {
        if (search != null) return;
        focus = null;
        keyboard = false;
    }

    private void change(int group, int sort, int page) {
        if (book == null || pending || group < 0 || group >= book.header().groups()
                || page < 0 || page > Math.max(0, (book.header().total() - 1) / SkillNetwork.PAGE)) return;
        query = new Query(query.town(), query.trade(), group, sort, page, matrix ? query.work() : "");
        column = sort;
        intent.reset();
        screen.townPage.topOfJobs();
        refresh();
    }

    private void assignment(Row r) {
        if (busy() || book == null) return;
        if (!posting) {
            screen.townPage.forWorker(r);
            return;
        }
        if (!book.header().mayEdit()) {
            screen.toast(Component.translatable("city.exile_command.rank"));
            return;
        }
        boolean release = r.pin().equals(query.trade());
        if (!release && !r.held().isEmpty()) {
            screen.toast(SkillTable.words(r.held()));
            return;
        }
        send(Optional.of(new Change(r.worker(), r.pin(), release)));
    }

    private void order(Row r, int column, int fixed, int step) {
        if (busy() || book == null) return;
        if (!book.header().mayEdit() || !r.held().isEmpty()) {
            screen.toast(SkillTable.words(book.header().mayEdit() ? r.held() : "readonly"));
            return;
        }
        var duty = WorkerTable.WORK[column];
        var current = new WorkPlan(r.state().plan()).rank(duty);
        int next = WorkPriority.valid(fixed) ? fixed : current.step(step).number;
        if (next == current.number || Minecraft.getInstance().getConnection() == null) return;
        var order = new Order(r.worker(), duty.id(), current.number, next);
        request(new Request(++serial, query, Optional.empty(), Optional.of(order)));
    }

    private void sortBy(int col) {
        if (pending || book == null || col < 0 || col >= WorkerTable.WORK.length) return;
        job = col;
        String key = WorkerTable.WORK[col].id();
        query = new Query(query.town(), query.trade(), query.group(), query.sort(), 0,
                query.work().equals(key) ? "" : key);
        workSort = query.work();
        screen.townPage.topOfJobs();
        refresh();
    }

    /** Locate only a visible body. The roster is not a way to reveal unseen ground. */
    private void locate(Row person) {
        screen.inSight.stream().filter(e -> e.getUUID().equals(person.worker())).findFirst()
                .ifPresentOrElse(e -> screen.townPage.lookAt(e.position()), () -> screen.toast(CampTab.text("hidden")));
    }

    /** The first heading is a way back to the same trade. */
    boolean header(int dx) {
        if (busy() || noMatches()) return false;
        if (matrix) {
            if (dx >= grid.end()) change(query.group(), query.sort(), query.page() + (dx < grid.end() + 16 ? -1 : 1));
            else if (dx < grid.activity()) flip();
            else if (dx < grid.mood()) {
                if (needs) toggleNeeds();
                else toggleLevels();
            } else if (dx < grid.duty(0)) toggleNeeds();
            else if (!needs && view() == drawn) sortBy(grid.dutyAt(dx));
            return false;
        }
        var skills = new SkillGrid(grid.width());
        if (dx < skills.left()) return close();
        if (book == null || dx >= grid.width()) return false;
        if (dx < skills.rate()) {
            int sort = skills.slot(dx);
            if (sort < book.skills().size()) change(query.group(), sort, 0);
        } else if (dx < skills.action()) {
            change(query.group() + skills.turn(dx), 0, 0);
        } else {
            change(query.group(), query.sort(), query.page() + skills.page(dx));
        }
        return false;
    }

    void click(int index, int dx, int button) {
        if (button != 0 && !(matrix && button == 1) || index < 0 || index >= rows()) return;
        Row person = book.people().get(index);
        if (busy()) return;
        if (drawn != view() || !intent.accept(index, person)) {
            screen.toast(TownInk.word("pick_again"));
            return;
        }
        focus = person.worker();
        keyboard = false;
        if (matrix) {
            if (dx >= grid.mood() && dx < grid.duty(0)) {
                if (button == 0) toggleNeeds();
                return;
            }
            if (needs && grid.needAt(dx) >= 0) {
                need = grid.needAt(dx);
                TownInk.announce(WorkerTable.health(person, need));
                return;
            }
            int col = grid.dutyAt(dx);
            if (col >= 0) {
                job = col;
                if (comparing()) sortBy(col);
                else order(person, col, -1, button == 0 ? -1 : 1);
            } else if (button == 0 && dx >= grid.end()) locate(person);
            else if (button == 0 && dx < grid.activity()) flip();
            else if (button == 0 && dx < grid.mood()) screen.townPage.forWorker(person);
            return;
        }
        var skills = new SkillGrid(grid.width());
        if (posting && dx < skills.left()) screen.townPage.fromJob(person);
        else if (dx >= skills.action() && dx < grid.width()) assignment(person);
        else if (skills.slot(dx) >= 0 && skills.slot(dx) < book.skills().size()) column = skills.slot(dx);
    }

    boolean key(int key, int first, int visible) {
        if (key == GLFW.GLFW_KEY_U && bar() != null) { bar.toggle(); return true; }
        if (busy() && key != GLFW.GLFW_KEY_ESCAPE) return true;
        if (key == GLFW.GLFW_KEY_I && posting && TableIntent.selected(index(), first, visible, rows())) {
            screen.townPage.fromJob(book.people().get(index()));
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) { refresh(); return true; }
        if (matrix && key == GLFW.GLFW_KEY_Q) { toggleLevels(); return true; }
        if (matrix && (key == GLFW.GLFW_KEY_I || needs && key == GLFW.GLFW_KEY_ESCAPE)) {
            toggleNeeds();
            if (index() < 0 && first < rows()) focus = book.people().get(first).worker();
            keyboard = true;
            readFocus();
            return true;
        }
        if (book == null) return key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9;
        if (matrix) {
            if (key == GLFW.GLFW_KEY_J) {
                if (TableIntent.selected(index(), first, visible, rows())) screen.townPage.forWorker(book.people().get(index()));
                return true;
            }
            if (key == GLFW.GLFW_KEY_F && index() >= first && index() < first + visible) {
                locate(book.people().get(index()));
                return true;
            }
            if (key == GLFW.GLFW_KEY_S) { if (!needs) sortBy(job); return true; }
            boolean cycle = key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
            if (cycle || key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_3) {
                int i = index();
                if (!TableIntent.selected(i, first, visible, rows())) {
                    if (first < rows()) {
                        focus = book.people().get(first).worker();
                        keyboard = true;
                        readFocus();
                    }
                    return true;
                }
                var worker = book.people().get(i);
                keyboard = true;
                if (needs) { readFocus(); return true; }
                if (view() != drawn) return true;
                if (comparing()) sortBy(job);
                else order(worker, job, cycle ? -1 : key - GLFW.GLFW_KEY_0, -1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                int step = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
                if (needs) need = Math.floorMod(need + step, TownGrid.NEEDS);
                else job = Math.floorMod(job + step, WorkerTable.WORK.length);
                if (index() < 0 && first < rows()) focus = book.people().get(first).worker();
                keyboard = true;
                readFocus();
                return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT_BRACKET || key == GLFW.GLFW_KEY_RIGHT_BRACKET) return false;
        } else if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + book.skills().size()) {
            change(query.group(), key - GLFW.GLFW_KEY_1, 0);
            return true;
        }
        int delta = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        int current = index();
        if (delta != 0 && rows() > 0) {
            int next = Math.clamp(current < 0 ? first : current + delta, 0, rows() - 1);
            focus = book.people().get(next).worker();
        } else switch (key) {
            case GLFW.GLFW_KEY_LEFT_BRACKET -> change(query.group() - 1, 0, 0);
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> change(query.group() + 1, 0, 0);
            case GLFW.GLFW_KEY_COMMA -> change(query.group(), query.sort(), query.page() - 1);
            case GLFW.GLFW_KEY_PERIOD -> change(query.group(), query.sort(), query.page() + 1);
            case GLFW.GLFW_KEY_LEFT -> column = Math.max(0, column - 1);
            case GLFW.GLFW_KEY_RIGHT -> column = Math.min(book.skills().size() - 1, column + 1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (TableIntent.selected(current, first, visible, rows())) assignment(book.people().get(current));
            }
            default -> { return false; }
        }
        keyboard = true;
        readFocus();
        return true;
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h, int scroll, int count, int mx, int my) {
        if (pointerX != mx || pointerY != my) keyboard = false;
        pointerX = mx;
        pointerY = my;
        grid = new TownGrid(w);
        if (query == null) {
            g.drawString(font, net.minecraft.network.chat.Component.translatable("town.exile_command.loading"), x + 4, y + 5, TownInk.DIM);
            return;
        }
        if (book != null) {
            int over = mx < x || mx >= x + w ? -1 : TableIntent.at(scroll, count, h, my - y - h);
            intent.paint(book.people(), scroll, count, over, mx, my);
        }
        drawn = view();
        if (queryChanged || noMatches()) {
            g.fill(x, y, x + w, y + h - 1, TownInk.HEAD);
            var title = posting ? SkillTable.trade(query.trade()) : TownBar.title(TownPage.Tab.WORKERS);
            TownInk.label(g, font, title.getString(), x + 5, y + 5, w - 10, TownInk.GOLD);
            TownInk.label(g, font, (queryChanged ? SkillTable.words("loading") : TownInk.word("name_empty")).getString(),
                    x + 5, y + h + 5, w - 10, TownInk.INK);
            return;
        }
        if (matrix) WorkerTable.draw(g, font, x, y, w, h, scroll, count, mx, my, book, index(), needs ? need : job, keyboard,
                pending, drawn == View.LEVELS, needs, grid.workerDetails(screen.height, rows()));
        else SkillTable.draw(g, font, x, y, w, h, scroll, count, mx, my, book == null ? query : book.header().query(),
                book, index(), keyboard ? column : -1, pending, posting);
    }
}
