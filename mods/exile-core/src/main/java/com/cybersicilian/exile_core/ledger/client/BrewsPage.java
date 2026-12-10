package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * The Ledger's Brews spread (#1220): every brew you remember, listed by base, searched and filtered, each with its ribbon; the chosen one's
 * makings on the right, with the three things you can do with it: bookmark it, brew it at the cauldron in front of
 * you, or write it out to a card for a sheet of paper. Reads {@link RememberedBrews#latest}, which the server sends
 * on login and whenever a brew is remembered or bookmarked.
 */
final class BrewsPage {
    private static final Map<String, ItemLike> BASES = new LinkedHashMap<>();

    static {
        BASES.put("water", Items.WATER_BUCKET);
        BASES.put("tincture", Items.GLASS_BOTTLE);
        BASES.put("oil", Items.HONEY_BOTTLE);
        BASES.put("resonant", Items.AMETHYST_SHARD);
        BASES.put("milk", Items.MILK_BUCKET);
        BASES.put("brine", Items.PRISMARINE_CRYSTALS);
        BASES.put("gravewater", Items.BONE);
    }

    private String selected;
    final ListSearch<AlchemyMemory.Recipe> search = new ListSearch<>(BrewsPage::words);

    /** A row on the left page: a base's heading (recipe null) or one recipe under it. */
    private record Row(String map, AlchemyMemory.Recipe recipe) {}

    void draw(GuiGraphics g, Font font, int lx, int rx, int top, int bottom, Hot hot, BiConsumer<Ledger.Action, String> send) {
        List<AlchemyMemory.Recipe> all = new ArrayList<>(RememberedBrews.latest.all());
        ink(g, font, tr("title", all.size()), lx, top, INK);
        if (all.isEmpty()) {
            wrap(g, font, tr("none"), lx, top + 14, FADED);
            return;
        }
        all.sort(Comparator.comparing(AlchemyMemory.Recipe::mapId));   // stable: by base, then in the order remembered
        int y = search.draw(g, font, lx, top + 14, pageW() - 6, all, filters(), hot);
        List<AlchemyMemory.Recipe> kept = search.kept();
        List<Row> rows = new ArrayList<>();
        for (AlchemyMemory.Recipe r : kept) {
            if (rows.isEmpty() || !rows.get(rows.size() - 1).map().equals(r.mapId())) rows.add(new Row(r.mapId(), null));
            rows.add(new Row(r.mapId(), r));
        }
        AlchemyMemory.Recipe open = all.stream().filter(r -> r.key().equals(selected)).findFirst().orElse(kept.isEmpty() ? all.get(0) : kept.get(0));

        int per = Math.max(1, (bottom - 12 - y) / 11), from = search.scroll().from(rows.size(), per, lx, y, pageW() - 6, bottom - y);
        for (int i = from; i < Math.min(rows.size(), from + per); i++, y += 11) {
            Row row = rows.get(i);
            if (row.recipe() == null) {
                ink(g, font, base(row.map()), lx, y, FADED);
                continue;
            }
            AlchemyMemory.Recipe r = row.recipe();
            ribbon(g, lx + 2, y, r.bookmarked());
            hot.add(lx, y - 1, 8, 10, () -> send.accept(Ledger.Action.BREW_BOOKMARK, r.key()),
                    List.of(tr(r.bookmarked() ? "unbookmark" : "bookmark"), tr("bookmark_tip")));
            String name = font.plainSubstrByWidth(name(r).getString(), pageW() - 18);
            ink(g, font, Component.literal(name), lx + 10, y, r == open ? GOLD : INK);
            hot.add(lx + 10, y - 1, pageW() - 16, 10, () -> selected = r.key(), null);
        }
        search.scroll().arrows(g, font, lx, bottom - 9, per, hot);
        recipe(g, font, open, rx, top, bottom, hot, send);
    }

    /** Marked or not, and the base it is brewed on. */
    private static List<Filter<AlchemyMemory.Recipe>> filters() {
        List<Filter<AlchemyMemory.Recipe>> out = new ArrayList<>();
        out.add(new Filter<>("mark", "bookmarked", Items.RED_BANNER, tr("bookmarked"), AlchemyMemory.Recipe::bookmarked));
        BASES.forEach((id, icon) -> out.add(new Filter<>("base", id, icon, base(id), r -> r.mapId().equals(id))));
        return out;
    }

    /** What a brew is found by: its effects, its base and its makings. */
    private static String words(AlchemyMemory.Recipe r) {
        StringBuilder out = new StringBuilder(name(r).getString()).append(' ').append(base(r.mapId()).getString());
        r.card().ingredients().keySet().forEach(id -> out.append(' ').append(ingredient(id).getString()));
        r.card().salts().keySet().forEach(id -> out.append(' ').append(salt(id).getString()));
        return out.toString();
    }

    private static Component base(String map) { return Component.translatable("exile_core.alchemy.map." + map); }

    private static Component ingredient(String id) { return Component.translatable("exile_core.alchemy.ingredient." + id); }

    private static Component salt(String id) { return Component.translatable("item.exile_core." + id.substring(id.indexOf(':') + 1)); }

    /**
     * The right page, one line each: what the brew makes, its base with how true it landed, its makings, and what you
     * can do with it. Makings past the page fold into a "+N more" line whose tooltip names them (#1412).
     */
    private static void recipe(GuiGraphics g, Font font, AlchemyMemory.Recipe r, int x, int y, int bottom, Hot hot,
                               BiConsumer<Ledger.Action, String> send) {
        int w = pageW() - 6;
        Component name = name(r);
        ink(g, font, Component.literal(font.plainSubstrByWidth(name.getString(), w)), x, y, INK);
        if (font.width(name) > w) hot.add(x, y - 1, w, 10, null, List.of(name));
        y += 11;
        String accuracy = Math.round(r.accuracy() * 100) + "%";
        String onBase = Component.translatable("exile_core.alchemy.card_base", base(r.mapId())).getString();
        ink(g, font, Component.literal(font.plainSubstrByWidth(onBase, w - font.width(accuracy) - 4)), x, y, FADED);
        g.drawString(font, accuracy, x + w - font.width(accuracy), y, FADED, false);
        hot.add(x + w - font.width(accuracy), y - 1, font.width(accuracy), 10, null, List.of(tr("accuracy", Math.round(r.accuracy() * 100))));
        y += 14;
        ink(g, font, tr("makings"), x, y, INK);
        y += 10;
        List<Map.Entry<Component, Integer>> makings = new ArrayList<>();
        r.card().ingredients().forEach((id, n) -> makings.add(Map.entry(ingredient(id), n)));
        r.card().salts().forEach((id, n) -> makings.add(Map.entry(salt(id), n)));
        int room = Math.max(1, (bottom - 3 * 11 - 6 - y) / 10);
        int shown = makings.size() <= room ? makings.size() : room - 1;
        for (int i = 0; i < shown; i++) y = making(g, font, makings.get(i).getKey(), makings.get(i).getValue(), x, y);
        if (shown < makings.size()) {
            List<Component> rest = makings.subList(shown, makings.size()).stream()
                    .map(e -> (Component) Component.literal(e.getKey().getString() + " ×" + e.getValue())).toList();
            ink(g, font, tr("more", rest.size()), x, y, FADED);
            hot.add(x, y - 1, w, 10, null, rest);
            y += 10;
        }
        y += 6;
        y = action(g, font, hot, tr(r.bookmarked() ? "unbookmark" : "bookmark"), tr("bookmark_tip"), x, y,
                () -> send.accept(Ledger.Action.BREW_BOOKMARK, r.key()));
        y = action(g, font, hot, tr("repeat"), tr("repeat_tip"), x, y, () -> send.accept(Ledger.Action.BREW_REPEAT, r.key()));
        action(g, font, hot, tr("card"), tr("card_tip"), x, y, () -> send.accept(Ledger.Action.BREW_CARD, r.key()));
    }

    private static int making(GuiGraphics g, Font font, Component name, int n, int x, int y) {
        String line = font.plainSubstrByWidth("· " + name.getString(), pageW() - 30);
        ink(g, font, Component.literal(line), x, y, INK);
        String count = "×" + n;
        g.drawString(font, count, x + pageW() - 6 - font.width(count), y, FADED, false);
        return y + 10;
    }

    private static int action(GuiGraphics g, Font font, Hot hot, Component label, Component tip, int x, int y, Runnable click) {
        ink(g, font, label, x, y, GOLD);
        hot.add(x, y - 1, pageW() - 6, 10, click, List.of(tip));
        return y + 11;
    }

    /** The bookmark ribbon: red cloth when set, a faded outline when not. */
    private static void ribbon(GuiGraphics g, int x, int y, boolean on) {
        if (on) {
            g.fill(x, y - 1, x + 4, y + 8, RED_INK);
        } else {
            g.fill(x, y - 1, x + 4, y, FADED);
            g.fill(x, y + 7, x + 4, y + 8, FADED);
            g.fill(x, y - 1, x + 1, y + 8, FADED);
            g.fill(x + 3, y - 1, x + 4, y + 8, FADED);
        }
    }

    /** A recipe's name: its effects, joined. */
    static Component name(AlchemyMemory.Recipe r) {
        var out = Component.empty();
        List<String> ids = r.card().effectIds();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) out.append(" + ");
            out.append(Component.translatable("exile_core.alchemy.effect." + ids.get(i)));
        }
        return out;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("exile_core.ledger.brews." + key.toLowerCase(Locale.ROOT), args);
    }

    private static void ink(GuiGraphics g, Font font, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    private static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int colour) {
        for (FormattedCharSequence line : font.split(c, pageW() - 6)) {
            g.drawString(font, line, x, y, colour, false);
            y += 10;
        }
        return y;
    }
}
