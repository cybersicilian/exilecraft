package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's Home page (docs/houses.md). On the left the house as a surveyor drew it ({@link HomePlan}), the rooms in
 * a table under it with their quality, aesthetics and hearth marks, and what they come to together; on the right the
 * room pointed at ({@link HomeRoomPage}). A room is shown by pointing at its row, or by clicking it on the plan;
 * pointing at the quality or aesthetics heading shades the plan by it.
 */
final class HomePage {
    /** What each lack looks like: a small sketch of the thing, struck through in red ink. */
    private static final Map<String, Item> LACK = Map.of(
            "no_light", Items.LANTERN, "no_door", Items.OAK_DOOR, "too_low", Items.LADDER,
            "too_small", Items.OAK_PLANKS, "too_big", Items.STONE_BRICKS, "not_enclosed", Items.GLASS_PANE,
            "unsealed", Items.IRON_DOOR);

    static final int ROW_H = 11, BED_RED = 0xFFA83030, GREEN_INK = 0xFF3E7A34;
    private static final int HEARTHS = 30, FIGURE = 34, MIN_PLAN = 90;

    /** The room on the right-hand page, by its place in the home; kept while the game runs, as the open page is. */
    private static int selected = -1;

    /** How the table is ordered: a click on a heading orders by it, a second click goes back to the best rooms first. */
    enum Sort {
        BEST, QUALITY, AESTHETICS, NAME;

        Comparator<Integer> order(LedgerView.Home h) {
            return switch (this) {
                case BEST -> Comparator.comparingDouble((Integer i) -> -h.rooms().get(i).room().score());
                case QUALITY -> Comparator.comparingDouble((Integer i) -> -h.rooms().get(i).room().reading().quality());
                case AESTHETICS -> Comparator.comparingDouble((Integer i) -> -h.rooms().get(i).room().reading().aesthetics());
                case NAME -> Comparator.comparing((Integer i) -> roomName(h.rooms().get(i).room().type()).getString());
            };
        }
    }

    private static Sort sort = Sort.BEST;

    /** More rooms than this and the table gets its search line. */
    private static final int SEARCH_FROM = 4;

    /** The rooms' search: by kind and by what they lack. The screen routes keys to it on this page. */
    static final ListSearch<LedgerView.HomeRoom> SEARCH = new ListSearch<>(r -> roomName(r.room().type()).getString() + " "
            + String.join(" ", r.room().problems().stream().map(p -> tr("lack." + p).getString()).toList()));

    /** Icon filters: rooms that lack something, and rooms the home counts in full. */
    private static List<ListSearch.Filter<LedgerView.HomeRoom>> filters() {
        return List.of(
                new ListSearch.Filter<>("state", "lacking", Items.BARRIER, tr("rooms_lacking"), r -> !r.room().problems().isEmpty()),
                new ListSearch.Filter<>("state", "counted", Items.RED_BED, tr("rooms_counted"),
                        r -> r.room().problems().isEmpty() && r.share() >= 1));
    }

    /** Orders the table by {@code by}, or back to the best rooms first when it already is. */
    private static void sortBy(Sort by) { sort = sort == by ? Sort.BEST : by; }

    private HomePage() {}

    static Component roomName(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }

    /** A home's or room's score to a tenth, at your Precision (#2142): exact from Dead On, "ish" below. */
    static String figure(double v) {
        int level = com.cybersicilian.exile_core.skills.Senses.precision();
        return Figures.exact(level) ? String.format(Locale.ROOT, "%.1f", v) : Figures.read(v, 1, false, level);
    }

