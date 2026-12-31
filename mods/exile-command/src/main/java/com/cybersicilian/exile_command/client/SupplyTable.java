package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import static com.cybersicilian.exile_command.client.TownInk.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Goods opens trade on the good itself. Its last column follows the bottleneck to the relevant desk. */
final class SupplyTable {
    private SupplyTable() {}

    static Component label(String id) {
        if (id.isEmpty()) return Component.empty();
        String words = id.replace('_', ' ');
        return Component.literal(Character.toUpperCase(words.charAt(0)) + words.substring(1));
    }

    static String good(String id) {
        String localized=Component.translatableWithFallback("exile_commons.good."+id,label(id).getString()).getString();
        return title(localized);
    }

    static String title(String localized) {
        var text=new StringBuilder(localized.length());
        boolean start=true;
        for (int i=0;i<localized.length();) {
            int point=localized.codePointAt(i);
            text.appendCodePoint(start?Character.toTitleCase(point):point);
            start=Character.isWhitespace(point);
            i+=Character.charCount(point);
        }
        return text.toString();
    }

    static String query(String id) { return id + " " + good(id); }

    static Component action(Good row) {
        Component subject = label(row.subject());
        return switch (row.cause()) {
            case INPUT -> msg("feed", "Supply %s", subject);
            case ROOM -> msg("room", "Build a %s or free a work seat.", subject);
            case STAFF -> msg("staff", "Add a %s post in Jobs.", subject);
            case CLOSED -> msg("closed", "Reopen %s in Jobs.", subject);
            case PHYSICAL -> msg("physical", "Check %s at a station or district.", subject);
            case BUSY -> msg("busy", "%s is filling another order. Wait or check Jobs.", subject);
            case NONE -> msg("manage", "Manage exports in Trade.");
        };
    }

    private static String mark(Good row) {
        String what = label(row.subject()).getString();
        return switch (row.cause()) {
            case INPUT -> "← " + what;
            case ROOM -> "+ " + what;
            case STAFF -> "+ " + what;
            case CLOSED -> word("reopen", what).getString();
            case PHYSICAL -> what;
            case BUSY -> "… " + what;
            case NONE -> row.supply() > 0 ? word("missing_units", row.supply()).getString() : word("trade").getString();
        };
    }

    static Component msg(String key, String english, Object... args) {
        return Component.translatableWithFallback("town_page.exile_command.supply." + key, english, args);
    }

    static String rate(int v) {
        return v % 10 == 0 ? Integer.toString(v / 10) : String.format(Locale.ROOT, "%.1f", v / 10.0);
    }

    private static CivicGlyph destination(Good row) {
        return switch (row.cause()) {
            case STAFF, CLOSED, BUSY -> CivicGlyph.JOBS;
            case ROOM -> CivicGlyph.BUILD;
            case PHYSICAL -> CivicGlyph.STATIONS;
            case INPUT -> CivicGlyph.TRADE;
            case NONE -> row.supply() > 0 ? CivicGlyph.DELIVERY : CivicGlyph.TRADE;
        };
    }

    static void number(GuiGraphics g, Font font, int x, int y, int start, int end, String text, int ink) {
        int room = end - start - 4;
        int left = x + end - 3 - Math.min(room, font.width(text));
        TownInk.label(g, font, text, left, y + 5, room, ink);
    }

    static void findHint(GuiGraphics g, Font f, TableSearch<?> find, int mx, int my, int x, int y, int width, int h) {
        boolean hover = mx >= x && mx < x + width && my >= y && my < y + h;
        if (find.typing() || hover) g.fill(x, y + h - 2, x + width, y + h - 1, GOLD);
        if (hover) g.renderComponentTooltip(f, List.of(msg("find", "Find Goods · Click or press /"),
                msg("clear", "Right-click or Esc clears the filter.")), mx, my);
    }

