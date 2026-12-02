package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.ledger.Ledger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Ledger's Brews spread (#1220): every brew you remember, listed by base, each with its ribbon; the chosen one's
 * makings on the right, with the three things you can do with it: bookmark it, brew it at the cauldron in front of
 * you, or write it out to a card for a sheet of paper. Reads {@link RememberedBrews#latest}, which the server sends
 * on login and whenever a brew is remembered or bookmarked.
 */
final class BrewsPage {
    private String selected;
    private int offset;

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
        List<Row> rows = new ArrayList<>();
        for (AlchemyMemory.Recipe r : all) {
            if (rows.isEmpty() || !rows.get(rows.size() - 1).map().equals(r.mapId())) rows.add(new Row(r.mapId(), null));
            rows.add(new Row(r.mapId(), r));
        }
        AlchemyMemory.Recipe open = all.stream().filter(r -> r.key().equals(selected)).findFirst().orElse(all.get(0));

        int y = top + 16, per = Math.max(1, (bottom - 12 - y) / 11);
        offset = Math.max(0, Math.min(offset, Math.max(0, rows.size() - per)));
        for (int i = offset; i < Math.min(rows.size(), offset + per); i++, y += 11) {
            Row row = rows.get(i);
            if (row.recipe() == null) {
                ink(g, font, Component.translatable("exile_core.alchemy.map." + row.map()), lx, y, FADED);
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
        int rowsPer = per;
        if (offset > 0) {
            ink(g, font, Component.literal("▲"), lx, bottom - 10, FADED);
            hot.add(lx, bottom - 10, 40, 10, () -> offset = Math.max(0, offset - rowsPer), null);
        }
        if (offset + per < rows.size()) {
            ink(g, font, Component.literal("▼"), lx + 50, bottom - 10, FADED);
            hot.add(lx + 50, bottom - 10, 40, 10, () -> offset += rowsPer, null);
        }
        recipe(g, font, open, rx, top, hot, send);
    }

    /** The right page: what the brew makes, on what, how true it landed, its makings, and what you can do with it. */
    private static void recipe(GuiGraphics g, Font font, AlchemyMemory.Recipe r, int x, int y, Hot hot,
                               BiConsumer<Ledger.Action, String> send) {
        y = wrap(g, font, name(r), x, y, INK) + 2;
        ink(g, font, Component.translatable("exile_core.alchemy.card_base", Component.translatable("exile_core.alchemy.map." + r.mapId())), x, y, FADED);
        y += 10;
        ink(g, font, tr("accuracy", Math.round(r.accuracy() * 100)), x, y, FADED);
        y += 14;
        ink(g, font, tr("makings"), x, y, INK);
        y += 10;
        for (Map.Entry<String, Integer> e : r.card().ingredients().entrySet()) {
            y = making(g, font, Component.translatable("exile_core.alchemy.ingredient." + e.getKey()), e.getValue(), x, y);
        }
        for (Map.Entry<String, Integer> e : r.card().salts().entrySet()) {
            String salt = e.getKey().contains(":") ? e.getKey().substring(e.getKey().indexOf(':') + 1) : e.getKey();
            y = making(g, font, Component.translatable("item.exile_core." + salt), e.getValue(), x, y);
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
