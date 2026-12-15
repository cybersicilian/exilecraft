package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.geo.RegionSurvey;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionReport;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A region's gazetteer entry, written on the atlas's right-hand page: its name and kind as a heading, then ruled
 * tables in small print, the way a printed atlas's gazetteer reads. The Land: area, height, its highest peak, what
 * ground it is (each share with a hatched bar), its rivers and lakes. Settlements: one row per town the reader
 * knows, with its tier, folk, treasury, days of food, mood, safety and the reader's standing there, and a line for
 * the ones they've only heard of. Ground the reader hasn't walked shows only its name.
 *
 * Pure drawing: {@link AtlasScreen} owns the page's place and asks the server for entries.
 */
final class GazetteerPage {
    private static final int INK = 0xFF2A1A0C;
    private static final int RED_INK = 0xFFA8322A;
    private static final int FADED_INK = 0xFF6A5638;
    private static final int RULE = 0xFF9C8A62;
    private static final float PRINT = 0.6f;
    private static final int LINE = 7;
    /** Most ground kinds the Land table lists. */
    private static final int GROUNDS = 4;
    /** Settlement table columns: left edge of each as a share of the page's width. */
    private static final float[] COLUMNS = {0, 0.30f, 0.45f, 0.56f, 0.76f, 0.85f, 0.93f};
    private static final String[] HEADS = {"name", "tier", "folk", "wealth", "food", "mood", "you"};

    private final Font font;

    GazetteerPage(Font font) {
        this.font = font;
    }

    /** Draws the entry in the page's box (x0, y0, x1, y1); a null entry is still being surveyed. */
    void draw(GuiGraphics g, int[] box, RegionReport r) {
        int x0 = box[0];
        int x1 = box[2];
        int y = box[1];
        if (r == null) {
            print(g, key("surveying").getString(), x0, y + 4, FADED_INK, 0.75f, true);
            return;
        }
        y = heading(g, r, x0, x1, y);
        if (!r.walked()) {
            print(g, key("unwalked").getString(), x0, y + 2, FADED_INK, 0.75f, true);
            return;
        }
        y = land(g, r, x0, x1, y);
        settlements(g, r, x0, x1, y + 4, box[3]);
    }

    private int heading(GuiGraphics g, RegionReport r, int x0, int x1, int y) {
        g.drawString(font, r.name(), x0, y, INK, false);
        y += 10;
        if (!r.kind().isEmpty()) {
            print(g, r.kind() + " · " + capitalise(r.ring()), x0, y, FADED_INK, 0.75f, true);
            y += 8;
        }
        g.fill(x0, y, x1, y + 1, INK);
        g.fill(x0, y + 2, x1, y + 3, RULE);
        return y + 6;
    }

    private int land(GuiGraphics g, RegionReport r, int x0, int x1, int y) {
        y = section(g, key("land").getString(), x0, x1, y);
        int value = x0 + (x1 - x0) * 3 / 10;
        RegionSurvey s = r.land();
        y = row(g, key("area").getString(), area(s.area()), x0, value, y);
        y = row(g, key("height").getString(), key("height.span", s.low(), s.high()).getString(), x0, value, y);
        if (!r.peak().isEmpty()) {
            y = row(g, key("peak").getString(), r.peak() + ", " + r.peakY(), x0, value, y);
        }
        List<RegionSurvey.Share> ground = s.ground();
        for (int i = 0; i < Math.min(GROUNDS, ground.size()); i++) {
            RegionSurvey.Share share = ground.get(i);
            String label = i == 0 ? key("ground").getString() : "";
            y = row(g, label, key("ground." + share.ground().name().toLowerCase(Locale.ROOT)).getString(), x0, value, y);
            int bx = x0 + (x1 - x0) * 6 / 10;
            int bw = Math.round((x1 - bx - 18) * share.percent() / 100f);
            hatch(g, bx, y - LINE + 1, bw);
            print(g, share.percent() + "%", x1 - 16, y - LINE, INK, PRINT, false);
        }
        for (int i = 0; i < r.waters().size(); i++) {
            RegionReport.Water w = r.waters().get(i);
            String what = w.length() > 0 ? key("river.length", w.name(), kilometres(w.length())).getString() : w.name();
            y = row(g, i == 0 ? key("waters").getString() : "", what, x0, value, y);
        }
        // The region's sherds, a collecting set (#1478): named by the ring the region lies in.
        String sherds = "screen.exile_wilderness.gazetteer.sherds." + r.ring().toLowerCase(Locale.ROOT);
        if (net.minecraft.client.resources.language.I18n.exists(sherds)) {
            y = row(g, key("sherds").getString(), Component.translatable(sherds).getString(), x0, value, y);
        }
        return y;
    }

