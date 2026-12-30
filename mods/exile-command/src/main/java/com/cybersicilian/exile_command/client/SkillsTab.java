package com.cybersicilian.exile_command.client;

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
    private boolean pending, reveal, keyboard;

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
        query = new Query(town, trade, 0, 0, 0);
        refresh();
    }

    boolean close() {
        if (!open()) return false;
        active = null;
        focus = null;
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
        query = new Query(query.town(), query.trade(), group, sort, page);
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

    /** The first heading is a way back to the same trade. */
    boolean header(int dx) {
        if (dx < SkillTable.LEFT) return close();
        if (book == null) return false;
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
        if (button != 0 || index < 0 || index >= rows()) return;
        Row person = book.people().get(index);
        focus = person.worker();
        keyboard = false;
        if (dx >= SkillTable.ACTION) assign(person);
        else if (dx >= SkillTable.LEFT && dx < SkillTable.EDGE)
            column = Math.min(SkillTable.column(dx), book.skills().size() - 1);
    }

    boolean key(int key, int first, int visible) {
        if (key == GLFW.GLFW_KEY_R) { refresh(); return true; }
        if (book == null) return false;
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + book.skills().size()) {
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
        return true;
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h, int scroll, int count, int mx, int my) {
        if (pointerX != mx || pointerY != my) keyboard = false;
        pointerX = mx;
        pointerY = my;
        SkillTable.draw(g, font, x, y, w, h, scroll, count, mx, my, query, book, index(), keyboard ? column : -1, pending);
    }
}
