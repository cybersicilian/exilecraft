package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile.rules.work.WorkerSkills;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The same six skill columns fit the 298-pixel town page at every GUI scale. */
final class SkillTable {
    static final int LEFT = 92, COL = 23, EDGE = LEFT + COL * SkillNetwork.WIDTH, ACTION = EDGE + 28;
    private static final int GOLD = 0xFFFFD27F, TEXT = 0xFFF0EADB, DIM = 0xFFBDB5A7, HEADER = 0xFF2A2218,
            GREEN = 0xFF94E5AD, LINE = 0x34FFFFFF, HOVER = 0x24FFFFFF;
    private SkillTable() {}

    static int column(int dx) { return (dx - LEFT) / COL; }
    static Component words(String key, Object... args) {
        return Component.translatable("skills.exile_command." + key, args);
    }

    private static Component trade(String id) {
        return id.isEmpty() ? words("idle") : Component.translatable("exile_commons.trade." + id);
    }

    private static Component skill(String id) {
        String label = Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
        return Component.translatableWithFallback("exile_core.skill." + id, label);
    }

    private static String name(Row row) {
        return !row.name().isBlank() ? row.name()
                : words("hand", row.worker().toString().substring(0, 4).toUpperCase(Locale.ROOT)).getString();
    }

    private static Item icon(String skill) {
        return switch (skill) {
            case "construction" -> Items.BRICKS;
            case "logging" -> Items.IRON_AXE;
            case "mining" -> Items.IRON_PICKAXE;
            case "agility" -> Items.LEATHER_BOOTS;
            case "farming" -> Items.WHEAT;
            case "foraging" -> Items.SWEET_BERRIES;
            case "cooking" -> Items.BREAD;
            case "smithing" -> Items.ANVIL;
            case "engineering" -> Items.PISTON;
            case "tailoring" -> Items.SHEARS;
            case "archery" -> Items.BOW;
            case "exploration" -> Items.COMPASS;
            case "alchemy" -> Items.BREWING_STAND;
            case "arcana" -> Items.ENCHANTING_TABLE;
            case "firemaking" -> Items.FLINT_AND_STEEL;
            case "gardening" -> Items.POPPY;
            case "hunting" -> Items.RABBIT;
            case "pottery" -> Items.FLOWER_POT;
            case "dyeing" -> Items.BLUE_DYE;
            case "reading" -> Items.BOOK;
            case "fermentation" -> Items.BARREL;
            case "preserving" -> Items.DRIED_KELP;
            default -> null;
        };
    }

    private static String speed(String skill, int level) {
        double factor = skill.equals("agility") ? WorkerSkills.carryFactor(level) : StationPace.levelFactor(level);
        return Math.round(factor * 100) + "%";
    }

    private static void cell(GuiGraphics g, Font f, Cell c, int x, int y, int h, boolean major) {
        int level = XpCurve.levelForXp(c.xp());
        int n = c.learning() - 1;
        g.drawCenteredString(f, Integer.toString(level), x + (n > 0 ? 9 : 11), y + 3, major ? GOLD : TEXT);
        // One or two ticks mark accelerated learning, independently of the numeric level.
        for (int j = 0; j < n; j++) g.fill(x + 16 + j * 3, y + 5, x + 18 + j * 3, y + 10, GREEN);
        long floor = XpCurve.xpForLevel(level), span = XpCurve.xpForLevel(level + 1) - floor;
        int width = span == 0 ? 18 : Math.clamp(18 * (c.xp() - floor) / span, 0, 18);
        g.fill(x + 2, y + h - 3, x + 20, y + h - 2, LINE);
        g.fill(x + 2, y + h - 3, x + 2 + width, y + h - 2, major ? GOLD : DIM);
    }

    private static String action(Row r, Query q, boolean edit) {
        if (!edit) return "locked";
        if (q.trade().equals(r.pin())) return q.trade().equals(r.job()) ? "free" : "waiting";
        if (!r.held().isEmpty()) return "locked";
        return r.pin().isEmpty() ? "pin" : "move";
    }

    private static List<Component> explain(Row r, Book b, int i) {
        var tip = new ArrayList<Component>();
        var q = b.header().query();
        tip.add(words("worker", name(r), trade(r.job())));
        if (i >= 0 && i < b.skills().size()) {
            String id = b.skills().get(i);
            Cell c = r.cells().get(i);
            int level = XpCurve.levelForXp(c.xp());
            tip.add(words("level", skill(id), level, c.learning()));
            tip.add(words(id.equals("agility") ? "carry" : "pace", speed(id, level)));
            tip.add(level >= XpCurve.MAX_LEVEL ? words("cap") : words("next", c.xp(), XpCurve.xpToNext(c.xp())));
        }
        if (!r.pin().isEmpty()) tip.add(words(r.job().equals(r.pin()) ? "assigned" : "reserved", trade(r.pin())));
        if (!b.header().mayEdit()) tip.add(words("readonly"));
        else if (q.trade().equals(r.pin())) tip.add(words("release"));
        else if (!r.held().isEmpty()) tip.add(words(r.held()));
        else tip.add(words("assign", trade(q.trade())));
        return tip;
    }

