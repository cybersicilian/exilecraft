package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

/**
 * The Ledger's running logs, each newest first: the Places found, land and buildings alike (#348), from the left page onto
 * the right; the Notes written instead of shown on screen; and the Fish caught (#350) with the waters fishing opens.
 */
final class LogPages {
    private static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
    private static final int PLACE = 22;
    /** The kinds of land that are not filed under {@code region/} or {@code site/}; any other kind is a building. */
    private static final Set<String> LAND = Set.of("river", "lake", "stream", "peak");
    private static final Map<String, ItemLike> WATERS = new LinkedHashMap<>();

    static {
        WATERS.put("river", Items.SALMON);
        WATERS.put("sea", Items.COD);
        WATERS.put("lava", Items.LAVA_BUCKET);
        WATERS.put("night_storm", Items.LIGHTNING_ROD);
        WATERS.put("void", Items.ENDER_PEARL);
        WATERS.put("legendary", Items.HEART_OF_THE_SEA);
    }

    final ListSearch<LedgerPlaces.Place> places = new ListSearch<>(p -> p.name() + " " + placeKind(p.kind()).getString() + " " + p.in());
    final ListSearch<FishingPage.Caught> fish = new ListSearch<>(f -> fishName(f).getString() + " " + tr("fishing.water." + f.water()).getString()
            + " " + f.hours() + " " + f.weather() + " " + f.moon());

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

    /** The first-steps hints, written down instead of shown on screen; the newest in ink, older ones faded. */
    static void notes(LedgerCtx c) {
        LedgerClient.notesRead();
        c.header(tr("notes"), c.lx());
        int x = c.lx(), y = c.top() + 20;
        if (c.view().notes().isEmpty()) {
            c.wrap(tr("no_notes"), x, y, FADED);
            return;
        }
        boolean right = false, first = true;
        for (String key : c.view().notes()) {
            Component line = Component.literal("· ").append(Component.translatable(key));
            int h = c.font().split(line, w()).size() * c.font().lineHeight;
            if (y + h > c.bottom()) {
                if (right) break;
                right = true;
                x = c.rx();
                y = c.top();
            }
            y = c.wrap(line, x, y, first ? INK : FADED) + 4;
            first = false;
        }
    }

    private static Component fishName(FishingPage.Caught f) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.item())).getDescription();
    }

    /** Catches on the left, waters on the right; Tide's own journal stays out of play. */
    void fishing(LedgerCtx c) {
        FishingPage page = FishingPage.latest;
        c.header(tr("fishing.caught", page.caught().size()), c.lx());
        int x = c.lx(), y = c.top() + 20;
        if (page.caught().isEmpty()) c.wrap(tr("fishing.none"), x, y, FADED);
        else {
            List<Filter<FishingPage.Caught>> filters = new ArrayList<>();
            WATERS.forEach((id, icon) -> filters.add(new Filter<>("water", id, icon, tr("fishing.water." + id), f -> f.water().equals(id))));
            y = fish.draw(c.g(), c.font(), x, y, w(), page.caught(), filters, c.hot());
        }
        List<FishingPage.Caught> kept = fish.kept();
        int rows = Math.max(1, (c.bottom() - 11 - y) / 10), from = fish.scroll().from(kept.size(), rows, x, y, w(), c.bottom() - y);
        fish.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, rows, c.hot());
        for (int i = from; i < Math.min(kept.size(), from + rows); i++) {
            FishingPage.Caught f = kept.get(i);
            Component name = fishName(f);
            c.text(Component.literal(c.font().plainSubstrByWidth(name.getString(), w())), x, y, INK);
            List<Component> tip = new ArrayList<>(List.of(name, tr("fishing.water." + f.water()).copy().withStyle(ChatFormatting.GRAY)));
            if (!f.hours().isEmpty()) tip.add(tr("fishing.hours", f.hours()));
            if (!f.weather().isEmpty()) tip.add(tr("fishing.weather", f.weather().replace(",", ", ")));
            if (!f.moon().isEmpty()) tip.add(tr("fishing.moon", f.moon().replace(",", ", ")));
            c.hot().add(x, y - 1, w(), 10, null, tip);
            y += 10;
        }
        x = c.rx();
        y = c.top() + 20;
        c.header(tr("fishing.waters"), x);
        for (FishingPage.WaterLine w : page.waters()) {
            c.text(tr("fishing.water." + w.water()), x, y, w.open() ? INK : FADED);
            String state = w.open() ? tr("fishing.open").getString()
                    : tr(w.perk().isEmpty() ? "fishing.at" : "fishing.at_node", w.level()).getString();
            c.right(state, x + w(), y, w.open() ? RESONANT : FADED);
            y += 11;
        }
        if (page.reader()) c.wrap(tr("fishing.reader"), x, y + 6, FADED);
    }
}
