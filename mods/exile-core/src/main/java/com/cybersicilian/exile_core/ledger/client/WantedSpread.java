package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.WantedPage;
import com.cybersicilian.exile_core.ledger.WantedPage.Entry;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's Wanted page (#3376): lists named nemesis killers hunting this character on the left and shows the
 * selected killer's rank, taken trophy, target bond, and status on the right.
 */
final class WantedSpread {
    private static final int ROW = 18;
    private static int selected;

    private WantedSpread() {}

    static void draw(LedgerCtx c) {
        List<Entry> entries = WantedPage.latest.entries();
        c.header(tr("wanted.header"), c.lx());
        int y = c.top() + 20;
        if (entries.isEmpty()) {
            c.wrap(tr("wanted.none"), c.lx(), y, FADED);
            return;
        }
        if (selected >= entries.size()) selected = 0;
        for (int i = 0; i < entries.size() && y + ROW <= c.bottom(); i++) {
            Entry e = entries.get(i);
            final int idx = i;
            c.g().renderItem(new ItemStack(e.defeated() ? Items.BONE : Items.IRON_SWORD), c.lx(), y);
            String title = e.rank() + " " + e.name();
            String shown = c.font().plainSubstrByWidth(title, w() - 24);
            int color = e.defeated() ? FADED : (i == selected ? GOLD : RED_INK);
            c.text(Component.literal(shown), c.lx() + 20, y + 4, color);
            c.hot().add(c.lx(), y, w(), ROW - 1, () -> selected = idx,
                    List.of(Component.literal(title), Component.literal(e.takenItem())));
            y += ROW;
        }

        Entry cur = entries.get(selected);
        int rx = c.rx(), ry = c.top() + 20;
        c.header(tr("wanted.detail"), rx);
        c.text(Component.literal(cur.rank() + " " + cur.name()), rx, ry, cur.defeated() ? FADED : RED_INK);
        ry += 14;
        if (!cur.takenItem().isEmpty()) {
            c.wrap(tr("wanted.taken", cur.takenItem()), rx, ry, INK);
            ry += 14;
        }
        c.wrap(tr("wanted.bond", cur.targetName()), rx, ry, INK);
        ry += 14;
        c.text(tr(cur.defeated() ? "wanted.status.defeated" : "wanted.status.active"), rx, ry, cur.defeated() ? FADED : RED_INK);
    }
}