    static void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int first, int count, int mx, int my,
                     Query q, Book b, int focus, int keyboard, boolean pending) {
        g.fill(x, y, x + w, y + h - 1, HEADER);
        String back = "‹ " + trade(q.trade()).getString();
        g.drawString(f, f.plainSubstrByWidth(back, LEFT - 6), x + 3, y + 4, GOLD);
        if (b == null) {
            g.drawString(f, words("loading"), x + 3, y + h + 4, DIM);
            return;
        }
        int dx = mx - x, over = dx >= LEFT && dx < EDGE ? column(dx) : -1;
        boolean in = keyboard < 0 && dx >= 0 && dx < w;
        var tip = List.<Component>of();
        boolean head = in && my >= y && my < y + h;
        if (head) tip = List.of(words("back"), words("keys"), words("pages"));
        for (int i = 0; i < b.skills().size(); i++) {
            String id = b.skills().get(i);
            int sx = x + LEFT + i * COL;
            if (head && over == i) {
                g.fill(sx, y, sx + COL - 1, y + h - 1, HOVER);
                tip = List.of(words("sort", skill(id), i + 1), words("ticks"), words("keys"));
            }
            Item item = icon(id);
            if (item != null) DefenceIcons.small(g, new ItemStack(item), sx + 6, y + 3);
            else g.drawString(f, f.plainSubstrByWidth(skill(id).getString(), 16), sx + 2, y + 3, TEXT);
            if (i == q.sort()) {
                g.fill(sx + 1, y + h - 3, sx + COL - 1, y + h - 1, GOLD);
                g.drawString(f, "↓", sx + 15, y + 3, GOLD);
            }
        }
        if (q.group() > 0) g.drawCenteredString(f, "‹", x + EDGE + 7, y + 4, GOLD);
        if (q.group() + 1 < b.header().groups()) g.drawCenteredString(f, "›", x + EDGE + 21, y + 4, GOLD);
        int pages = Math.ceilDiv(b.header().total(), SkillNetwork.PAGE);
        if (pages > 1) {
            if (q.page() > 0) g.drawCenteredString(f, "↑", x + ACTION + 10, y + 4, GOLD);
            if (q.page() + 1 < pages) g.drawCenteredString(f, "↓", x + ACTION + 30, y + 4, GOLD);
        } else g.drawCenteredString(f, pending ? "…" : Integer.toString(b.header().total()), x + ACTION + 20, y + 4, DIM);
        if (head && dx >= EDGE) tip = List.of(words("groups", q.group() + 1, b.header().groups()),
                words("roster", q.page() + 1, Math.max(1, pages), b.header().total()), words("pages"));
        if (b.people().isEmpty()) g.drawString(f, words("empty"), x + 3, y + h + 4, DIM);
        for (int i = first; i < Math.min(first + count, b.people().size()); i++) {
            Row r = b.people().get(i);
            int ry = y + (i - first + 1) * h;
            boolean hover = in && my >= ry && my < ry + h;
            if (hover || focus == i) g.fill(x, ry, x + w, ry + h - 1, HOVER);
            if (focus == i) g.fill(x, ry, x + 2, ry + h - 1, GOLD);
            g.fill(x, ry + h - 1, x + w, ry + h, LINE);
            JobsTab.jobIcon(g, r.job(), x + 4, ry + 4);
            g.drawString(f, f.plainSubstrByWidth(name(r), LEFT - 18), x + 15, ry + 4, r.held().isEmpty() ? TEXT : DIM);
            for (int k = 0; k < r.cells().size(); k++) {
                int sx = x + LEFT + k * COL;
                cell(g, f, r.cells().get(k), sx, ry, h, k == q.sort());
                if (focus == i && keyboard == k) g.renderOutline(sx, ry, COL, h, GOLD);
            }
            String rate = speed(b.skills().get(q.sort()), XpCurve.levelForXp(r.cells().get(q.sort()).xp()));
            g.drawCenteredString(f, rate, x + EDGE + 14, ry + 4, DIM);
            String act = action(r, q, b.header().mayEdit());
            if (hover && dx >= ACTION) g.fill(x + ACTION, ry, x + w, ry + h - 1, HOVER);
            g.drawCenteredString(f, words(act), x + ACTION + 20, ry + 4, act.equals("locked") ? DIM : GOLD);
            if (hover) tip = explain(r, b, dx >= EDGE && dx < ACTION ? q.sort() : over);
            else if (focus == i && keyboard >= 0) {
                tip = explain(r, b, keyboard);
                mx = x + LEFT + keyboard * COL + COL / 2;
                my = ry + h;
            }
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(f, tip, mx, my);
    }
}
