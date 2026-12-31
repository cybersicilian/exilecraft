package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.StaffingChange.REVIEW_BUTTON;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.net.JobNetwork.Book;
import com.cybersicilian.exile_command.net.JobNetwork.Order;
import com.cybersicilian.exile_command.net.JobNetwork.Row;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Replace the affected row in place. Require a new gesture on the reviewed order itself. */
final class StaffingReview {
    private StaffingChange pending;
    private int drawn = -1;

    boolean active() { return pending != null; }

    boolean cancel() {
        boolean was = active();
        pending = null;
        drawn = -1;
        return was;
    }

    void ask(StaffingChange change) {
        pending = change;
        drawn = -1;
        announce(details());
    }

    boolean expired(Book book) { return active() && !pending.current(book); }

    Order finish(Book book, int at) {
        return finish(book, book.rows(), at);
    }

    Order finish(Book book, List<Row> visible, int at) {
        var choice = active() && drawn >= 0 && at == drawn && at < visible.size()
                && visible.get(at).equals(pending.row()) && pending.current(book) ? pending.order() : null;
        cancel();
        return choice;
    }

    List<Component> details() {
        var r = pending.row();
        var trade = Component.translatable("exile_commons.trade." + r.trade());
        return List.of(pending.closing() ? words("confirm_close", trade, r.posts()) : words("confirm_clear", r.posts(), trade),
                words("confirm_keys"));
    }

    private static Component words(String name, Object... values) {
        return Component.translatable("jobs.exile_command." + name, values);
    }

    boolean draw(GuiGraphics g, Font font, int x, int y, int w, int h, int nameWidth, Row r, int at, int hover) {
        if (!active() || !r.equals(pending.row())) return false;
        drawn = at;
        int left = w - 2 * REVIEW_BUTTON;
        label(g, font, words(pending.closing() ? "close_posts" : "clear_posts", r.posts()).getString(),
                x + nameWidth, y + 5, left - nameWidth - 2, WARN);
        for (int i = 0; i < 2; i++) {
            int a = left + i * REVIEW_BUTTON;
            boolean over = hover >= a && hover < a + REVIEW_BUTTON;
            int color = i == 0 ? INK : WARN;
            g.fill(x + a, y + 1, x + a + REVIEW_BUTTON - 1, y + h - 2, over ? SELECT : HEAD);
            if (i == 1 || over) g.renderOutline(x + a, y + 1, REVIEW_BUTTON - 1, h - 3, color);
            var text = words(i == 0 ? "cancel" : pending.closing() ? "close" : "clear");
            g.drawCenteredString(font, text, x + a + REVIEW_BUTTON / 2, y + 5, color);
        }
        return true;
    }
}