    static void draw(LedgerCtx c) {
        LedgerView.Home h = c.view().home();
        int x = c.lx(), y = c.top() + 20;
        c.header(tr("home_title"), x);
        here(c, h.here(), x, c.bottom() - 9);
        if (!h.found() || h.rooms().isEmpty() || h.width() <= 0 || h.depth() <= 0) {
            empty(c, h, x, y);
            c.header(tr("rooms_title"), c.rx());
            return;
        }
        // Search and filters over the rooms once there are enough to look for one (2026-12-09, the Rooms table).
        if (h.rooms().size() > SEARCH_FROM) {
            y = SEARCH.draw(c.g(), c.font(), x, y, w(), h.rooms(), filters(), c.hot());
        }
        List<LedgerView.HomeRoom> kept = h.rooms().size() > SEARCH_FROM ? SEARCH.kept() : h.rooms();
        List<Integer> order = IntStream.range(0, h.rooms().size()).boxed().filter(i -> kept.contains(h.rooms().get(i)))
                .sorted(sort.order(h)).toList();
        if (order.isEmpty()) order = IntStream.range(0, h.rooms().size()).boxed().sorted(sort.order(h)).toList();
        if (selected < 0 || selected >= h.rooms().size()) selected = order.get(0);

        int foot = c.bottom() - 24;
        int rows = Math.max(1, Math.min(order.size(), (foot - 4 - 11 - 4 - y - MIN_PLAN) / ROW_H));   // the rest scroll
        int rowsTop = foot - 4 - rows * ROW_H, head = rowsTop - 11;
        int from = SEARCH.scroll().from(order.size(), rows, x, rowsTop, w(), rows * ROW_H);
        int row = c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= rowsTop ? (c.mouseY() - rowsTop) / ROW_H : -1;
        if (row >= 0 && row < rows && from + row < order.size()) selected = order.get(from + row);
        HomePlan.Shade shade = head(c, x, head);
        HomePlan.draw(c, h, x, y, head - 4 - y, selected, shade, i -> selected = i);
        for (int i = 0; i < rows && from + i < order.size(); i++) row(c, h, order.get(from + i), x, rowsTop + i * ROW_H);
        SEARCH.scroll().arrows(c.g(), c.font(), x + w() / 2 - 12, head, rows, c.hot());
        reckoning(c, h, x, foot);
        HomeRoomPage.draw(c, selected, h.rooms().get(selected));
    }

    /** An empty plot: a dashed outline, a bed and a door sketched in, and one line in the margin. */
    private static void empty(LedgerCtx c, LedgerView.Home h, int x, int y) {
        GuiGraphics g = c.g();
        int bx = x + 24, by = y + 18, bw = w() - 48, bh = 70;
        dashed(g, bx, by, bw, bh);
        g.renderItem(new ItemStack(Items.RED_BED), bx + 8, by + 8);
        g.renderItem(new ItemStack(Items.OAK_DOOR), bx + bw / 2 - 8, by + bh - 8);
        if (h.present()) sketch(g, Items.GLASS_PANE, bx + bw - 22, by + 6, 16);
        c.wrap(tr(h.present() ? "home_draughty" : "home_none"), x, by + bh + 10, FADED);
    }

    static void dashed(GuiGraphics g, int x, int y, int bw, int bh) {
        for (int i = 0; i < bw; i += 4) { g.fill(x + i, y, x + Math.min(bw, i + 2), y + 1, FADED); g.fill(x + i, y + bh - 1, x + Math.min(bw, i + 2), y + bh, FADED); }
        for (int i = 0; i < bh; i += 4) { g.fill(x, y + i, x + 1, y + Math.min(bh, i + 2), FADED); g.fill(x + bw - 1, y + i, x + bw, y + Math.min(bh, i + 2), FADED); }
    }

    // ---- The table ---------------------------------------------------------------------------------------------

    /** The table's headings; returns what the one pointed at shades the plan by. */
    private static HomePlan.Shade head(LedgerCtx c, int x, int y) {
        HomePlan.north(c.g(), x + 1, y);
        int aesthetics = x + w() - HEARTHS - 4;
        boolean q = heading(c, "quality", aesthetics - FIGURE, y, Sort.QUALITY), a = heading(c, "aesthetics", aesthetics, y, Sort.AESTHETICS);
        int nameW = c.font().width(tr("rooms_by_name"));
        c.text(tr("rooms_by_name"), x + 10, y, sort == Sort.NAME ? RED_INK : FADED);
        c.hot().add(x + 10, y, nameW, 10, () -> sortBy(Sort.NAME), List.of(tr("rooms_sort_tip")));
        c.g().fill(x, y + 10, x + w(), y + 11, PAPER_EDGE);
        return q ? HomePlan.Shade.QUALITY : a ? HomePlan.Shade.AESTHETICS : HomePlan.Shade.KIND;
    }