    static void render(GuiGraphics g, Font f, TableSearch<Good> find, List<Good> goods, int x, int y, int w, int step, int scroll,
                       int rows, String selected, boolean keyboard, int mx, int my) {
        var grid = new MarketGrid(w);
        g.fill(x, y, x + w, y + step - 1, HEAD);
        TownInk.label(g, f, find.title(word("good").getString()), x + 3, y + 5, grid.nameEnd() - 6, GOLD);
        number(g, f, x, y, grid.nameEnd(), grid.makeEnd(), word("made").getString(), INK);
        number(g, f, x, y, grid.makeEnd(), grid.needEnd(), word("used").getString(), INK);
        number(g, f, x, y, grid.needEnd(), grid.stockEnd(), word("stock").getString(), INK);
        CivicGlyph.WORKERS.draw(g, x + grid.next() - 15, y + 3);
        TownInk.label(g, f, word("next").getString(), x + grid.next() + 4, y + 5, 30, GOLD);
        findHint(g, f, find, mx, my, x, y, grid.nameEnd(), step);
        if (goods.isEmpty()) {
            TownInk.label(g, f, (find.filtered() ? msg("empty", "No matching goods. Esc clears the filter.")
                    : Component.translatable("trade.exile_command.no_goods")).getString(), x + 4, y + step + 4, w - 8, DIM);
            return;
        }
        int end = Math.min(goods.size(), scroll + rows);
        if (goods.size() > rows) number(g, f, x, y, grid.next() + 33, w,
                (scroll + 1) + "–" + end + "/" + goods.size(), DIM);
        int over = mx < x || mx >= x + w ? -1 : TableIntent.at(scroll, rows, step, my - y - step);
        int focus = -1;
        for (int i = scroll; i < end; i++) {
            Good r = goods.get(i);
            int ry = y + step * (i - scroll + 1);
            if (selected.equals(r.id())) focus = i;
            row(g, x, ry, w, step - 1, i, i == over, i == focus);
            int a = x + grid.next();
            if (over == i && mx >= a) g.fill(a + 1, ry, x + w, ry + step - 1, SELECT);
            if (r.shortDays() > 0) {
                g.fill(x + 5, ry + 3, x + 7, ry + 9, WARN);
                g.fill(x + 5, ry + 11, x + 7, ry + 13, WARN);
            }
            TownInk.label(g, f, good(r.id()), x + 11, ry + 5, grid.nameEnd() - 13,
                    r.shortDays() > 0 ? WARN : INK);
            number(g, f, x, ry, grid.nameEnd(), grid.makeEnd(), rate(r.madeTenths()), r.madeTenths() > 0 ? INK : DIM);
            number(g, f, x, ry, grid.makeEnd(), grid.needEnd(), rate(r.usedTenths()), r.netTenths() < 0 ? WARN : INK);
            number(g, f, x, ry, grid.needEnd(), grid.stockEnd(), Integer.toString(r.stock()), INK);
            number(g, f, x, ry, grid.stockEnd(), grid.next(), Integer.toString(r.makers()), r.makers() == 0 ? DIM : INK);
            destination(r).draw(g, a + 5, ry + 3);
            TownInk.label(g, f, mark(r), a + 19, ry + 5, w - grid.next() - 23, GOLD);
        }
        int at = over >= 0 ? over : keyboard ? focus : -1;
        if (at >= 0 && at < end) g.renderComponentTooltip(f, describe(goods.get(at)),
                over >= 0 ? mx : x + grid.next(), over >= 0 ? my : y + (at - scroll + 1) * step);
    }

    static List<Component> describe(Good r) {
        List<Component> tip = new ArrayList<>();
        tip.add(msg("rates", "%s · shift estimate %s made / %s needed", good(r.id()), rate(r.madeTenths()), rate(r.usedTenths())));
        tip.add(word("whole_stock", r.stock(), r.makers()));
        if (r.traded() > 0) tip.add(msg("volume", "%s traded at local markets since posting", r.traded()));
        if (r.metPercent() >= 0) {
            tip.add(msg("met", "Last household demand met · %s", r.metPercent() + "%"));
            if (r.metPercent() < 100 && r.supply() == 0)
                tip.add(msg("afford", "Stores have enough now. Check prices and wages."));
        }
        if (r.shortDays() > 0) tip.add(msg("days", "Short for %s days", r.shortDays()));
        if (r.supply() > 0) tip.add(msg("deliver", "Supply gap · %s. Check the Export Post scroll.", r.supply()));
        tip.add(action(r));
        tip.add(msg("keys", "Good → Trade    Next / Enter → follow advice"));
        return tip;
    }
}
