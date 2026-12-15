package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.num;

import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerPlaces.Place;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.lore.LoreBooks;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The Ledger's Places (#348), kept as an explorer keeps them: on the left page a sketch map in pen, each place found
 * drawn by its kind (a peak's caret, water's ripple, a lake's ring, a building's house, a region's name lettered faint)
 * around a red cross where you stand, with a compass and a scale; on the right the gazetteer, newest first on ruled
 * paper, each place's mark in the margin, its name and which way it lies, then its kind, region and the day it was
 * found. A place with recommended levels (#2843: a region, or a place in a dimension that has a band) leads that
 * line with its badge, crossed swords and the figures. The search and filters narrow both. Hovering a place on either page rings it on the map; clicking it stands
 * the Works beam on it (#2553), a gilt column for you alone, and clicking again puts it out. Places lie in their own
 * dimensions (#2760): one out of the overworld says which ("in the Undergarden") where no region holds it, its way and
 * beam show only while you are in it, and the sketch map draws the places of the dimension you stand in (the
 * overworld's when none lies there), each in that dimension's own x and z. Each lore book read is marked where it was
 * found, an open book on the map (#45).
 */
final class PlacesPage {
    private static final int LINE = 10, PLACE = 2 * LINE, MARGIN = 13, MAP_PAD = 10, LEAST_RANGE = 48, MAP_SPOT = 7;
    /** The kinds of land that are not filed under {@code region/} or {@code site/}; any other kind is a building. */
    private static final Set<String> LAND = Set.of("river", "lake", "stream", "peak");

    /** How each kind of place is drawn, on the map and in the gazetteer's margin. */
    private enum Mark {
        PEAK("...#...", "..#.#..", ".#...#.", "#.....#"),
        WATER(".##..##", "#..##.."),
        LAKE(".###.", "#...#", ".###."),
        SITE(".#.", "#.#", ".#."),
        REGION("#.#.#"),
        BUILDING(".#.", "###", "#.#"),
        /** A place below the ground (#2753): a cave mouth over its steps. */
        CAVERN(".###.", "#...#", "#.#.#", "###.#"),
        /** Where a lore book was found (#45): an open book. */
        BOOK("##.##", "#.#.#", "##.##");

        final String[] rows;

        Mark(String... rows) { this.rows = rows; }

        /** A place's mark: a cave mouth for one below the ground, else its kind's. */
        static Mark of(Place p) {
            return p.below() > 0 ? CAVERN : of(p.kind());
        }

        static Mark of(String kind) {
            if (kind.startsWith("region/")) return REGION;
            if (kind.startsWith("site/")) return SITE;
            return switch (kind) {
                case "peak" -> PEAK;
                case "river", "stream" -> WATER;
                case "lake" -> LAKE;
                case LoreBooks.BOOK_PLACE -> BOOK;
                default -> BUILDING;
            };
        }
    }

    private static final String[] YOU = {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"};
    private static final String[] STRIKE = {"..#..", "..#..", "##.##", "..#..", "..#.."};

    final ListSearch<Place> search = new ListSearch<>(p -> p.name() + " " + kind(p.kind()).getString() + " " + p.in());

    void draw(LedgerCtx c) {
        LedgerClient.placesRead();
        List<Place> all = c.view().places();
        c.header(tr("places"), c.lx());
        if (all.isEmpty()) {
            c.wrap(tr("no_places"), c.lx(), c.top() + 20, FADED);
            var player = Minecraft.getInstance().player;
            if (player != null && !heldDesignator(player).isEmpty()) {
                map(c, List.of(), player.level().dimension(), null, c.lx(), c.top() + 36, w(), c.bottom() - c.top() - 36);
            }
            return;
        }
        int y = search.draw(c.g(), c.font(), c.lx(), c.top() + 20, w(), all, List.of(
                new Filter<>("kind", "land", Items.GRASS_BLOCK, tr("places.land"), p -> land(p.kind())),
                new Filter<>("kind", "building", Items.BRICKS, tr("places.building"), p -> !land(p.kind()) && !book(p)),
                new Filter<>("kind", "book", Items.BOOK, tr("places.book"), PlacesPage::book)), c.hot());
        List<Place> kept = search.kept();
        Place lit = gazetteer(c, kept);
        ResourceKey<Level> shown = shown(kept);
        map(c, kept.stream().filter(p -> p.isIn(shown)).toList(), shown, lit, c.lx(), y + 4, w(), c.bottom() - y - 4);
    }

    // ---- The gazetteer -------------------------------------------------------------------------------------------

    /** The right page's list; returns the place under the mouse, or null. */
    @Nullable
    private Place gazetteer(LedgerCtx c, List<Place> kept) {
        int x = c.rx(), top = c.top(), rows = Math.max(1, (c.bottom() - 11 - top) / PLACE);
        LedgerInk.ruled(c.g(), x, top, w(), rows * 2, LINE, MARGIN);
        if (kept.isEmpty()) {
            c.text(tr("places.none_kept"), x + MARGIN, top + 1, FADED);
            return null;
        }
        int from = search.scroll().from(kept.size(), rows, x, top, w(), c.bottom() - top);
        search.scroll().arrows(c.g(), c.font(), x + MARGIN, c.bottom() - 9, rows, c.hot());
        Place lit = null;
        int y = top;
        for (int i = from; i < Math.min(kept.size(), from + rows); i++) {
            Place p = kept.get(i);
            boolean over = c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y && c.mouseY() < y + PLACE;
            if (over) lit = p;
            boolean marked = WorksBeam.marked(at(p));
            LedgerInk.glyph(c.g(), Mark.of(p).rows, x + 4, y + 5, marked ? GOLD : over ? RED_INK : INK);
            String way = where(p).getString();
            int wayW = c.font().width(way);
            c.right(way, x + w(), y + 1, FADED);
            String name = c.font().plainSubstrByWidth(p.name(), w() - MARGIN - wayW - 4);
            c.text(Component.literal(name), x + MARGIN, y + 1, over ? RED_INK : INK);
            Component in = in(p);
            String line = depth(p) + levels(p) + (in == null ? tr("place_line", kind(p.kind()), found(p)) : tr("place_line_in", kind(p.kind()), in, found(p))).getString();
            c.text(Component.literal(c.font().plainSubstrByWidth(line, w() - MARGIN - 4)), x + MARGIN + 4, y + LINE + 1, FADED);
            c.hot().add(x, y, w(), PLACE - 1, () -> WorksBeam.toggle(at(p)), tip(p, marked));
            y += PLACE;
        }
        return lit;
    }

    /** The day a place was found, "3rd of Thaw". */
    private static Component found(Place p) { return DiaryPage.date(CalendarSync.clientDated(p.day())); }

    /** What a place lies in: its region, else (out of the overworld) its dimension ("the Undergarden"); null for neither. */
    @Nullable
    private static Component in(Place p) {
        if (!p.in().isEmpty()) return Component.literal(p.in());
        return p.isIn(Level.OVERWORLD) ? null : GeoText.dimensionInLine(p.dim());   // "in the Undergarden" (#2766)
    }

    private static List<Component> tip(Place p, boolean marked) {
        List<Component> tip = new ArrayList<>(List.of(Component.literal(p.name()), kind(p.kind()).copy().withStyle(ChatFormatting.GRAY)));
        Component in = in(p);
        if (in != null) tip.add(tr("place_in", in).copy().withStyle(ChatFormatting.GRAY));
        if (p.below() > 0) tip.add(tr("place_below", num(p.below())).copy().withStyle(ChatFormatting.GRAY));
        if (p.hasLevels()) tip.add(tr("place_levels", p.levels()).copy().withStyle(ChatFormatting.GRAY));
        tip.add(tr("place_at", GeoText.clientPlace(p.dim(), p.x(), p.y(), p.z())).copy().withStyle(ChatFormatting.GRAY));
        tip.add(tr(marked ? "places.unmark" : "places.mark"));
        return tip;
    }

    /** A place with recommended levels leads its line with its badge, crossed swords and the figures ("⚔50–200 "). */
    private static String levels(Place p) { return p.hasLevels() ? "\u2694" + p.levels() + " " : ""; }

    /** A place below the ground leads its line with its depth, a figure under a down arrow ("↓54 "); "" on the ground. */
    private static String depth(Place p) { return p.below() > 0 ? "\u2193" + p.below() + " " : ""; }

    /** Where a place's beam stands (a place below the ground: its way in), in the place's own dimension. */
    private static GlobalPos at(Place p) { return GlobalPos.of(p.level(), new BlockPos(p.x(), p.y(), p.z())); }

    // ---- The sketch map ------------------------------------------------------------------------------------------

    /** The dimension the sketch map draws: the one you stand in when a kept place lies there, else the overworld. */
    private static ResourceKey<Level> shown(List<Place> kept) {
        var player = Minecraft.getInstance().player;
        if (player == null) return Level.OVERWORLD;
        ResourceKey<Level> here = player.level().dimension();
        return kept.stream().anyMatch(p -> p.isIn(here)) ? here : Level.OVERWORLD;
    }

    /**
     * The places of one dimension sketched in a pen frame, centred where you stand (on the places themselves when you
     * are not in that dimension), at the scale that fits the farthest of them; north is up. Names are lettered where they find room,
     * newest first; the place lit on the gazetteer is ringed in red and always named.
     */
    private void map(LedgerCtx c, List<Place> kept, ResourceKey<Level> shown, @Nullable Place lit, int x, int y, int w, int h) {
        if (h < 40) return;
        LedgerInk.outline(c.g(), x, y, w, h, FADED);
        var player = Minecraft.getInstance().player;
        ItemStack desig = heldDesignator(player);
        BlockPos strike = desig.isEmpty() ? null : Ledger.designatorTarget(desig);
        boolean here = player != null && player.level().dimension() == shown;
        if (lit != null && !lit.isIn(shown)) lit = null;   // lit on the gazetteer, but drawn on another dimension's map
        double cx, cz;
        if (here) {
            cx = player.getX();
            cz = player.getZ();
        } else {
            cx = kept.stream().mapToInt(Place::x).average().orElse(0);
            cz = kept.stream().mapToInt(Place::z).average().orElse(0);
        }
        double range = LEAST_RANGE;
        for (Place p : kept) range = Math.max(range, Math.max(Math.abs(p.x() - cx) * h / (double) w, Math.abs(p.z() - cz)));
        if (strike != null) {
            range = Math.max(range, Math.max(Math.abs(strike.getX() - cx) * h / (double) w, Math.abs(strike.getZ() - cz)));
        }
        double scale = (h / 2.0 - MAP_PAD) / range;   // map units a block
        int mx = x + w / 2, my = y + h / 2;
        compass(c, x + w - 9, y + 6);
        scaleBar(c, scale, x + 5, y + h - 6, w / 3);

        List<int[]> taken = new ArrayList<>();
        if (here) {
            LedgerInk.glyph(c.g(), YOU, mx, my, RED_INK);
            taken.add(new int[] {mx - 3, my - 3, 7, 7});
            c.hot().add(mx - 3, my - 3, 7, 7, null, List.of(tr("places.you")));
        }
        if (strike != null) {
            int tx = mx + (int) Math.round((strike.getX() - cx) * scale), ty = my + (int) Math.round((strike.getZ() - cz) * scale);
            if (tx >= x + 3 && tx < x + w - 3 && ty >= y + 3 && ty < y + h - 3) {
                InkFlow.ring(c.g(), tx - 3, ty - 3, 6, GOLD);
                LedgerInk.glyph(c.g(), STRIKE, tx, ty, RED_INK);
                taken.add(new int[] {tx - 3, ty - 3, 7, 7});
            }
        }
        int[] litAt = null;
        for (Place p : kept) {
            int px = mx + (int) Math.round((p.x() - cx) * scale), py = my + (int) Math.round((p.z() - cz) * scale);
            Mark mark = Mark.of(p);
            boolean marked = WorksBeam.marked(at(p));
            if (p == lit) litAt = new int[] {px, py};
            if (mark == Mark.REGION) {   // a region is its name, lettered faint across where it lies
                String name = p.name();
                int nw = c.font().width(name), nx = Math.max(x + 2, Math.min(x + w - 2 - nw, px - nw / 2));
                if (room(taken, nx, py - 4, nw, 9, x, y, w, h)) c.text(Component.literal(name), nx, py - 4, 0x998C785A);
                continue;
            }
            LedgerInk.glyph(c.g(), mark.rows, px, py, marked ? GOLD : INK);
            taken.add(new int[] {px - 3, py - 3, MAP_SPOT, MAP_SPOT});
            c.hot().add(px - 3, py - 3, MAP_SPOT, MAP_SPOT, () -> WorksBeam.toggle(at(p)), tip(p, marked));
        }
        for (Place p : kept) {   // then the names, where there is room
            if (p == lit || Mark.of(p) == Mark.REGION) continue;
            int px = mx + (int) Math.round((p.x() - cx) * scale), py = my + (int) Math.round((p.z() - cz) * scale);
            String name = p.name();
            int nw = c.font().width(name);
            if (room(taken, px + 5, py - 4, nw, 9, x, y, w, h)) c.text(Component.literal(name), px + 5, py - 4, FADED);
        }
        if (litAt != null) {
            InkFlow.ring(c.g(), litAt[0] - 3, litAt[1] - 3, 6, RED_INK);
            String name = lit.name();
            int nw = c.font().width(name), nx = litAt[0] + 6 + nw > x + w - 2 ? litAt[0] - 6 - nw : litAt[0] + 6;
            c.g().fill(nx - 1, litAt[1] - 5, nx + nw + 1, litAt[1] + 5, 0xCCEADCB8);
            c.text(Component.literal(name), nx, litAt[1] - 4, RED_INK);
        }
        if (!desig.isEmpty()) {
            int wx = (int) Math.round(cx + (c.mouseX() - mx) / scale), wz = (int) Math.round(cz + (c.mouseY() - my) / scale);
            List<Component> dTip = new ArrayList<>();
            if (strike != null) {
                dTip.add(Component.translatable("hbm.designator.target", strike.getX(), strike.getY(), strike.getZ())
                        .withStyle(ChatFormatting.GOLD));
            }
            dTip.add(tr("places.designator_pick", num(wx), num(wz)));
            c.hot().add(x + 1, y + 1, w - 2, h - 2, () -> c.send().accept(Ledger.Action.DESIGNATOR_MARK, wx + "," + wz), dTip);
        }
    }

    private static ItemStack heldDesignator(@Nullable net.minecraft.world.entity.player.Player player) {
        if (player == null) return ItemStack.EMPTY;
        if (Ledger.isDesignator(player.getMainHandItem())) return player.getMainHandItem();
        if (Ledger.isDesignator(player.getOffhandItem())) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /** Whether a label fits inside the frame without touching what is already drawn; if it does, it is taken. */
    private static boolean room(List<int[]> taken, int lx, int ly, int lw, int lh, int x, int y, int w, int h) {
        if (lx < x + 2 || ly < y + 2 || lx + lw > x + w - 2 || ly + lh > y + h - 2) return false;
        for (int[] t : taken) {
            if (lx < t[0] + t[2] + 1 && lx + lw + 1 > t[0] && ly < t[1] + t[3] && ly + lh > t[1]) return false;
        }
        taken.add(new int[] {lx, ly, lw, lh});
        return true;
    }

    /** A north arrow: a pen stroke with its head and an N over it. */
    private static void compass(LedgerCtx c, int x, int y) {
        c.g().fill(x, y + 9, x + 1, y + 16, FADED);
        LedgerInk.glyph(c.g(), new String[] {"..#..", ".#.#.", "#...#"}, x, y + 9, FADED);
        c.text(Component.literal("N"), x - 2, y - 1, FADED);
    }

    /** A pen-drawn scale bar under a round number of blocks, at most {@code most} long. */
    private static void scaleBar(LedgerCtx c, double scale, int x, int y, int most) {
        double blocks = most / scale, unit = Math.pow(10, Math.floor(Math.log10(Math.max(1, blocks))));
        double round = blocks >= 5 * unit ? 5 * unit : blocks >= 2 * unit ? 2 * unit : unit;
        int len = Math.max(4, (int) Math.round(round * scale));
        c.g().fill(x, y, x + len, y + 1, FADED);
        c.g().fill(x, y - 2, x + 1, y + 1, FADED);
        c.g().fill(x + len - 1, y - 2, x + len, y + 1, FADED);
        c.text(tr("places.scale", num(round)), x + len + 3, y - 4, FADED);
    }

    // ---- Words for places, shared with the Diary and History ---------------------------------------------------

    static boolean land(String kind) { return kind.contains("/") || LAND.contains(kind); }

    /** Whether a place is where a lore book was found. */
    private static boolean book(Place p) { return p.kind().equals(LoreBooks.BOOK_PLACE); }

    /**
     * A landmark kind ({@code observatory}), another mod's structure id, or a kind of land ({@code region/fells},
     * {@code site/crater_lake}), named by the lang file or by its last part ("Fells", "Crater lake").
     */
    static Component kind(String kind) {
        String path = kind.substring(Math.max(kind.indexOf(':'), kind.lastIndexOf('/')) + 1);
        String plain = path.isEmpty() ? "" : Character.toUpperCase(path.charAt(0)) + path.substring(1).replace('_', ' ');
        return Component.translatableWithFallback("exile_core.ledger.place_kind." + path, plain);
    }

    /** Which way and how far a place lies from the reader, or "here"; "another dimension" while the reader is not in its own. */
    private static Component where(Place p) {
        var player = Minecraft.getInstance().player;
        if (player == null || !p.isIn(player.level().dimension())) return tr("place_far");
        return way(p.x() - player.getX(), p.z() - player.getZ());
    }

    private static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    /** Which way and how far something lies, or "here". */
    static Component way(double dx, double dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 32) return tr("place_here");
        int octant = Math.floorMod(Math.round((float) (Math.toDegrees(Math.atan2(dx, -dz)) / 45.0)), 8);
        return tr("place_way", num(Math.round(d / 10.0) * 10.0), tr("dir." + COMPASS[octant]));
    }
}