    private static boolean heading(LedgerCtx c, String stat, int xRight, int y, Sort by) {
        c.g().blitSprite(sprite("stat/" + stat), xRight - 8, y + 1, 8, 8);
        int x = xRight - FIGURE + 2;
        if (sort == by) c.g().fill(x, y + 9, xRight, y + 10, RED_INK);
        c.hot().add(x, y, FIGURE, 10, () -> sortBy(by),
                List.of(tr(stat).copy().withStyle(ChatFormatting.GOLD), tr(stat + "_tip"), tr("rooms_sort_tip")));
        return c.mouseX() >= x && c.mouseX() < x + FIGURE && c.mouseY() >= y && c.mouseY() < y + 10;
    }

    /** One room: its wash and kind, what it lacks, its quality, aesthetics and hearth marks. */
    private static void row(LedgerCtx c, LedgerView.Home h, int index, int x, int y) {
        GuiGraphics g = c.g();
        LedgerView.HomeRoom hr = h.rooms().get(index);
        HouseData.Room r = hr.room();
        boolean on = index == selected, pending = r.source().equals("pending"), counts = r.problems().isEmpty() && hr.share() > 0;
        if (on) g.fill(x - 3, y - 1, x + w() + 3, y + ROW_H - 1, 0x338C785A);
        g.fill(x, y + 1, x + 6, y + 7, INK);
        g.fill(x + 1, y + 2, x + 5, y + 6, HomePlan.wash(r.type()));
        int aesthetics = x + w() - HEARTHS - 4, quality = aesthetics - FIGURE, lack = quality - FIGURE + 6;
        MutableComponent name = roomName(r.type()).copy();
        if (hr.share() > 0 && hr.share() < 1) name.append(" ¼");
        if (pending) name.append("…").withStyle(ChatFormatting.ITALIC);
        int room = lack - 9 * r.problems().size() - x - 12;
        g.drawString(c.font(), c.font().substrByWidth(name, room).getString(), x + 10, y, on ? RED_INK : counts && !pending ? INK : FADED, false);
        for (int i = 0; i < r.problems().size(); i++) lack(g, r.problems().get(i), lack - 9 * (i + 1), y - 1, 8);
        c.right(figure(r.reading().quality()), quality, y, counts ? INK : FADED);
        boolean stale = r.reading().changed();
        c.right(r.reading().assessed() ? figure(r.reading().aesthetics()) : "–", aesthetics, y, stale ? RED_INK : counts && r.reading().assessed() ? INK : FADED);
        hearths(g, hr.tier(), x + w() - HEARTHS, y + 1, 5);
        c.hot().add(x, y - 1, w(), ROW_H, () -> selected = index, tip(hr));
    }

    /** A room's tier as hearth marks, 0 to 5. */
    static void hearths(GuiGraphics g, int tier, int x, int y, int size) {
        for (int k = 0; k < 5; k++) {
            int px = x + k * (size + 1);
            g.fill(px, y, px + size, y + size, k < tier ? GOLD : PAPER_EDGE);
            if (k < tier) g.fill(px + 1, y, px + size - 1, y + 1, 0xFFE8C860);
        }
    }

    private static List<Component> tip(LedgerView.HomeRoom hr) {
        List<Component> tip = new ArrayList<>();
        tip.add(roomName(hr.room().type()));
        for (String p : hr.room().problems()) tip.add(tr("lack." + p).copy().withStyle(ChatFormatting.RED));
        if (hr.room().problems().isEmpty()) share(hr.share(), tip);
        return tip;
    }

