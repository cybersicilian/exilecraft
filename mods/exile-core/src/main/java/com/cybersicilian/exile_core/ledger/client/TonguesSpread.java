package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ledger.TonguesPage;
import net.minecraft.network.chat.Component;

/** The Ledger's Tongues page (docs/languages.md): a table of each tongue known and how much of it is understood. */
final class TonguesSpread {
    private static final int ROW = 14;

    private TonguesSpread() {}

    static void draw(LedgerCtx c) {
        c.header(tr("tongues.title"), c.lx());
        int y = c.top() + 20, bar = w() / 2;
        c.text(tr("tongues.tongue"), c.lx(), y, FADED);
        c.text(tr("tongues.known"), c.lx() + bar, y, FADED);
        y += ROW;
        for (TonguesPage.Row r : TonguesPage.latest.rows()) {
            if (y + ROW > c.bottom()) break;
            c.text(Component.literal(c.font().plainSubstrByWidth(r.name(), bar - 6)), c.lx(), y, INK);
            if (r.born()) c.text(tr("tongues.native"), c.lx() + bar, y, GOLD);
            else {
                LedgerInk.bar(c.g(), c.lx() + bar, y, bar - 34, 8, r.known(), RESONANT);
                c.right(Math.round(r.known() * 100) + "%", c.lx() + w(), y, INK);
            }
            y += ROW;
        }
        c.header(tr("tongues.how"), c.rx());
        c.wrap(tr("tongues.text"), c.rx(), c.top() + 20, FADED);
    }
}
