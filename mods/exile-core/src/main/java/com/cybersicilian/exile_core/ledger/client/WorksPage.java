package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.hints.client.HowToKey;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.works.Works;
import com.cybersicilian.exile_core.multiblock.works.WorksRow;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.machine.MachineKit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Works page (Home chapter; #2553, docs/multiblock-look-and-panels.md § Works; mockup
 * docs/media/gui/multiblock-look-mock.html 2c): every machine you and your housemates own, as one table across the
 * spread. The left page names it (state, machine, place, what it makes), the right page reads it (rate, what it lacks,
 * upgrades, mark and panel). Any column sorts at a click (again to reverse); the search line and the filters narrow it at
 * once. A click on a row opens the machine's panel when it is within reach, else marks it in the world with a beam
 * ({@link WorksBeam}). Sorted by state at first, so a starved machine is the first row.
 */
final class WorksPage {
    private static final int ROW = 12, ASK_MS = 2000, NEAR = 128, PLACE_NEAR = 256;

    /** The table's columns, each its own sort. */
    enum Col { STATE, MACHINE, PLACE, MAKING, RATE, LACKS, UPGRADES }

    /** Client: the rows from the last list the server sent. */
    private static List<WorksRow> latest = List.of();
    private static boolean fresh;
    private static long asked;

    private Col sort = Col.STATE;
    private boolean reversed;
    /** Each row's place, worked out once per list. */
    private final Map<WorksRow, String> places = new IdentityHashMap<>();
    private List<LedgerPlaces.Place> known = List.of();
    final ListSearch<WorksRow> search = new ListSearch<>(tr("works.search"), this::words, 1);

    /** Client init: the lists the server sends land here. */
    static void install() {
        Works.onList = rows -> {
            latest = List.copyOf(rows);
            fresh = true;
        };
    }

    /** Whether the page shows: you own a machine. Asks for the list now and then, so the tab appears once you do. */
    static boolean any() {
        ask();
        return !latest.isEmpty();
    }

    private static void ask() {
        long now = System.currentTimeMillis();
        if (now - asked < ASK_MS || Minecraft.getInstance().getConnection() == null) return;
        asked = now;
        PacketDistributor.sendToServer(new Works.Ask());
    }

