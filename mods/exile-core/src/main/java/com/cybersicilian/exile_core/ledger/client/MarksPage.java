package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * The Marks page (Craft chapter): the legend of the brass marks a refusal shows over the knock (docs/diegetic-tells.md,
 * layer 1). In the world a mark is named only the first time; here every one stands with its name. On the left the 14
 * marks; on the right the one picked, large, with what it means and what answers it.
 */
final class MarksPage {
    private static final int ROW = 18, ICON = 16, BIG = 48;

    private Why selected = Why.MISSING;

    void draw(LedgerCtx c) {
        int x = c.lx(), y = c.top() + 18;
        c.header(tr("tab.marks"), x);
        for (Why why : Why.values()) {
            if (y + ICON > c.bottom()) break;
            c.g().blit(why.sprite(), x, y, 0, 0, ICON, ICON, ICON, ICON);
            Component name = Component.translatable(why.nameKey());
            c.text(name, x + ICON + 5, y + 4, why == selected ? GOLD : INK);
            c.hot().add(x, y, w(), ICON, () -> selected = why, List.of(name, line(why)));
            y += ROW;
        }
        detail(c, selected);
    }

    private static void detail(LedgerCtx c, Why why) {
        int x = c.rx(), y = c.top();
        c.header(Component.translatable(why.nameKey()), x);
        y += 20;
        c.g().blit(why.sprite(), x + (w() - BIG) / 2, y, 0, 0, BIG, BIG, BIG, BIG);
        c.wrap(line(why), x, y + BIG + 10, INK);
    }

    /** What the mark means and what answers it, one plain line. */
    private static Component line(Why why) { return tr("marks." + why.key()); }
}
