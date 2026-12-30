package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_command.net.SkillNetwork;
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
    private int column, pointerX, pointerY;
    private boolean pending, reveal, keyboard, matrix;
    private int job;
    private TownGrid grid = new TownGrid(298);

    SkillsTab(TacticalScreen screen) { this.screen = screen; }

    static void received(Book result) {
        if (active != null && result.serial() == serial) active.accept(result);
    }

    static void end() {
        if (active != null) active.close();
    }

    boolean open() { return this == active; }

    void open(UUID town, String trade) {
        end();
        active = this;
        matrix = false;
        focus = null;
        query = new Query(town, trade, 0, 0, 0);
        refresh();
    }

    void roster(UUID town) {
        if (open()) return;
        var prior = query;
        var who = focus;
        boolean same = prior != null && prior.town().equals(town);
        end();
        active = this;
        matrix = true;
        query = same ? prior : new Query(town, "builder", 0, 0, 0);
        focus = same ? who : null;
        refresh();
    }

    boolean matrix() { return matrix; }
    void size(TownGrid size) { grid = size; }

    void flip() {
        if (pending) return;
        matrix = !matrix;
        if (!matrix && !query.work().isEmpty()) {
            query = new Query(query.town(), query.trade(), query.group(), query.sort(), query.page());
            refresh();
        }
        reveal = true;
        keyboard = false;
    }

    boolean close() {
        if (!open()) return false;
        active = null;
        book = null;
        column = 0;
        pending = keyboard = false;
        return true;
    }

    void refresh() {
        if (open() && !pending) send(Optional.empty());
    }

    private void send(Optional<Change> change) {
        if (Minecraft.getInstance().getConnection() == null) return;
        pending = true;
        PacketDistributor.sendToServer(new Request(++serial, query, change));
    }

    private void readFocus() {
        int row = index();
        if (!keyboard || !matrix || book == null || row < 0 || row >= rows()) return;
        TownInk.announce(WorkerTable.describe(book.people().get(row), job, book.header().mayEdit()));
    }

    private void accept(Book result) {
        pending = false;
        if (result.header().changed()) screen.toast(Component.translatable("city.exile_command.jobs_changed"));
        if (result.skills().isEmpty()) {
            close();
            JobsTab.ask();
            return;
        }
        book = result;
        query = book.header().query();
        column = Math.min(column, book.skills().size() - 1);
        if (focus != null && index() < 0) focus = null;
        if (matrix && focus == null && !book.people().isEmpty()) focus = book.people().getFirst().worker();
        if (result.header().changed()) readFocus();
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
        focus = null;
        keyboard = false;
    }

    private void change(int group, int sort, int page) {
        if (book == null || pending || group < 0 || group >= book.header().groups()
                || page < 0 || page > Math.max(0, (book.header().total() - 1) / SkillNetwork.PAGE)) return;
        query = new Query(query.town(), query.trade(), group, sort, page, matrix ? query.work() : "");
        column = sort;
        focus = null;
        screen.townPage.topOfJobs();
        refresh();
    }

    private void assign(Row r) {
        if (pending || book == null) return;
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
        if (pending || book == null) return;
        if (!book.header().mayEdit() || !r.held().isEmpty()) {
            screen.toast(SkillTable.words(book.header().mayEdit() ? r.held() : "readonly"));
            return;
        }
        var duty = WorkerTable.WORK[column];
        var current = new WorkPlan(r.state().plan()).rank(duty);
        int next = WorkPriority.valid(fixed) ? fixed : current.step(step).number;
        if (next == current.number || Minecraft.getInstance().getConnection() == null) return;
        var order = new Order(r.worker(), duty.id(), current.number, next);
        pending = true;
        PacketDistributor.sendToServer(new Request(++serial, query, Optional.empty(), Optional.of(order)));
    }

    private void sortBy(int col) {
        if (pending || book == null || col < 0 || col >= WorkerTable.WORK.length) return;
        job = col;
        String key = WorkerTable.WORK[col].id();
        query = new Query(query.town(), query.trade(), query.group(), query.sort(), 0,
                query.work().equals(key) ? "" : key);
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
        if (matrix) {
            if (dx >= grid.end()) change(query.group(), query.sort(), query.page() + (dx < grid.end() + 16 ? -1 : 1));
            else if (dx < grid.activity()) flip();
            else sortBy(grid.dutyAt(dx));
            return false;
        }
        if (dx < SkillTable.LEFT) return close();
        if (book == null || dx >= SkillTable.ACTION + 40) return false;
        if (dx < SkillTable.EDGE) {
            int sort = SkillTable.column(dx);
            if (sort < book.skills().size()) change(query.group(), sort, 0);
        } else if (dx < SkillTable.ACTION) {
            change(query.group() + (dx < SkillTable.EDGE + 14 ? -1 : 1), 0, 0);
        } else {
            change(query.group(), query.sort(), query.page() + (dx < SkillTable.ACTION + 20 ? -1 : 1));
        }
        return false;
    }

    void click(int index, int dx, int button) {
        if (button != 0 && !(matrix && button == 1) || index < 0 || index >= rows()) return;
        Row person = book.people().get(index);
        focus = person.worker();
        keyboard = false;
        if (matrix) {
            int col = grid.dutyAt(dx);
            if (col >= 0) {
                job = col;
                if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) sortBy(col);
                else order(person, col, -1, button == 0 ? -1 : 1);
            } else if (button == 0 && dx >= grid.end()) locate(person);
            else if (button == 0 && dx < grid.activity()) flip();
            return;
        }
        if (dx >= SkillTable.ACTION && dx < SkillTable.ACTION + 40) assign(person);
        else if (dx >= SkillTable.LEFT && dx < SkillTable.EDGE)
            column = Math.min(SkillTable.column(dx), book.skills().size() - 1);
    }

    boolean key(int key, int first, int visible) {
        if (key == GLFW.GLFW_KEY_R) { refresh(); return true; }
        if (book == null) return false;
        if (matrix) {
            if (key == GLFW.GLFW_KEY_F && index() >= first && index() < first + visible) {
                locate(book.people().get(index()));
                return true;
            }
            if (key == GLFW.GLFW_KEY_S) { sortBy(job); return true; }
            boolean cycle = key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
            if (cycle || key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_3) {
                int i = index();
                if (i < first || i >= first + visible) i = first;
                if (i < rows()) {
                    var worker = book.people().get(i);
                    focus = worker.worker();
                    keyboard = true;
                    if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) sortBy(job);
                    else order(worker, job, cycle ? -1 : key - GLFW.GLFW_KEY_0, -1);
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                job = Math.floorMod(job + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1), WorkerTable.WORK.length);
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
                if (current >= first && current < first + visible) assign(book.people().get(current));
            }
            default -> { return false; }
        }
        keyboard = true;
        if (delta != 0) readFocus();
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
        if (matrix) WorkerTable.draw(g, font, x, y, w, h, scroll, count, mx, my, book, index(), job, keyboard, pending);
        else SkillTable.draw(g, font, x, y, w, h, scroll, count, mx, my, query, book, index(), keyboard ? column : -1, pending);
    }
}
