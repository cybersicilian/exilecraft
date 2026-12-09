package com.cybersicilian.exile_legends.reeve.client;

import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import com.cybersicilian.exile_legends.reeve.NoticePayloads;

/** Client side of the notice board: stands its asks up on it, or rewrites the board after a pick. */
public final class NoticeClient {
    private NoticeClient() {}

    public static void open(NoticePayloads.View msg) {
        if (WorldBoards.at(msg.pos()) instanceof NoticeRack open && open.refresh(msg)) return;
        WorldBoards.open(new NoticeRack(msg));
    }
}
