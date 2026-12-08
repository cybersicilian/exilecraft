package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.shop.PriceSlip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Plan page's prices (#2125): from the price slips the player carries, each good with the town where it sold
 * dearest and the one where it sold cheapest, and how many days old each figure is. A town's newest slip stands for
 * it. The goods with the widest gap come first, since those are the runs worth making.
 */
final class PriceNews {
    private static final int ROW = 20;

    /** One town's price for a good, and when it was seen. */
    record Seen(String town, long copper, long age) {}

    /** A good's dearest and cheapest price across the towns on the slips. */
    record Line(Item item, Seen dear, Seen cheap) {
        long gap() { return dear.copper() - cheap.copper(); }
    }

    private final ListScroll scroll = new ListScroll();

    /** The lines the carried slips give, the widest gap first; empty with no slips. */
    static List<Line> lines() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return List.of();
        Map<String, PriceSlip> newest = new LinkedHashMap<>();
        for (PriceSlip slip : PriceSlip.carried(mc.player)) newest.merge(slip.town(), slip, (a, b) -> a.day() >= b.day() ? a : b);
        Map<Item, Seen[]> best = new HashMap<>();
        for (PriceSlip slip : newest.values()) {
            long age = slip.age(mc.player.level());
            for (PriceSlip.Price p : slip.prices()) {
                Seen s = new Seen(slip.town(), p.copper(), age);
                Seen[] b = best.computeIfAbsent(p.item(), k -> new Seen[] {s, s});
                if (s.copper() > b[0].copper()) b[0] = s;
                if (s.copper() < b[1].copper()) b[1] = s;
            }
        }
        List<Line> out = new ArrayList<>();
        best.forEach((item, b) -> out.add(new Line(item, b[0], b[1])));
        out.sort(Comparator.comparingLong(Line::gap).reversed().thenComparing(l -> l.item().getDescription().getString()));
        return out;
    }

    /** Draws the headed list from {@code y} down to {@code until} on the right-hand page. */
    void draw(ThingPage page, LedgerCtx c, List<Line> lines, int y, int until) {
        if (lines.isEmpty() || until - y < 20 + ROW) return;
        c.header(tr("plan.prices"), c.rx(), y);
        y += 20;
        int x = c.rx(), end = c.rx() + LedgerCtx.w();
        int fit = (until - y) / ROW, from = scroll.from(lines.size(), fit, x, y, LedgerCtx.w(), until - y);
        for (int i = from; i < Math.min(lines.size(), from + fit); i++, y += ROW) {
            Line l = lines.get(i);
            page.thing(c, ItemThing.of(new ItemStack(l.item())), x + 1, y + 1, List.of(
                    tr("plan.prices.dear", l.dear().town(), Purse.format(l.dear().copper()), l.dear().age()),
                    tr("plan.prices.cheap", l.cheap().town(), Purse.format(l.cheap().copper()), l.cheap().age())));
            seen(c, "▲", l.dear(), x + 21, y, end, INK);
            seen(c, "▼", l.cheap(), x + 21, y + 10, end, FADED);
        }
    }

    /** One figure: the mark, the price, the town (cut to fit) and the days since, right-aligned. */
    private static void seen(LedgerCtx c, String mark, Seen s, int x, int y, int end, int colour) {
        String age = s.age() + "d";
        String head = mark + Purse.format(s.copper()) + " ";
        int room = Math.max(0, end - x - c.font().width(head) - c.font().width(age) - 4);
        c.text(Component.literal(head + c.font().plainSubstrByWidth(s.town(), room)), x, y, colour);
        c.right(age, end, y, FADED);
    }

    boolean scrolled(double mx, double my, double dy) {
        return scroll.scrolled(mx, my, dy);
    }
}
