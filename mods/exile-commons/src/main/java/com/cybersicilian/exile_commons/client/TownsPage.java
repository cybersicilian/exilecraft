package com.cybersicilian.exile_commons.client;

import static com.cybersicilian.exile_commons.world.TownBook.*;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_commons.law.talk.TalkLines;
import com.cybersicilian.exile_core.ledger.client.LedgerCtx;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerPages;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.ledger.client.ListScroll;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The register stays in place while the reader compares the same subject across towns. */
@EventBusSubscriber(modid = ExileCommons.MOD_ID, value = Dist.CLIENT)
public final class TownsPage implements LedgerPages.Page {
    private static final TownsPage PAGE = new TownsPage();
    private static final int ROW = 18, STEP = 15, GREEN = 0xFF29553F, MUTED = 0xFF6A5438;
    private static final Tab[] TABS = Tab.values();
    private final List<ListSearch.Filter<Entry>> filters = List.of(
            new ListSearch.Filter<>("law", "heat", Items.IRON_BARS, tr("flagged"), e -> e.heat() > 0 || e.pending() > 0));
    private final EnumMap<Tab, List<Line>> pages = new EnumMap<>(Tab.class);
    private final ListScroll detail = new ListScroll();
    private WeakReference<Screen> book = new WeakReference<>(null);
    private ListSearch<Entry> search = new ListSearch<>(Entry::name);
    private View view;
    private Entry selected;
    private Tab tab = Tab.TOWN;
    private int ticket;
    private boolean reveal, waiting;
    private int paintedWidth;
    private Tab paintedTab;
    private List<Ink> ink = List.of();
    private record Ink(Line source, Component label, String value) {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> LedgerPages.add(LedgerPages.Slot.TOWNS, PAGE));
    }

    @Override public Component label() { return tr("title"); }
    @Override public boolean shown() { return true; }
    @Override public ListSearch<Entry> search() { return search; }
    @Override public boolean scrolled(double x, double y, double dy) { return detail.scrolled(x, y, dy); }

    public static void accept(View update) {
        Minecraft mc = Minecraft.getInstance();
        if (update.open()) {
            LedgerPages.open(LedgerPages.Slot.TOWNS);
            PAGE.reset(mc.screen);
            PAGE.tab = update.tab();
        } else if (update.ticket() != PAGE.ticket || !(mc.screen instanceof LedgerScreen) || mc.screen != PAGE.book.get()) {
            return;
        }
        PAGE.receive(update);
    }

    private void reset(Screen screen) {
        book = new WeakReference<>(screen);
        ticket++;
        waiting = false;
        search = new ListSearch<>(Entry::name);
        view = null;
        selected = null;
        pages.clear();
        tab = Tab.TOWN;
        detail.home();
    }

    private void receive(View update) {
        reveal = view == null || view.window() != update.window();
        if (view != null && view.towns().equals(update.towns())) {
            update = new View(update.open(), update.tab(), update.ticket(), update.window(), update.total(),
                    update.selected(), view.towns(), update.lines());
        }
        if (reveal) search.scroll().home();
        if (selected == null || !selected.id().equals(update.selected())) detail.home();
        view = update;
        waiting = false;
        paintedTab = null;
        selected = view.towns().stream().filter(e -> e.id().equals(view.selected())).findFirst().orElse(null);
        for (Tab t : TABS) pages.put(t, update.lines().stream().filter(line -> line.tab() == t).toList());
    }

    private void request(UUID id, int window) {
        waiting = true;
        PacketDistributor.sendToServer(new Read(id, window, ++ticket));
    }

    @Override public void draw(LedgerCtx c) {
        Screen screen = Minecraft.getInstance().screen;
        if (book.get() != screen) {
            reset(screen);
            request(FIRST, 0);
        }
        c.header(label(), c.lx());
        if (view == null) {
            c.text(Component.translatable("exile_core.ledger.opening"), c.lx(), c.top() + 24, MUTED);
            return;
        }
        if (selected == null) {
            c.wrap(tr("empty"), c.lx(), c.top() + 24, MUTED);
            return;
        }
        register(c);
        details(c);
    }

    private void register(LedgerCtx c) {
        int x = c.lx(), right = x + w();
        int y = search.draw(c.g(), c.font(), x, c.top() + 21, w(), view.towns(), filters, c.hot()) + 2;
        int split = right - 84, standing = split - 9;
        c.text(tr("name"), x + 4, y, MUTED);
        c.right(tr("standing").getString(), standing, y, MUTED);
        c.text(tr("crime"), split, y, MUTED);
        y += 12;
        int rows = Math.max(1, (c.bottom() - y - 13) / ROW);
        List<Entry> visible = search.kept();
        if (reveal) {
            search.scroll().reveal(Math.max(0, visible.indexOf(selected)), rows);
            reveal = false;
        }
        int from = search.scroll().from(visible.size(), rows, x, y, w(), rows * ROW);
        if (visible.isEmpty()) c.text(tr("no_match"), x + 4, y + 4, MUTED);
        for (int i = from; i < visible.size() && i < from + rows; i++, y += ROW) {
            Entry e = visible.get(i);
            boolean on = selected.id().equals(e.id());
            wash(c, x, y, w(), ROW, on, i);
            String name = (e.here() ? "◆ " : "") + e.name();
            c.text(fit(c.font(), name, standing - x - 40), x + 5, y + 5, INK);
            c.right(signed(e.standing()), standing, y + 5, e.standing() < 0 ? RED_INK : e.standing() > 0 ? GREEN : INK);
            Component band = Component.translatable(TalkLines.band(Heat.band(e.heat())));
            String alert = e.pending() > 0 ? " !" : "";
            c.text(fit(c.font(), band.getString() + alert, 82), split, y + 5, e.heat() > 0 || e.pending() > 0 ? RED_INK : GREEN);
            List<Component> tip = List.of(e.here() ? tr("here", e.name()) : Component.literal(e.name()),
                    tr("summary", signed(e.standing()), e.heat(), e.pending()), tr("shortcut"));
            c.hot().add(x, y, standing - 33 - x, ROW, () -> choose(e, tab), tip);
            c.hot().add(standing - 33, y, split - standing + 33, ROW, () -> choose(e, Tab.RELATIONS), tip);
            c.hot().add(split, y, right - split, ROW, () -> choose(e, Tab.CRIME), tip);
        }
        int foot = c.bottom() - 10;
        search.scroll().arrows(c.g(), c.font(), x + w() / 2 - 16, foot, rows, c.hot());
        int part = view.window();
        if (part > 0) link(c, x, foot, "previous", () -> request(FIRST, part - 1));
        if ((part + 1) * WINDOW < view.total()) link(c, right - 70, foot, "next", () -> request(FIRST, part + 1));
        else c.right(visible.size() + " / " + view.total(), right - 2, foot, MUTED);
    }

    private void choose(Entry e, Tab section) {
        if (section != tab || !e.id().equals(selected.id())) detail.home();
        tab = section;
        if (waiting || !e.id().equals(selected.id())) request(e.id(), view.window());
    }

    private void details(LedgerCtx c) {
        int x = c.rx(), y = c.top();
        c.header(fit(c.font(), selected.name(), (w() - 20) * 4 / 5), x);
        c.hot().add(x, y, w() - 18, 13, null, List.of(Component.literal(selected.name())));
        c.text(Component.literal(waiting ? "…" : "↻"), x + w() - 13, y + 1, INK);
        c.hot().add(x + w() - 18, y, 18, 14, () -> request(selected.id(), view.window()), List.of(tr("refresh")));
        y += 20;
        for (Tab t : TABS) {
            int start = x + t.ordinal() * w() / TABS.length;
            int end = x + (t.ordinal() + 1) * w() / TABS.length;
            Component label = tr(t.name().toLowerCase(Locale.ROOT));
            boolean on = tab == t;
            wash(c, start, y, end - start - 1, ROW, on, 0);
            Component shown = fit(c.font(), label.getString(), end - start - 7);
            c.text(shown, (start + end - c.font().width(shown)) / 2, y + 5, on ? RED_INK : INK);
            c.hot().add(start, y, end - start, ROW, () -> {
                if (tab != t) detail.home();
                tab = t;
            }, List.of(label));
        }
        y += ROW + 5;
        int n = Math.max(1, (c.bottom() - y - 13) / STEP);
        if (paintedWidth != w() || paintedTab != tab) {
            paintedTab = tab;
            paintedWidth = w();
            ink = pages.get(tab).stream().flatMap(line -> layout(c.font(), line)).toList();
        }
        List<Ink> lines = ink;
        int from = detail.from(lines.size(), n, x, y, w(), n * STEP);
        for (int i = from; i < Math.min(lines.size(), from + n); i++, y += STEP) {
            Ink row = lines.get(i);
            Line line = row.source();
            boolean heading = line.style() == Style.HEADING;
            int ink = heading || line.style() == Style.WARNING ? RED_INK : INK;
            if (heading) c.g().hLine(x, x + w() - 1, y, PAPER_EDGE);
            else if (i % 2 == 0) c.g().fill(x, y, x + w(), y + STEP, 0x106A5438);
            boolean branch = vault(line);
            if (branch) DeskIcon.HOARD.paint(c.g(), x + 3, y, STEP - 1);
            c.text(row.label(), x + 4 + (branch ? STEP + 1 : 0), y + 3, line.style() == Style.NOTE ? MUTED : ink);
            if (line.percent() >= 0) {
                LedgerInk.bar(c.g(), x + w() - 104, y + 4, 66, 6, line.percent() / 100f, GREEN);
            }
            c.right(row.value(), x + w() - 4, y + 3, ink);
            if (branch) {
                c.hot().add(x, y, w(), STEP, selected.here() ? () -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null) return;
                    mc.setScreen(null);
                    mc.player.connection.sendCommand("finance desk");
                } : null, List.of(VAULT, line.value(), Component.literal(selected.here()
                        ? "Open Stocks, Options, Contracts and Portfolio" : "Visit this branch to trade.")));
            } else if (tab == Tab.TOWN && line.label().equals(tr("population"))) {
                c.hot().add(x, y, w(), STEP, this::showRoll, List.of(tr("roll")));
            } else if (tab == Tab.TOWN && line.style() == Style.HEADING && line.label().equals(tr("roll"))) {
                c.hot().add(x, y, w(), STEP, detail::home, List.of(tr("town")));
            } else if (c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y && c.mouseY() < y + STEP)
                c.hot().add(x, y, w(), STEP, null, row.value().isEmpty() ? List.of(line.label())
                        : List.of(line.label(), line.value()));
        }
        if (lines.size() > n) {
            detail.arrows(c.g(), c.font(), x + w() / 2 - 16, c.bottom() - 10, n, c.hot());
            c.right((from + 1) + "–" + Math.min(lines.size(), from + n) + " / " + lines.size(), x + w(), c.bottom() - 10, MUTED);
        }
    }

    private void showRoll() {
        for (int i = 0; i < ink.size(); i++) {
            Line row = ink.get(i).source();
            if (row.style() == Style.HEADING && row.label().equals(tr("roll"))) {
                detail.reveal(i, 1);
                return;
            }
        }
    }

    private static boolean vault(Line line) {
        return line.tab() == Tab.TOWN && line.label().equals(VAULT);
    }

    /** Wrap notes before pagination so every instruction can be read without hovering. */
    private static java.util.stream.Stream<Ink> layout(Font font, Line line) {
        if (line.tab() == Tab.TOWN && line.style() == Style.NOTE) {
            return font.getSplitter().splitLines(line.label(), w() - 8, net.minecraft.network.chat.Style.EMPTY)
                    .stream().map(part -> new Ink(line, Component.literal(part.getString()), ""));
        }
        String raw = line.value().getString();
        String value = fit(font, raw, w() / 2).getString();
        int room = w() - 8 - (line.percent() >= 0 ? 110 : value.isEmpty() ? 0 : font.width(value) + 8);
        boolean branch = vault(line);
        String title = branch ? Exchange.BANK : line.label().getString();
        return java.util.stream.Stream.of(new Ink(line, fit(font, title, room - (branch ? STEP + 1 : 0)), value));
    }

    private static void link(LedgerCtx c, int x, int y, String key, Runnable action) {
        c.text(tr(key), x, y, RED_INK);
        c.hot().add(x, y, 70, 10, action, List.of(tr(key)));
    }

    private static Component fit(Font font, String s, int width) {
        if (font.width(s) <= width) return Component.literal(s);
        return Component.literal(font.plainSubstrByWidth(s, Math.max(0, width - font.width("…"))) + "…");
    }

    private static void wash(LedgerCtx c, int x, int y, int width, int height, boolean on, int index) {
        boolean over = c.mouseX() >= x && c.mouseX() < x + width && c.mouseY() >= y && c.mouseY() < y + height;
        if (on || over || index % 2 == 0)
            c.g().fill(x, y, x + width, y + height, on ? PAPER_SHADE : over ? 0x306A5438 : 0x106A5438);
        if (on) c.g().fill(x, y, x + 2, y + height, RED_INK);
    }
}
