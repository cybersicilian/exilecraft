package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.ledger.LastPage;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * The Ledger's last page (Act 11 ending, #3417; {@code docs/bosses/20-hollow-star.md}): left page carries the date the
 * sky filled again and the closing epigraph; right page inscribes the names of the party who carried the Last Star home.
 */
final class LastPageSpread {
    private static final int LINE = 12, MARGIN = 10, HEAD = 22;

    private LastPageSpread() {}

    static void draw(LedgerCtx c) {
        LastPage.Snapshot snap = LastPage.latest;
        // Left page: title, Reckoning date, closing epigraph, and bosses felled
        c.header(tr("last_page.title"), c.lx());
        int y = c.top() + HEAD;
        if (snap.day() != LedgerNotes.UNDATED) {
            Component when = Component.empty().append(DiaryPage.date(snap.day()))
                    .append(", " + WorldCalendar.reckoning().yearName(WorldCalendar.reckoning().date(snap.day()).year()));
            c.text(when, c.lx(), y, RED_INK);
            y += 14;
        }
        y = c.wrap(Component.translatable(snap.epigraph()), c.lx(), y, INK) + 8;
        y = c.wrap(tr("last_page.sky"), c.lx(), y, FADED) + 10;
        if (snap.bossesFelled() > 0) {
            c.wrap(tr("last_page.tally", snap.bossesFelled()), c.lx(), y, FADED);
        }

        // Right page: ruled parchment bearing the inscribed party names
        c.header(tr("last_page.party"), c.rx());
        int y0 = c.top() + HEAD;
        int rows = Math.max(1, (c.bottom() - 16 - y0) / LINE);
        LedgerInk.ruled(c.g(), c.rx(), y0, w(), rows, LINE, MARGIN);
        List<String> party = snap.party();
        int ry = y0;
        if (party.isEmpty()) {
            c.text(tr("last_page.alone"), c.rx() + MARGIN, ry + 2, FADED);
        } else {
            int max = Math.min(party.size(), rows);
            for (int i = 0; i < max; i++) {
                c.text(Component.literal(party.get(i)), c.rx() + MARGIN, ry + 2, INK);
                ry += LINE;
            }
        }
        c.right(tr("last_page.colophon").getString(), c.rx() + w(), c.bottom() - 10, GOLD);
    }
}
