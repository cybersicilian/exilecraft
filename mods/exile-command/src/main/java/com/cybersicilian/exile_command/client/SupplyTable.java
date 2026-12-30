package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Goods opens trade on the good itself. Its last column follows the bottleneck to the relevant desk. */
final class SupplyTable {
    static final int FIND = 82, NEXT = 205;
    private static final int TEXT = 0xFFE8E8E8, GOLD = 0xFFFFD27F, DIM = 0xFFB4B4B4, WARN = 0xFFFFB030;
    private static final int[] EDGES = {2, FIND, 113, 146, 177, NEXT, 298};

    private SupplyTable() {}

    static Component label(String id) {
        if (id.isEmpty()) return Component.empty();
        String words = id.replace('_', ' ');
        return Component.literal(Character.toUpperCase(words.charAt(0)) + words.substring(1));
    }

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
            case CLOSED -> "× " + what;
            case PHYSICAL -> "◆ " + what;
            case BUSY -> "… " + what;
            case NONE -> row.supply() > 0 ? "↓ " + row.supply() : "→";
        };
    }

    static Component msg(String key, String english, Object... args) {
        return Component.translatableWithFallback("town_page.exile_command.supply." + key, english, args);
    }

    private static String rate(int v) {
        return v % 10 == 0 ? Integer.toString(v / 10) : String.format(Locale.ROOT, "%.1f", v / 10.0);
    }

    private static void cell(GuiGraphics g, Font f, String text, int x, int y, int i, int color) {
        int width = EDGES[i + 1] - EDGES[i] - 4;
        String shown = f.width(text) <= width ? text : f.plainSubstrByWidth(text, width - f.width("…")) + "…";
        g.drawString(f, shown, x + EDGES[i], y + 4, color);
    }

    static void findHint(GuiGraphics g, Font f, TableSearch<?> find, int mx, int my, int x, int y, int width, int h) {
        boolean hover = mx >= x && mx < x + width && my >= y && my < y + h;
        if (find.typing() || hover) g.fill(x, y + h - 2, x + width, y + h - 1, GOLD);
        if (hover) g.renderComponentTooltip(f, List.of(msg("find", "Find Goods · Click or press /"),
                msg("clear", "Right-click or Esc clears the filter.")), mx, my);
    }

    static void render(GuiGraphics g, Font f, TableSearch<Good> find, List<Good> goods, int x, int y, int w, int step, int scroll,
                       int rows, String selected, boolean keyboard, int mx, int my) {
        g.fill(x, y, x + w, y + step - 1, 0xFF2A2218);
        String[] headers = {find.title("Good"), "Make", "Need", "Stock", "Crew", "Next"};
        for (int i = 0; i < headers.length; i++) cell(g, f, headers[i], x, y, i, GOLD);
        findHint(g, f, find, mx, my, x, y, FIND, step);
        if (goods.isEmpty()) {
            g.drawString(f, find.filtered() ? msg("empty", "No matching goods. Esc clears the filter.")
                    : Component.translatable("trade.exile_command.no_goods"), x + 4, y + step + 4, DIM);
            return;
        }
        int end = Math.min(goods.size(), scroll + rows);
        if (goods.size() > rows) {
            String page = (scroll + 1) + "–" + end + "/" + goods.size();
            g.drawString(f, page, x + w - 2 - f.width(page), y + 4, DIM);
        }
        Good hover = null, focus = null;
        int fy = 0;
        for (int i = scroll; i < end; i++) {
            Good r = goods.get(i);
            int ry = y + step * (i - scroll + 1);
            if (mx >= x && mx < x + w && my >= ry && my < ry + step) {
                hover = r;
                g.fill(x, ry, x + w, ry + step, 0x28FFFFFF);
            }
            if (selected.equals(r.id())) {
                focus = r;
                fy = ry;
                g.renderOutline(x, ry, w, step, GOLD);
            }
            g.fill(x, ry + step - 1, x + w, ry + step, 0x30FFFFFF);
            String risk = r.shortDays() > 0 ? "! " : "";
            cell(g, f, risk + label(r.id()).getString(), x, ry, 0, r.shortDays() > 0 ? WARN : TEXT);
            cell(g, f, rate(r.madeTenths()), x, ry, 1, r.madeTenths() > 0 ? TEXT : DIM);
            cell(g, f, rate(r.usedTenths()), x, ry, 2, r.netTenths() < 0 ? WARN : TEXT);
            cell(g, f, Integer.toString(r.stock()), x, ry, 3, TEXT);
            cell(g, f, Integer.toString(r.makers()), x, ry, 4, DIM);
            cell(g, f, mark(r), x, ry, 5, r.subject().isEmpty() && r.supply() == 0 ? DIM : GOLD);
        }
        Good r = hover != null ? hover : keyboard && (mx < x || mx >= x + w || my < y || my >= y + (rows + 1) * step) ? focus : null;
        if (r == null) return;
        List<Component> tip = new ArrayList<>();
        tip.add(msg("rates", "%s · shift estimate %s made / %s needed", label(r.id()), rate(r.madeTenths()), rate(r.usedTenths())));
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
        g.renderComponentTooltip(f, tip, hover != null ? mx : x + NEXT, hover != null ? my : fy);
    }
}
