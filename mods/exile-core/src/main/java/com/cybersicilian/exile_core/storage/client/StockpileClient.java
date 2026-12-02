package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StockpilePayloads;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;

/** Client side of the stockpile view: stands its tally board up on the post, or rechalks it after a take. */
public final class StockpileClient {
    private StockpileClient() {}

    public static void openView(StockpilePayloads.View msg) {
        if (WorldBoards.at(msg.pos()) instanceof TallyBoard open && open.refresh(msg)) return;
        WorldBoards.open(new TallyBoard(msg));
    }
}