    void draw(LedgerCtx c) {
        ask();
        if (c.view() != null) known = c.view().places();
        if (fresh) {
            fresh = false;
            places.clear();
            search.reread();
        }
        LocalPlayer me = Minecraft.getInstance().player;
        int x = c.lx(), rx = c.rx(), wide = w();
        c.header(tr("tab.works"), x);
        c.header(tr("works.reading"), rx);
        long stopped = latest.stream().filter(r -> !r.working()).count();
        c.right(tr("works.count", latest.size(), stopped).getString(), rx + wide, c.top() + 3, FADED);
        if (latest.isEmpty()) {
            c.wrap(tr("works.empty"), x, c.top() + 20, FADED);
            return;
        }
        int y = search.draw(c.g(), c.font(), x, c.top() + 16, wide, latest, filters(me), c.hot());
        heads(c, x, rx, y);
        y += ROW;
        List<WorksRow> rows = new ArrayList<>(search.kept());
        rows.sort(order(me));
        int fit = Math.max(1, (c.bottom() - 11 - y) / ROW);
        int from = search.scroll().from(rows.size(), fit, x, y, rx + wide - x, c.bottom() - y);
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, y += ROW) row(c, rows.get(i), me, x, rx, y);
        search.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, fit, c.hot());
    }

    // ---- The table -------------------------------------------------------------------------------------------------

    private static int nameW() { return (w() - 23) * 11 / 20; }

    /** The column heads, each a click to sort by it. */
    private void heads(LedgerCtx c, int x, int rx, int y) {
        int wide = w();
        boolean lit = sort == Col.STATE;
        DuskArt.diamond(c.g(), x + 3, y + 3, 2, lit ? GOLD : FADED);
        c.hot().add(x, y - 1, 8, 10, () -> sortBy(Col.STATE), List.of(tr("works.col.state")));
        head(c, Col.MACHINE, x + 9, y, nameW());
        head(c, Col.PLACE, x + 12 + nameW(), y, wide - 26 - nameW());
        head(c, Col.MAKING, x + wide - 12, y, 12);
        head(c, Col.RATE, rx, y, 40);
        head(c, Col.LACKS, rx + 44, y, wide - 92);
        head(c, Col.UPGRADES, rx + wide - 44, y, 22);
        c.g().fill(x, y + 9, x + wide, y + 10, LedgerScreen.PAPER_EDGE);
        c.g().fill(rx, y + 9, rx + wide, y + 10, LedgerScreen.PAPER_EDGE);
    }

    private void head(LedgerCtx c, Col col, int x, int y, int width) {
        Component name = tr("works.col." + col.name().toLowerCase(Locale.ROOT));
        String label = col == Col.MAKING ? "⚙" : name.getString();   // too narrow a column for the word: an icon, the word on hover
        String text = sort == col && col != Col.MAKING ? (reversed ? "▲" : "▼") + label : label;
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(text, width), x, y, sort == col ? GOLD : FADED, false);
        c.hot().add(x, y - 1, width, 10, () -> sortBy(col), List.of(name));
    }

    private void sortBy(Col col) {
        reversed = sort == col && !reversed;
        sort = col;
        search.scroll().home();
    }

    private void row(LedgerCtx c, WorksRow r, @Nullable LocalPlayer me, int x, int rx, int y) {
        int wide = w(), colour = r.live() ? MachineKit.colour(r.kind()) : DuskArt.shade(MachineKit.colour(r.kind()), 0.6f, 40);
        boolean marked = WorksBeam.marked(r.at()), reach = inReach(r, me);
        DuskArt.diamond(c.g(), x + 3, y + 3, 3, DuskArt.opaque(colour));
        int ink = marked ? GOLD : r.live() ? INK : FADED;
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(r.name().getString(), nameW()), x + 9, y, ink, false);
        String place = place(r);
        String scene = HowToKey.sceneTitled(r.name().getString());   // how the frame is built and worked (Ponder)
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(place, wide - (scene == null ? 26 : 34) - nameW()), x + 12 + nameW(), y, FADED, false);
        item(c, r.making(), x + wide - 11, y - 1);
        if (scene != null) WatchMark.mark(c, scene, x + wide - 21, y);
        c.hot().add(x, y - 1, scene == null ? wide : wide - 22, ROW - 1, () -> primary(r, reach), tip(r, place, marked, reach));
        if (scene != null) c.hot().add(x + wide - 12, y - 1, 12, ROW - 1, () -> primary(r, reach), tip(r, place, marked, reach));
        // the right page: what it reads
        LedgerInk.right(c.g(), c.font(), r.live() ? rate(r.rate()) : "—", rx + 38, y, r.rate() > 0 ? INK : FADED);
        lacks(c, r, rx + 44, y, wide - 92);
        LedgerInk.right(c.g(), c.font(), r.slots() == 0 ? "—" : r.fitted() + "/" + r.slots(), rx + wide - 24, y, FADED);
        c.g().drawString(c.font(), "◎", rx + wide - 19, y, marked ? GOLD : FADED, false);
        c.hot().add(rx + wide - 20, y - 1, 9, ROW - 1, () -> WorksBeam.toggle(r.at()), List.of(tr(marked ? "works.unmark" : "works.mark")));
        c.g().drawString(c.font(), "▸", rx + wide - 8, y, reach ? RED_INK : PAPER_FAINT, false);
        c.hot().add(rx + wide - 10, y - 1, 10, ROW - 1, reach ? () -> open(r) : null,
                List.of(tr(reach ? "works.panel" : "works.panel_far")));
        c.hot().add(rx, y - 1, wide - 20, ROW - 1, () -> primary(r, reach), tip(r, place, marked, reach));   // the rest of the row
    }

    private static final int PAPER_FAINT = LedgerScreen.PAPER_EDGE;

    /** What it lacks: the wanted item and how many, else the why in red when it stands still, else a dash. */
    private static void lacks(LedgerCtx c, WorksRow r, int x, int y, int width) {
        if (!r.lacks().isEmpty()) {
            item(c, r.lacks(), x, y - 1);
            if (r.lacks().getCount() > 1) c.g().drawString(c.font(), "×" + r.lacks().getCount(), x + 12, y, RED_INK, false);
            c.hot().add(x, y - 1, width, ROW - 1, null, List.of(r.lacks().getHoverName(), r.why()));
        } else if (!r.working() && r.live() && !r.why().getString().isEmpty()) {
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(r.why().getString(), width), x, y, RED_INK, false);
            c.hot().add(x, y - 1, width, ROW - 1, null, List.of(r.why()));
        } else {
            c.g().drawString(c.font(), "—", x, y, FADED, false);
        }
    }

    /** An item at 10 px, or a dash for nothing. */
    private static void item(LedgerCtx c, ItemStack s, int x, int y) {
        if (s.isEmpty()) {
            c.g().drawString(c.font(), "—", x + 2, y + 1, FADED, false);
            return;
        }
        c.g().pose().pushPose();
        c.g().pose().translate(x, y, 0);
        c.g().pose().scale(0.625f, 0.625f, 1f);
        c.g().renderItem(s, 0, 0);
        c.g().pose().popPose();
    }

    private static String rate(float perMinute) {
        if (perMinute <= 0) return tr("works.rate", "0").getString();
        return tr("works.rate", String.format(Locale.ROOT, perMinute < 10 ? "%.1f" : "%.0f", perMinute)).getString();
    }

    private static List<Component> tip(WorksRow r, String place, boolean marked, boolean reach) {
        List<Component> tip = new ArrayList<>();
        tip.add(r.name());
        Component state = Component.translatable("exile_core.machine.state." + r.kind().id());
        tip.add(r.working() || r.why().getString().isEmpty() ? state : state.copy().append(": ").append(r.why()));
        if (!r.making().isEmpty()) tip.add(tr("works.making", r.making().getHoverName()).copy().withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(place + " · " + GeoText.clientPlace(r.at().dimension().location(), r.at().pos())).withStyle(ChatFormatting.GRAY));
        if (!r.live()) tip.add(tr("works.last_seen").copy().withStyle(ChatFormatting.GRAY));
        if (!r.mine()) tip.add(tr("works.housemate").copy().withStyle(ChatFormatting.GRAY));
        tip.add(tr(reach ? "works.click_panel" : marked ? "works.click_unmark" : "works.click_mark").copy().withStyle(ChatFormatting.GOLD));
        return tip;
    }

    // ---- Acts ------------------------------------------------------------------------------------------------------

    /** One click on a row: its panel within reach, else the beam on or off. */
    private static void primary(WorksRow r, boolean reach) {
        if (reach) open(r);
        else WorksBeam.toggle(r.at());
    }

    private static void open(WorksRow r) { PacketDistributor.sendToServer(new Works.Act(r.at(), Works.OPEN)); }

    private static boolean inReach(WorksRow r, @Nullable LocalPlayer me) {
        return me != null && me.level().dimension().equals(r.at().dimension())
                && me.distanceToSqr(Vec3.atCenterOf(r.at().pos())) <= MachinePanels.REACH * MachinePanels.REACH;
    }

    private static double distance(WorksRow r, @Nullable LocalPlayer me) {
        if (me == null || !me.level().dimension().equals(r.at().dimension())) return Double.MAX_VALUE;
        return me.distanceToSqr(Vec3.atCenterOf(r.at().pos()));
    }

    // ---- Sorting, filters, words -----------------------------------------------------------------------------------

    /** Needs-you first: starved, blocked, too hot, idle, then working. */
    private static int urgency(MachinePanel.Kind kind) {
        return switch (kind) {
            case STARVED -> 0;
            case BLOCKED -> 1;
            case HOT -> 2;
            case IDLE -> 3;
            case WORKING -> 4;
        };
    }

    private Comparator<WorksRow> order(@Nullable LocalPlayer me) {
        Comparator<WorksRow> byName = Comparator.comparing(r -> r.name().getString().toLowerCase(Locale.ROOT));
        Comparator<WorksRow> by = switch (sort) {
            case STATE -> Comparator.comparingInt((WorksRow r) -> urgency(r.kind()));
            case MACHINE -> byName;
            case PLACE -> Comparator.comparingDouble((WorksRow r) -> distance(r, me));
            case MAKING -> Comparator.comparing((WorksRow r) -> r.making().isEmpty() ? "￿" : r.making().getHoverName().getString());
            case RATE -> Comparator.comparingDouble((WorksRow r) -> -r.rate());
            case LACKS -> Comparator.comparingInt((WorksRow r) -> !r.lacks().isEmpty() ? 0 : r.working() ? 2 : 1);
            case UPGRADES -> Comparator.comparingInt((WorksRow r) -> -r.fitted()).thenComparingInt(r -> -r.slots());
        };
        by = by.thenComparing(byName);
        return reversed ? by.reversed() : by;
    }

    private List<Filter<WorksRow>> filters(@Nullable LocalPlayer me) {
        List<Filter<WorksRow>> out = new ArrayList<>();
        out.add(new Filter<>("state", "stopped", Items.REDSTONE_TORCH, tr("works.stopped"), r -> !r.working()));
        for (MachinePanel.Kind k : MachinePanel.Kind.values()) {
            out.add(new Filter<>("state", k.id(), icon(k), Component.translatable("exile_core.machine.state." + k.id()), r -> r.kind() == k));
        }
        out.add(new Filter<>("where", "near", Items.COMPASS, tr("works.near"), r -> distance(r, me) <= NEAR * NEAR));
        out.add(new Filter<>("whose", "mine", Items.NAME_TAG, tr("works.mine"), WorksRow::mine));
        return out;
    }

    private static ItemLike icon(MachinePanel.Kind k) {
        return switch (k) {
            case WORKING -> Items.CAMPFIRE;
            case STARVED -> Items.BOWL;
            case BLOCKED -> Items.BARRIER;
            case HOT -> Items.MAGMA_CREAM;
            case IDLE -> Items.CLOCK;
        };
    }

    /** Everything a row is found by: its name, place, state, why, and what it makes and lacks. */
    private String words(WorksRow r) {
        return r.name().getString() + " " + place(r) + " " + Component.translatable("exile_core.machine.state." + r.kind().id()).getString()
                + " " + r.why().getString() + " " + (r.making().isEmpty() ? "" : r.making().getHoverName().getString())
                + " " + (r.lacks().isEmpty() ? "" : r.lacks().getHoverName().getString());
    }

    /** The nearest place found within {@value #PLACE_NEAR} blocks on the surface, else where it lies on the globe. */
    private String place(WorksRow r) {
        return places.computeIfAbsent(r, row -> {
            int x = row.at().pos().getX(), z = row.at().pos().getZ();
            if (row.at().dimension().equals(Level.OVERWORLD)) {
                LedgerPlaces.Place best = null;
                long bestD = (long) PLACE_NEAR * PLACE_NEAR;
                for (LedgerPlaces.Place p : known) {
                    if (!p.isIn(Level.OVERWORLD)) continue;   // another dimension's x and z (#2760)
                    long dx = p.x() - x, dz = p.z() - z, d = dx * dx + dz * dz;
                    if (d <= bestD) {
                        bestD = d;
                        best = p;
                    }
                }
                if (best != null) return best.name();
            }
            return GeoText.clientPlace(row.at().dimension().location(), row.at().pos());
        });
    }
}
