package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.StampNetwork;
import java.util.UUID;

/** Drag a concrete variant. A new survey may reorder suggestions but cannot substitute a wall or plan. */
record StampIntent(UUID town, String plan, int width, int depth, String wood) {
    static StampIntent begin(StampNetwork.Book book, StampNetwork.Row row, String pick) {
        return new StampIntent(book.townId(), row.id(), row.width(), row.depth(), row.material(pick).wood());
    }

    boolean matches(StampNetwork.Book book, StampNetwork.Row row) {
        return row != null && town.equals(book.townId()) && plan.equals(row.id())
                && width == row.width() && depth == row.depth() && wood.equals(row.material(wood).wood());
    }
}