    private void settlements(GuiGraphics g, RegionReport r, int x0, int x1, int y, int bottom) {
        y = section(g, key("settlements").getString(), x0, x1, y);
        if (r.towns().isEmpty()) {
            print(g, key("no_towns").getString(), x0, y, FADED_INK, PRINT, true);
            y += LINE + 1;
        } else {
            int w = x1 - x0;
            for (int c = 0; c < HEADS.length; c++) {
                print(g, key("col." + HEADS[c]).getString(), x0 + Math.round(COLUMNS[c] * w), y, FADED_INK, PRINT, false);
            }
            y += LINE;
            g.fill(x0, y - 1, x1, y, RULE);
            for (RegionTowns.Town t : r.towns()) {
                if (y + LINE > bottom - LINE) {
                    break;
                }
                String[] cells = {t.name(), capitalise(t.tier()), String.valueOf(t.population()), coins(t.wealth()),
                        days(t.foodDays()), pct(t.mood()), signed(t.standing())};
                for (int c = 0; c < cells.length; c++) {
                    int colour = c == 4 && t.foodDays() < 2 ? RED_INK : INK;
                    print(g, fit(cells[c], Math.round(((c + 1 < COLUMNS.length ? COLUMNS[c + 1] : 1) - COLUMNS[c]) * w) - 2),
                            x0 + Math.round(COLUMNS[c] * w), y, colour, PRINT, false);
                }
                y += LINE;
                if (!t.bans().isEmpty() && y + LINE <= bottom - LINE) {
                    print(g, fit(contraband(t), w - 8), x0 + 8, y, RED_INK, PRINT, true);   // Smuggling's Contraband line (#2720)
                    y += LINE;
                }
            }
        }
        if (r.unseen() > 0) {
            print(g, key("unseen", r.unseen()).getString(), x0, y + 1, FADED_INK, PRINT, true);
        }
    }

    /** The Contraband line: what the town bans, and what its fence pays for it. */
    private static String contraband(RegionTowns.Town t) {
        StringBuilder goods = new StringBuilder();
        for (String grade : t.bans().split(",")) {
            if (goods.length() > 0) goods.append(", ");
            goods.append(key("bans." + grade).getString());
        }
        String list = goods.toString();
        return t.fencePays() > 0 ? key("bans.line.fence", list, t.fencePays()).getString() : key("bans.line", list).getString();
    }

    /** A small-capital section title over a hairline. */
    private int section(GuiGraphics g, String title, int x0, int x1, int y) {
        print(g, title.toUpperCase(Locale.ROOT), x0, y, RED_INK, 0.7f, false);
        g.fill(x0, y + 7, x1, y + 8, RULE);
        return y + 10;
    }

    private int row(GuiGraphics g, String label, String value, int x0, int valueX, int y) {
        print(g, label, x0, y, FADED_INK, PRINT, false);
        print(g, value, valueX, y, INK, PRINT, false);
        return y + LINE;
    }

    /** A share's bar, hatched in ink like an engraved key. */
    private static void hatch(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 4, 0x302A1A0C);
        for (int i = 0; i < w; i += 2) {
            g.fill(x + i, y, x + i + 1, y + 4, INK);
        }
    }

    private void print(GuiGraphics g, String s, int x, int y, int colour, float scale, boolean italic) {
        Component c = italic ? Component.literal(s).withStyle(ChatFormatting.ITALIC) : Component.literal(s);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
        g.drawString(font, c, 0, 0, colour, false);
        pose.popPose();
    }

    /** The text cut to fit a column of this many GUI pixels at the small print's scale. */
    private String fit(String s, int width) {
        int room = Math.round(width / PRINT);
        return font.width(s) <= room ? s : font.plainSubstrByWidth(s, room - font.width(".")) + ".";
    }

    private static Component key(String k, Object... args) {
        return Component.translatable("screen.exile_wilderness.gazetteer." + k, args);
    }

    private static String area(long blocks) {
        return key("area.km", String.format(Locale.ROOT, "%.1f", blocks / 1_000_000.0)).getString();
    }

    private static String kilometres(int blocks) {
        return String.format(Locale.ROOT, "%.1f", blocks / 1000.0);
    }

    /** The two largest coins of a treasury ("3g 40s 12c" reads "3g 40s"). */
    private static String coins(String wealth) {
        String[] parts = wealth.split(" ");
        return parts.length <= 2 ? wealth : parts[0] + " " + parts[1];
    }

    private static String days(double d) {
        return !Double.isFinite(d) || d > 999 ? "∞" : Math.round(d) + "d";
    }

    private static String pct(double v) {
        return String.valueOf(Math.round(Mth.clamp(v, 0, 100)));
    }

    private static String signed(double v) {
        long n = Math.round(v);
        return n > 0 ? "+" + n : String.valueOf(n);
    }

    private static String capitalise(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.ROOT);
    }
}
