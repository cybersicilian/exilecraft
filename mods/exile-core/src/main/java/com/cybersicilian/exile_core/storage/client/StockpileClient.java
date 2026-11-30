package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StockpilePayloads;
import net.minecraft.client.Minecraft;

/** Client side of the stockpile view: opens it, or refreshes it in place after a take. */
public final class StockpileClient {
    private StockpileClient() {}

    public static void openView(StockpilePayloads.View msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof StockpileScreen open && open.pos().equals(msg.pos())) open.refresh(msg);
        else mc.setScreen(new StockpileScreen(msg));
    }
}
