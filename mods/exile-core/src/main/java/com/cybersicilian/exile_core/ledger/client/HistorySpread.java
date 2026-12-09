package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.annals.EventSort;
import com.cybersicilian.exile.rules.annals.Timeline;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Ledger's History spread (docs/history-skill.md), kept as annals. Across the top, one timeline ruled in pen across
 * both pages, what happened here above the line and everywhere below it, filling in as events are learned (hatched in
 * ink), glimpsed (hatched in blue) and, for a historian who sees the gaps, yet to find (an empty pen outline). Under it
 * the annals themselves on ruled paper, newest first, each year headed in red and each event's sort marked in the margin:
 * here on the left, everywhere else on the right. Choosing a stretch of years brackets it in red and shows only those;
 * choosing it again shows all. A search and the sorts of event narrow both. Reads {@link HistoryPage#latest}.
 */
final class HistorySpread {
    static final int BAND = 22, AXIS = 11, LEAST_BIN = 5, LINE = 10, MARGIN = 13, TICKS = 10;

    private static final Map<EventSort, ItemLike> SORTS = new EnumMap<>(Map.of(EventSort.BATTLE, Items.IRON_SWORD, EventSort.DEATH, Items.SKELETON_SKULL,
            EventSort.FOUNDING, Items.BRICKS, EventSort.PEOPLES, Items.WHITE_BANNER, EventSort.DISASTER, Items.FIRE_CHARGE,
            EventSort.MAKING, Items.ANVIL, EventSort.LIFE, Items.BELL));

    /** The chosen stretch's first year, or null for every year. */
    private Long chosen;
    /** Searches both lists; each scrolls on its own. */
    final ListSearch<HistoryPage.Row> search = new ListSearch<>(Component.translatable("exile_core.ledger.search"),
            r -> text(r).getString() + " " + sort(r.sort()).getString() + " " + year(r.year()), 2);

    void draw(LedgerCtx c) {
        HistoryPage page = HistoryPage.latest;
        int x0 = c.lx(), x1 = c.rx() + w(), most = Math.max(1, (x1 - x0) / LEAST_BIN);
        Timeline here = Timeline.cut(page.here(), page.first(), page.now(), most);
        Timeline world = Timeline.cut(page.world(), page.first(), page.now(), most);
        Timeline.Bin open = chosen == null ? null : world.bins().stream().filter(b -> b.holds(chosen)).findFirst().orElse(null);
        c.header(tr("tab.history"), c.lx());
        c.right((open == null ? tr("history.all") : span(open)).getString(), x1, c.top() + 3, open == null ? FADED : RED_INK);

        int up = c.top() + 22, axis = up + BAND, down = axis + AXIS;
        int n = world.bins().size();
        float step = (x1 - x0) / (float) n;
        for (int i = 0; i < n; i++) {
            int bx = x0 + Math.round(i * step), bw = Math.max(1, x0 + Math.round((i + 1) * step) - bx - 1);
            Timeline.Bin h = here.bins().get(i), o = world.bins().get(i);
            stack(c, bx, bw, axis, -1, h, here.tallest());
            stack(c, bx, bw, down, 1, o, world.tallest());
            c.hot().add(bx, up, Math.max(2, bw + 1), down + BAND - up, () -> choose(open == o ? null : o), tip(h, o));
            if (open == o) LedgerInk.outline(c.g(), bx - 2, up - 2, bw + 4, down + BAND - up + 4, RED_INK);
        }
        c.g().fill(x0, axis, x1, axis + 1, INK);   // the ruler: two pen strokes, crossed every few stretches
        c.g().fill(x0, down - 1, x1, down, INK);
        for (int i = 0; i <= n; i += Math.max(1, n / TICKS)) {
            int tx = Math.min(x1 - 1, x0 + Math.round(i * step));
            c.g().fill(tx, axis - 1, tx + 1, axis + 3, INK);
            c.g().fill(tx, down - 3, tx + 1, down + 1, INK);
        }
        c.text(Component.literal(year(page.first())), x0 + 2, axis + 2, FADED);
        c.right(year(page.now()), x1 - 2, axis + 2, FADED);

        int heads = down + BAND + 7;
        c.text(tr("history.here", known(page.here())), c.lx(), heads, RED_INK);
        c.text(tr("history.world", known(page.world())), c.rx(), heads, RED_INK);
        int top = search.draw(c.g(), c.font(), c.lx(), heads + 13, w(), page.rows(), filters(), c.hot()) + 3;
        list(c, page, open, true, c.lx(), top);
        list(c, page, open, false, c.rx(), top);
    }

    /** Picks a stretch (or none) and asks the server for those years' events: it sends only the chosen years' rows. */
    private void choose(Timeline.Bin bin) {
        chosen = bin == null ? null : bin.from();
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.cybersicilian.exile_core.ledger.Ledger.Act(
                com.cybersicilian.exile_core.ledger.Ledger.Action.HISTORY_YEARS, bin == null ? "" : bin.from() + "," + bin.to()));
        search.scroll(0).home();
        search.scroll(1).home();
    }

    private static int known(List<Timeline.Year> years) { return years.stream().mapToInt(Timeline.Year::known).sum(); }

    /** A stretch's column, growing away from the line: what is known hatched in ink, then glimpsed in blue, then the blanks in outline. */
    private static void stack(LedgerCtx c, int x, int w, int base, int dir, Timeline.Bin b, int tallest) {
        if (tallest == 0) return;
        int at = 0;
        int[] counts = {b.known(), b.glimpsed(), b.blank()}, colours = {INK, RESONANT, FADED};
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) continue;
            int h = Math.max(2, Math.round(counts[i] * (BAND - 4) / (float) tallest));
            h = Math.min(h, BAND - 1 - at);
            if (h <= 0) return;
            int y0 = dir < 0 ? base - at - h : base + at;
            if (i < 2) LedgerInk.hatched(c.g(), x, y0, w, h, colours[i]);
            else if (w > 2 && h > 2) LedgerInk.outline(c.g(), x, y0, w, h, colours[i]);
            else c.g().fill(x, y0, x + w, y0 + h, PAPER_EDGE);
            at += h;
        }
    }

    private static List<Component> tip(Timeline.Bin here, Timeline.Bin world) {
        List<Component> tip = new ArrayList<>();
        tip.add(span(world));
        tip.add(tr("history.here", here.known()));
        tip.add(tr("history.bin", world.known(), world.glimpsed()));
        if (world.blank() > 0) tip.add(tr("history.blank", world.blank()));
        return tip;
    }

    private static Component span(Timeline.Bin b) {
        return b.from() == b.to() ? tr("history.year", year(b.from())) : tr("history.years", year(b.from()), year(b.to()));
    }

    /** A year of the Fall; those before it are counted back from it. */
    private static String year(long year) { return year > 0 ? Long.toString(year) : tr("history.before", 1 - year).getString(); }

    private static List<Filter<HistoryPage.Row>> filters() {
        return SORTS.entrySet().stream().map(e -> new Filter<HistoryPage.Row>("sort", e.getKey().name(), e.getValue(), sort(e.getKey()),
                r -> r.sort() == e.getKey())).toList();
    }

    private static Component sort(EventSort s) { return tr("history.sort." + s.name().toLowerCase(Locale.ROOT)); }

    /**
     * The events of the chosen years that the search keeps, newest first, from this list's scroll on, as annals on ruled
     * paper: a red heading for each year, each event's sort in the margin (named on hover).
     */
    private void list(LedgerCtx c, HistoryPage page, Timeline.Bin open, boolean here, int x, int top) {
        int lines = Math.max(1, (c.bottom() - 11 - top) / LINE), foot = top + lines * LINE;
        LedgerInk.ruled(c.g(), x, top, w(), lines, LINE, MARGIN);
        List<HistoryPage.Row> rows = search.kept().stream().filter(r -> r.here() == here && (open == null || open.holds(r.year()))).toList();
        if (rows.isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr(here && open == null && !search.active() ? "history.none_here" : "history.none"),
                    x + MARGIN, top + 1, w() - MARGIN, FADED);
            return;
        }
        ListScroll scroll = search.scroll(here ? 0 : 1);
        int y = top, first = scroll.from(rows.size(), 1, x, top, w(), c.bottom() - top), i = first;
        Long headed = null;
        for (; i < rows.size(); i++) {
            HistoryPage.Row r = rows.get(i);
            boolean head = headed == null || headed != r.year();
            List<FormattedCharSequence> said = c.font().split(text(r), w() - MARGIN - 2);
            if (y + ((head ? 1 : 0) + said.size()) * LINE > foot && y > top) break;
            if (head) {
                headed = r.year();
                LedgerInk.dated(c.g(), c.font(), tr("history.year", year(r.year())).getVisualOrderText(), x + MARGIN, y, LINE);
                y += LINE;
            }
            int from = y;
            LedgerInk.smallItem(c.g(), new ItemStack(SORTS.getOrDefault(r.sort(), Items.BOOK)), x, y + 1);
            for (FormattedCharSequence line : said) {
                if (y + LINE > foot) break;
                c.g().drawString(c.font(), line, x + MARGIN, y + 1, r.known() ? INK : RESONANT, false);
                y += LINE;
            }
            c.hot().add(x, from, MARGIN - 4, LINE, null, List.of(sort(r.sort())));
            if (r.trail()) site(c, r, x, from, y - from);
        }
        scroll.arrows(c.g(), c.font(), x + MARGIN, c.bottom() - 9, Math.max(1, i - first), c.hot());
        if (i < rows.size()) c.text(tr("history.more", rows.size() - i), x + MARGIN + 44, c.bottom() - 9, FADED);
    }

    /**
     * A trail's row is one click from going there (#2554): the click stands the Works beam (a gilt column for you alone) on
     * the site, at its ground where the land is loaded and at your height where it isn't; a second click puts it out.
     */
    private static void site(LedgerCtx c, HistoryPage.Row r, int x, int y, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || h <= 0) return;
        int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.x(), r.z());
        GlobalPos at = GlobalPos.of(mc.level.dimension(), new BlockPos(r.x(), ground > mc.level.getMinBuildHeight() ? ground : mc.player.getBlockY(), r.z()));
        boolean on = WorksBeam.marked(at);
        if (on) c.g().fill(x + MARGIN - 3, y, x + MARGIN - 2, y + h - 1, GOLD);
        c.hot().add(x + MARGIN, y, w() - MARGIN, h, () -> WorksBeam.toggle(at), List.of(tr(on ? "history.site_unmark" : "history.site_mark")));
    }

    /**
     * A known event's own line; a glimpsed one's sort (its year heads it), and which way it lies for a historian on its
     * trail. Searched by these words and the year.
     */
    private static Component text(HistoryPage.Row r) {
        if (r.known()) return Component.literal(r.line());
        var out = tr("history.glimpsed", sort(r.sort())).copy();
        var player = Minecraft.getInstance().player;
        if (r.trail() && player != null) out.append(", ").append(PlacesPage.way(r.x() - player.getX(), r.z() - player.getZ()));
        return out;
    }
}
