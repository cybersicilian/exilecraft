package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The Ledger's running logs, each newest first: the Places found, land and buildings alike (#348), from the left page onto
 * the right. The Fish caught are their own gallery ({@link FishGallery}).
 */
final class LogPages {
    private static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
    private static final int PLACE = 22;
    /** The kinds of land that are not filed under {@code region/} or {@code site/}; any other kind is a building. */
    private static final Set<String> LAND = Set.of("river", "lake", "stream", "peak");
    final ListSearch<LedgerPlaces.Place> places = new ListSearch<>(p -> p.name() + " " + placeKind(p.kind()).getString() + " " + p.in());

    /** Each place's name, then its kind, the day it was found and which way it lies; the coordinates are in its tooltip. */
    void places(LedgerCtx c) {
        LedgerClient.placesRead();
        List<LedgerPlaces.Place> all = c.view().places();
        c.header(tr("places"), c.lx());
        int x = c.lx(), y = c.top() + 20;
        if (all.isEmpty()) {
            c.wrap(tr("no_places"), x, y, FADED);
            return;
        }
        y = places.draw(c.g(), c.font(), x, y, w(), all, List.of(
                new Filter<>("kind", "land", Items.GRASS_BLOCK, tr("places.land"), p -> land(p.kind())),
                new Filter<>("kind", "building", Items.BRICKS, tr("places.building"), p -> !land(p.kind()))), c.hot());
        List<LedgerPlaces.Place> kept = places.kept();
        int onLeft = Math.max(1, (c.bottom() - y) / PLACE), fits = onLeft + Math.max(1, (c.bottom() - 11 - c.top()) / PLACE);
        int from = places.scroll().from(kept.size(), fits, c.lx(), c.top(), c.rx() + w() - c.lx(), c.bottom() - c.top());
        places.scroll().arrows(c.g(), c.font(), c.rx(), c.bottom() - 9, fits, c.hot());
        for (int i = from; i < Math.min(kept.size(), from + fits); i++) {
            LedgerPlaces.Place p = kept.get(i);
            if (i == from + onLeft) {
                x = c.rx();
                y = c.top();
            }
            Component kind = placeKind(p.kind());
            c.text(Component.literal(c.font().plainSubstrByWidth(p.name(), w())), x, y, INK);
            String line = tr("place_line", kind, p.day() + 1, where(p)).getString();
            c.text(Component.literal(c.font().plainSubstrByWidth(line, w() - 4)), x + 4, y + 10, FADED);
            List<Component> tip = new ArrayList<>(List.of(Component.literal(p.name()), kind.copy().withStyle(ChatFormatting.GRAY)));
            if (!p.in().isEmpty()) tip.add(tr("place_in", p.in()).copy().withStyle(ChatFormatting.GRAY));
            tip.add(tr("place_at", GeoText.clientPlace(Level.OVERWORLD.location(), p.x(), p.y(), p.z())).copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(x, y - 1, w(), 20, null, tip);
            y += PLACE;
        }
    }

    private static boolean land(String kind) { return kind.contains("/") || LAND.contains(kind); }

    /**
     * A landmark kind ({@code observatory}), another mod's structure id, or a kind of land ({@code region/fells},
     * {@code site/crater_lake}), named by the lang file or by its last part ("Fells", "Crater lake").
     */
    static Component placeKind(String kind) {
        String path = kind.substring(Math.max(kind.indexOf(':'), kind.lastIndexOf('/')) + 1);
        String plain = path.isEmpty() ? "" : Character.toUpperCase(path.charAt(0)) + path.substring(1).replace('_', ' ');
        return Component.translatableWithFallback("exile_core.ledger.place_kind." + path, plain);
    }

    /** Which way and how far a place lies from the reader, or "here"; places are in the overworld. */
    private static Component where(LedgerPlaces.Place p) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.level().dimension() != Level.OVERWORLD) return tr("place_far");
        return way(p.x() - player.getX(), p.z() - player.getZ());
    }

    /** Which way and how far something lies, or "here". */
    static Component way(double dx, double dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 32) return tr("place_here");
        int octant = Math.floorMod(Math.round((float) (Math.toDegrees(Math.atan2(dx, -dz)) / 45.0)), 8);
        return tr("place_way", num(Math.round(d / 10.0) * 10.0), tr("dir." + COMPASS[octant]));
    }
}