    /** Says so when the house counts the room for less than all of it. */
    static void share(double share, List<Component> tip) {
        if (share >= 1) return;
        tip.add(tr(share > 0 ? "room_quarter" : "room_uncounted").copy().withStyle(ChatFormatting.GRAY));
    }

    /** What the counted rooms come to, and the home's part of the reckoning. */
    private static void reckoning(LedgerCtx c, LedgerView.Home h, int x, int y) {
        double quality = 0, aesthetics = 0;
        for (LedgerView.HomeRoom r : h.rooms()) {
            quality += r.share() * r.room().reading().quality();
            aesthetics += r.share() * r.room().reading().aesthetics();
        }
        c.g().fill(x, y - 3, x + w(), y - 2, INK);
        int aRight = x + w() - HEARTHS - 4, qRight = aRight - FIGURE;
        c.text(tr("home", figure(h.score())), x, y, INK);
        c.right(figure(quality), qRight, y, INK);
        c.right(figure(aesthetics), aRight, y, INK);
        c.right(h.rested() ? mult(h.multiplier()) : tr("unrested").getString(), x + w(), y, h.rested() ? RESONANT : RED_INK);
        c.hot().add(x, y - 1, w(), 10, null, h.rested() ? List.of(tr("home_tip")) : List.of(tr("home_tip"), tr("unrested_tip")));
    }

    /** The climate where you stood when the book opened (#807): the bee meter's reading, from the one climate source. */
    private static void here(LedgerCtx c, LedgerView.Here here, int x, int y) {
        if (!here.read()) return;
        c.text(tr("here", String.format(Locale.ROOT, "%.0f", here.tempC()), String.format(Locale.ROOT, "%.0f", here.humidity() * 100)), x, y, FADED);
        List<Component> tip = new ArrayList<>();
        tip.add(tr(here.indoors() ? "here_indoors" : "here_outdoors", tr("warmth." + here.warmth().id()), tr("wetness." + here.wetness().id())));
        if (!here.beeTemperature().isEmpty()) {
            tip.add(tr("here_bees", Component.translatable(here.beeTemperature()), Component.translatable(here.beeHumidity()))
                    .copy().withStyle(ChatFormatting.GOLD));
        }
        if (!here.cropBands().isEmpty()) {
            net.minecraft.network.chat.MutableComponent bands = Component.empty();
            for (int i = 0; i < here.cropBands().size(); i++) {
                if (i > 0) bands.append(", ");
                String id = here.cropBands().get(i);
                bands.append(Component.translatableWithFallback("exile_core.crop_band." + id, id));
            }
            tip.add(tr("here_crops", bands).copy().withStyle(ChatFormatting.GREEN));
        }
        c.hot().add(x, y - 1, w(), 10, null, tip);
    }

    // ---- Sketches ----------------------------------------------------------------------------------------------

    /** What a lack looks like, 8 or 16 wide, struck through. */
    static void lack(GuiGraphics g, String problem, int x, int y, int size) {
        Item item = LACK.get(problem);
        if (item != null) sketch(g, item, x, y, size);
    }

    private static void sketch(GuiGraphics g, Item item, int x, int y, int size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1f);
        g.renderItem(new ItemStack(item), 0, 0);
        g.pose().popPose();
        strike(g, x, y, size);
    }

    /** A stroke of red ink across a sketch. */
    static void strike(GuiGraphics g, int x, int y, int size) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the item
        for (int i = 0; i < size; i++) g.fill(x + i, y + size - 1 - i, x + i + 1 + size / 16, y + size - i, RED_INK);
        g.pose().popPose();
    }

    /** A tick in green ink over a sketch's corner, 7 wide. */
    static void tick(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        for (int i = 0; i < 7; i++) {
            int py = y + (i < 2 ? 3 + i : 5 - (i - 2));
            g.fill(x + i, py, x + i + 1, py + 2, GREEN_INK);
        }
        g.pose().popPose();
    }
}
