package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.ResearchPage;
import com.cybersicilian.exile_core.ledger.ResearchPage.Kit;
import com.cybersicilian.exile_core.ledger.ResearchPage.Tech;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's Research page (#3256, #1145, #22): a scannable table across both pages listing each act's technologies
 * with cost (kits × units), progress, prerequisites and unlocks. One click queues a technology (and its missing
 * prerequisites) or removes a queued one; while open, the page refreshes every two seconds so units rise live as a lab
 * eats kits.
 */
final class ResearchSpread {
    private static final int ROW = 13, ASK_MS = 2000;
    private static final int DONE_INK = 0xFF3E6A2A;

    enum Col { STATE, ACT, TECH, COST, PROGRESS, QUEUE }

    private Col sort = Col.ACT;
    private boolean reversed;
    private long seenVersion = -1;
    private long asked;
    final ListSearch<Tech> search = new ListSearch<>(tr("research.search"), this::words, 1);

    private void ask() {
        long now = System.currentTimeMillis();
        if (now - asked < ASK_MS || Minecraft.getInstance().getConnection() == null) return;
        asked = now;
        LedgerClient.requestResearch();
    }

    void draw(LedgerCtx c) {
        ask();
        ResearchPage page = ResearchPage.latest;
        if (seenVersion != ResearchPage.version) {
            seenVersion = ResearchPage.version;
            search.reread();
        }
        int x = c.lx(), rx = c.rx(), wide = w();
        c.header(tr("tab.research"), x);
        c.header(tr("research.reading"), rx);
        long done = page.techs().stream().filter(Tech::done).count();
        c.right(tr("research.count", done, page.techs().size()).getString(), x + wide, c.top() + 3, FADED);
        Map<String, Tech> byId = new HashMap<>(page.techs().size());
        for (Tech t : page.techs()) byId.put(t.id(), t);
        Tech active = page.head().isEmpty() ? null : byId.get(page.head());
        if (active != null) {
            String headText = ResearchPage.title(active.id()) + " " + active.units() + "/" + active.count();
            c.right(c.font().plainSubstrByWidth(headText, wide - 70), rx + wide, c.top() + 3, RESONANT);
        } else {
            c.right(tr("research.idle").getString(), rx + wide, c.top() + 3, FADED);
        }
        if (page.techs().isEmpty()) {
            c.wrap(tr("research.empty"), x, c.top() + 20, FADED);
            return;
        }
        int y = search.draw(c.g(), c.font(), x, c.top() + 16, wide, page.techs(), filters(), c.hot());
        heads(c, x, rx, y);
        y += ROW;
        List<Tech> rows = new ArrayList<>(search.kept());
        rows.sort(order(page));
        int bankH = page.bank().isEmpty() ? 0 : 14;
        int fit = Math.max(1, (c.bottom() - 11 - bankH - y) / ROW);
        int from = search.scroll().from(rows.size(), fit, x, y, rx + wide - x, c.bottom() - bankH - y);
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, y += ROW) {
            row(c, page, byId, rows.get(i), x, rx, y);
        }
        search.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, fit, c.hot());
        if (!page.bank().isEmpty()) drawBank(c, page, rx, c.bottom() - 12, wide);
    }

    // ---- Table -----------------------------------------------------------------------------------------------------

    private void heads(LedgerCtx c, int x, int rx, int y) {
        int wide = w();
        DuskArt.diamond(c.g(), x + 3, y + 3, 2, sort == Col.STATE ? GOLD : FADED);
        c.hot().add(x, y - 1, 8, 10, () -> sortBy(Col.STATE), List.of(tr("research.col.state")));
        head(c, Col.ACT, x + 10, y, 22);
        head(c, Col.TECH, x + 34, y, wide - 34);
        head(c, Col.COST, rx, y, wide - 78);
        head(c, Col.PROGRESS, rx + wide - 74, y, 48);
        head(c, Col.QUEUE, rx + wide - 22, y, 22);
        c.g().fill(x, y + 9, x + wide, y + 10, PAPER_EDGE);
        c.g().fill(rx, y + 9, rx + wide, y + 10, PAPER_EDGE);
    }

    private void head(LedgerCtx c, Col col, int x, int y, int width) {
        Component name = tr("research.col." + col.name().toLowerCase(Locale.ROOT));
        String label = name.getString();
        String text = sort == col ? (reversed ? "▲" : "▼") + label : label;
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(text, width), x, y, sort == col ? GOLD : FADED, false);
        c.hot().add(x, y - 1, width, 10, () -> sortBy(col), List.of(name));
    }

    private void sortBy(Col col) {
        reversed = sort == col && !reversed;
        sort = col;
        search.scroll().home();
    }

    private void row(LedgerCtx c, ResearchPage page, Map<String, Tech> byId, Tech t, int x, int rx, int y) {
        int wide = w();
        boolean isHead = t.id().equals(page.head());
        int dot = t.done() ? DONE_INK : isHead ? RESONANT : t.queued() ? GOLD : FADED;
        int ink = t.done() ? FADED : isHead ? RESONANT : t.queued() ? GOLD : INK;
        if (isHead) {
            c.g().fill(x - 2, y - 1, x + wide + 2, y + ROW - 2, 0x223F7FB8);
            c.g().fill(rx - 2, y - 1, rx + wide + 2, y + ROW - 2, 0x223F7FB8);
        }
        DuskArt.diamond(c.g(), x + 3, y + 4, 2, dot);
        String act = t.act() > 0 ? "A" + t.act() : "—";
        c.g().drawString(c.font(), act, x + 10, y + 1, FADED, false);
        String title = ResearchPage.title(t.id());
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(title, wide - 34), x + 34, y + 1, ink, false);

        // Right page: kits × count, progress, queue badge
        int kx = rx;
        int shown = 0;
        for (Kit k : t.kits()) {
            if (shown >= 3) break;
            item(c, itemOf(k.item()), kx, y);
            kx += 11;
            if (k.count() > 1) {
                String m = "×" + k.count();
                c.g().drawString(c.font(), m, kx, y + 1, FADED, false);
                kx += c.font().width(m) + 1;
            }
            shown++;
        }
        c.g().drawString(c.font(), "×" + t.count(), kx + 2, y + 1, t.done() ? FADED : INK, false);

        int progRight = rx + wide - 26;
        if (t.done()) {
            LedgerInk.right(c.g(), c.font(), "✓", progRight, y + 1, DONE_INK);
        } else {
            String prog = t.units() + "/" + t.count();
            LedgerInk.right(c.g(), c.font(), prog, progRight, y + 1, isHead ? RESONANT : t.units() > 0 ? INK : FADED);
            if (t.units() > 0 || isHead) {
                int barW = 42, bx = progRight - barW, by = y + ROW - 3;
                int fill = Math.min(barW, Math.round(barW * (t.units() / (float) Math.max(1, t.count()))));
                c.g().fill(bx, by, bx + barW, by + 1, PAPER_SHADE);
                if (fill > 0) c.g().fill(bx, by, bx + fill, by + 1, isHead ? RESONANT : GOLD);
            }
        }

        String badge = t.done() ? "✓" : isHead ? "▸" : t.queued() ? "#" + (t.queueIndex() + 1) : "+";
        int badgeColour = t.done() ? DONE_INK : isHead ? RESONANT : t.queued() ? GOLD : FADED;
        LedgerInk.right(c.g(), c.font(), badge, rx + wide, y + 1, badgeColour);

        Runnable click = t.done() ? null : () -> c.send().accept(
                t.queued() ? Ledger.Action.RESEARCH_DEQUEUE : Ledger.Action.RESEARCH_QUEUE, t.id());
        List<Component> tip = tip(page, byId, t, isHead);
        c.hot().add(x, y - 1, wide, ROW - 1, click, tip);
        c.hot().add(rx, y - 1, wide, ROW - 1, click, tip);
    }

    private static void drawBank(LedgerCtx c, ResearchPage page, int rx, int y, int wide) {
        c.g().fill(rx, y - 2, rx + wide, y - 1, PAPER_EDGE);
        Component label = tr("research.bank");
        c.g().drawString(c.font(), label, rx, y + 1, FADED, false);
        int x = rx + c.font().width(label) + 4;
        for (Map.Entry<String, Integer> e : page.bank().entrySet()) {
            String count = String.valueOf(e.getValue());
            int need = 12 + c.font().width(count) + 4;
            if (x + need > rx + wide) break;
            ItemStack stack = itemOf(e.getKey());
            item(c, stack, x, y);
            c.g().drawString(c.font(), count, x + 11, y + 1, INK, false);
            c.hot().add(x, y - 1, need, 11, null, List.of(
                    stack.isEmpty() ? Component.literal(e.getKey()) : stack.getHoverName(),
                    tr("research.banked", e.getValue())));
            x += need;
        }
    }

    private static List<Component> tip(ResearchPage page, Map<String, Tech> byId, Tech t, boolean isHead) {
        List<Component> tip = new ArrayList<>();
        String title = ResearchPage.title(t.id());
        tip.add(t.act() > 0 ? tr("research.tip_title", t.act(), title) : Component.literal(title));
        tip.add(Component.literal(t.id()).withStyle(ChatFormatting.DARK_GRAY));
        if (t.done()) {
            tip.add(tr("research.status_done").copy().withStyle(ChatFormatting.GREEN));
        } else if (isHead) {
            tip.add(tr("research.status_active", t.units(), t.count()).copy().withStyle(ChatFormatting.AQUA));
        } else if (t.queued()) {
            tip.add(tr("research.status_queued", t.queueIndex() + 1, t.units(), t.count()).copy().withStyle(ChatFormatting.GOLD));
        } else {
            tip.add(tr("research.status_open", t.units(), t.count()).copy().withStyle(ChatFormatting.GRAY));
        }
        for (Kit k : t.kits()) {
            ItemStack stack = itemOf(k.item());
            Component name = stack.isEmpty() ? Component.literal(k.item()) : stack.getHoverName();
            int banked = page.bank().getOrDefault(k.item(), 0);
            int total = k.count() * t.count();
            tip.add(tr(banked > 0 ? "research.cost_banked" : "research.cost",
                    name, k.count(), t.count(), total, banked).copy().withStyle(ChatFormatting.GRAY));
        }
        if (!t.prerequisites().isEmpty()) {
            List<String> names = new ArrayList<>(t.prerequisites().size());
            for (String pre : t.prerequisites()) {
                Tech pt = byId.get(pre);
                boolean met = pt != null && pt.done();
                names.add((met ? "✓ " : "· ") + ResearchPage.title(pre));
            }
            tip.add(tr("research.prereqs", String.join(", ", names)).copy().withStyle(ChatFormatting.GRAY));
        }
        if (t.unlockTotal() > 0) {
            List<String> names = new ArrayList<>(t.unlocks().size());
            for (String u : t.unlocks()) {
                ItemStack stack = itemOf(u);
                names.add(stack.isEmpty() ? ResearchPage.title(u) : stack.getHoverName().getString());
            }
            int more = Math.max(0, t.unlockTotal() - names.size());
            String summary = more > 0
                    ? tr("research.unlocks_more", String.join(", ", names), more).getString()
                    : String.join(", ", names);
            tip.add(tr("research.unlocks", t.unlockTotal(), summary).copy().withStyle(ChatFormatting.GRAY));
        }
        if (!t.done()) {
            tip.add(tr(t.queued() ? "research.click_dequeue" : "research.click_queue").copy().withStyle(ChatFormatting.GOLD));
        }
        return tip;
    }

    private static ItemStack itemOf(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** An item at 10 px, or a dash for an unknown id. */
    private static void item(LedgerCtx c, ItemStack s, int x, int y) {
        if (s.isEmpty()) {
            c.g().drawString(c.font(), "·", x + 3, y + 1, FADED, false);
            return;
        }
        c.g().pose().pushPose();
        c.g().pose().translate(x, y, 0);
        c.g().pose().scale(0.625f, 0.625f, 1f);
        c.g().renderItem(s, 0, 0);
        c.g().pose().popPose();
    }

    // ---- Sorting, filters, search ----------------------------------------------------------------------------------

    private static int stateRank(ResearchPage page, Tech t) {
        if (t.id().equals(page.head())) return 0;
        if (t.queued()) return 1;
        if (!t.done()) return 2;
        return 3;
    }

    private Comparator<Tech> order(ResearchPage page) {
        Comparator<Tech> byOrder = Comparator.comparingInt(Tech::order).thenComparing(Tech::id);
        Comparator<Tech> by = switch (sort) {
            case STATE -> Comparator.comparingInt((Tech t) -> stateRank(page, t))
                    .thenComparingInt(t -> t.queued() ? t.queueIndex() : Integer.MAX_VALUE);
            case ACT -> Comparator.comparingInt(Tech::act);
            case TECH -> Comparator.comparing(t -> ResearchPage.title(t.id()).toLowerCase(Locale.ROOT));
            case COST -> Comparator.comparingInt(Tech::count);
            case PROGRESS -> Comparator.comparingDouble((Tech t) -> t.done() ? 2.0 : -(t.units() / (double) Math.max(1, t.count())));
            case QUEUE -> Comparator.comparingInt((Tech t) -> t.queued() ? t.queueIndex() : t.done() ? Integer.MAX_VALUE : Integer.MAX_VALUE - 1);
        };
        by = by.thenComparing(byOrder);
        return reversed ? by.reversed() : by;
    }

    private List<Filter<Tech>> filters() {
        return List.of(
                new Filter<>("state", "open", Items.PAPER, tr("research.filter.open"), t -> !t.done()),
                new Filter<>("state", "queued", Items.CLOCK, tr("research.filter.queued"), Tech::queued),
                new Filter<>("state", "done", Items.WRITTEN_BOOK, tr("research.filter.done"), Tech::done));
    }

    private String words(Tech t) {
        StringBuilder sb = new StringBuilder();
        sb.append(ResearchPage.title(t.id())).append(' ').append(t.id());
        if (t.act() > 0) sb.append(" act ").append(t.act()).append(" act").append(t.act());
        for (Kit k : t.kits()) {
            sb.append(' ').append(k.item());
            ItemStack s = itemOf(k.item());
            if (!s.isEmpty()) sb.append(' ').append(s.getHoverName().getString());
        }
        for (String u : t.unlocks()) {
            sb.append(' ').append(u);
            ItemStack s = itemOf(u);
            if (!s.isEmpty()) sb.append(' ').append(s.getHoverName().getString());
        }
        return sb.toString();
    }
}
