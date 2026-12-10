package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ledger.RealmPage;
import com.cybersicilian.exile_core.ledger.RealmPage.Icon;
import com.cybersicilian.exile_core.ledger.RealmPage.Row;
import com.cybersicilian.exile_core.ledger.RealmPage.Section;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's Realm page (#2318, docs/plans/ck3-layer.md C11): the house and its titles on the left, its claims,
 * pacts, grudges and known plots on the right, each row an icon, a name and a figure, its plain words on hover (icons
 * before words, docs/feedback.md § Plain words). A section with nothing in it is left out; rows past the page's foot
 * are counted on a last line.
 */
final class RealmSpread {
    private static final int ROW = 17, GAP = 6;

    private RealmSpread() {}

    static void draw(LedgerCtx c) {
        RealmPage page = RealmPage.latest;
        c.header(Component.literal(page.house()), c.lx());
        int y = c.top() + 20;
        y = section(c, page, Section.HOUSE, c.lx(), y);
        section(c, page, Section.TITLES, c.lx(), y);
        c.header(tr("realm.dealings"), c.rx());
        y = c.top() + 20;
        boolean any = false;
        for (Section s : List.of(Section.CLAIMS, Section.PACTS, Section.GRUDGES, Section.PLOTS)) {
            any |= !page.of(s).isEmpty();
            y = section(c, page, s, c.rx(), y);
        }
        if (!any) c.wrap(tr("realm.none"), c.rx(), y, FADED);
    }

    /** A section's title and its rows from {@code y}; where the next section starts. */
    private static int section(LedgerCtx c, RealmPage page, Section s, int x, int y) {
        List<Row> rows = page.of(s);
        if (rows.isEmpty() || y + 2 * ROW > c.bottom()) return y;
        String key = "realm." + s.name().toLowerCase(Locale.ROOT);
        c.text(tr(key), x, y, FADED);
        c.hot().add(x, y - 2, w(), 12, null, List.of(tr(key + ".tip")));
        y += 12;
        for (int i = 0; i < rows.size(); i++) {
            if (y + 2 * ROW > c.bottom() && i < rows.size() - 1) {
                c.text(tr("realm.more", rows.size() - i), x + 20, y + 4, FADED);
                return y + ROW + GAP;
            }
            row(c, rows.get(i), x, y);
            y += ROW;
        }
        return y + GAP;
    }

    private static void row(LedgerCtx c, Row r, int x, int y) {
        c.g().renderItem(icon(r.icon()), x, y);
        int figure = r.figure().isEmpty() ? 0 : c.font().width(r.figure()) + 6;
        String name = c.font().plainSubstrByWidth(r.name(), w() - 20 - figure);
        c.text(Component.literal(name), x + 20, y + 4, r.icon() == Icon.SIGN ? RED_INK : INK);
        boolean ill = r.icon() == Icon.GRUDGE || r.icon() == Icon.HELD_AGAINST;
        if (figure > 0) c.right(r.figure(), x + w(), y + 4, ill ? RED_INK : GOLD);
        List<Component> tip = new ArrayList<>(List.of(Component.literal(r.name())));
        if (!r.detail().isEmpty()) tip.add(Component.literal(r.detail()));
        c.hot().add(x, y, w(), ROW - 1, null, tip);
    }

    /** Each mark as a thing the hand knows: gold for rank, a map for a claim, a book for a pact, a blade for a grudge. */
    private static ItemStack icon(Icon i) {
        return new ItemStack(switch (i) {
            case LEADER -> Items.GOLDEN_HELMET;
            case MEMBER -> Items.PLAYER_HEAD;
            case KIN -> Items.LEAD;
            case BARONY -> Items.GOLD_NUGGET;
            case DUCHY -> Items.GOLD_INGOT;
            case KINGDOM -> Items.GOLD_BLOCK;
            case CLAIM -> Items.MAP;
            case FORGED -> Items.PAPER;
            case PACT -> Items.WRITTEN_BOOK;
            case GRUDGE -> Items.IRON_SWORD;
            case HELD_AGAINST -> Items.ARROW;
            case SIGN -> Items.SPYGLASS;
            case SCHEME -> Items.INK_SAC;
        });
    }
}
