package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * The Ledger's running logs, each newest first and flowing from the left page onto the right: the Places found, land
 * and buildings alike (#348), the Notes written instead of shown on screen, and the Fish caught (#350) with the waters fishing opens.
 */
final class LogPages {
    private static final String[] COMPASS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private LogPages() {}

    /** Each place's name, then its kind, the day it was found and which way it lies; the coordinates are in its tooltip. */
    static void places(LedgerCtx c) {
        LedgerClient.placesRead();
        List<LedgerPlaces.Place> all = c.view().places();
        c.header(tr("places"), c.lx());
        int x = c.lx(), y = c.top() + 20, shown = 0;
        if (all.isEmpty()) {
            c.wrap(tr("no_places"), x, y, FADED);
            return;
        }
        boolean right = false;
        for (LedgerPlaces.Place p : all) {
            if (y + 20 > c.bottom()) {
                if (right) break;
                right = true;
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
            y += 22;
            shown++;
        }
        if (shown < all.size()) c.right(tr("places_more", all.size() - shown).getString(), c.rx() + w(), c.bottom() - 8, FADED);
    }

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

    /** Catches on the left, waters on the right; Tide's own journal stays out of play. */
    static void fishing(LedgerCtx c) {
        FishingPage page = FishingPage.latest;
        c.header(tr("fishing.caught", page.caught().size()), c.lx());
        int x = c.lx(), y = c.top() + 20;
        if (page.caught().isEmpty()) c.wrap(tr("fishing.none"), x, y, FADED);
        boolean right = false;   // a long catch list takes the right page too, in place of the waters
        for (FishingPage.Caught f : page.caught()) {
            if (y + 10 > c.bottom()) {
                if (right) break;
                right = true;
                x = c.rx();
                y = c.top();
            }
            Component name = BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.item())).getDescription();
            c.text(Component.literal(c.font().plainSubstrByWidth(name.getString(), w())), x, y, INK);
            List<Component> tip = new ArrayList<>(List.of(name, tr("fishing.water." + f.water()).copy().withStyle(ChatFormatting.GRAY)));
            if (!f.hours().isEmpty()) tip.add(tr("fishing.hours", f.hours()));
            if (!f.weather().isEmpty()) tip.add(tr("fishing.weather", f.weather().replace(",", ", ")));
            if (!f.moon().isEmpty()) tip.add(tr("fishing.moon", f.moon().replace(",", ", ")));
            c.hot().add(x, y - 1, w(), 10, null, tip);
            y += 10;
        }
        if (right) return;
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
