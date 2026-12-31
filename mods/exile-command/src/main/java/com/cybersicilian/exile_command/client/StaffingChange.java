package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.job.JobBook;
import com.cybersicilian.exile_command.net.JobNetwork.Act;
import com.cybersicilian.exile_command.net.JobNetwork.Book;
import com.cybersicilian.exile_command.net.JobNetwork.Order;
import com.cybersicilian.exile_command.net.JobNetwork.Row;
import java.util.List;

/** A review always describes the exact trade and town on which the player acted. */
record StaffingChange(Row row, Order order) {
    static final int POST_BUTTON = 14, PLUS = 31;
    static final int REVIEW_BUTTON = 45;

    static StaffingChange toggle(Book book, Row row) {
        if (!book.mayEdit() || row.duty()) return null;
        return new StaffingChange(row, Order.toggle(book.town(), row));
    }

    static StaffingChange adjust(Book book, Row row, int dx, int button, boolean shift) {
        if (!book.mayEdit() || row.duty() || row.closed() || dx < 0 || dx >= PLUS + POST_BUTTON) return null;
        int target;
        if (button == 1 || button == 0 && dx < POST_BUTTON) target = shift ? 0 : row.posts() - 1;
        else if (button == 0 && dx >= PLUS) target = row.posts() + 1;
        else return null;
        if (target < 0 || target > JobBook.MAX_POSTS || target == row.posts()) return null;
        return new StaffingChange(row, new Order(Act.POSTS, row.trade(), target, List.of(), book.town(), row.posts()));
    }

    boolean closing() { return order.act() == Act.CLOSE && order.value() == 1; }

    boolean review() {
        return closing() && (row.people() > 0 || row.posts() > 0 || row.pinned() > 0)
                || order.act() == Act.POSTS && order.value() == 0 && row.posts() > 1;
    }

    boolean current(Book book) {
        return book.mayEdit() && !book.changed() && order.town().equals(book.town()) && book.rows().contains(row);
    }

    static boolean confirm(int dx, int width) {
        return dx >= width - REVIEW_BUTTON && dx < width;
    }
}
