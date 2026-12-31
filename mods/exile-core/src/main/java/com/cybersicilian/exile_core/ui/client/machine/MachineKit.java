package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The machine panel's pieces, drawn on {@link DuskArt} (#2552): the state mark, a buffer slot with its fill, a
 * one-click chip, the why-mark, grade diamonds and the Record sparkline. Every machine's panel is put together from
 * these, so they all read alike (docs/feedback.md § Icons before words: icons and figures, words on hover).
 */
public final class MachineKit {
    public static final int SLOT = DuskSlots.PITCH, CHIP_H = 18;

    private MachineKit() {}

    /** A state's colour: green working, red starved, amber blocked, ember hot, muted idle. */
    public static int colour(MachinePanel.Kind kind) {
        return switch (kind) {
            case WORKING -> Dusk.STAMINA;
            case STARVED -> Dusk.HEALTH;
            case BLOCKED -> Dusk.CALORIES;
            case HOT -> com.cybersicilian.exile_core.cue.Cue.Gauge.HEAT.tint & 0xFFFFFF;
            case IDLE -> Dusk.MUTED;
        };
    }

    private static final HudGlyph PLAY = HudGlyph.of(".#...", ".##..", ".###.", ".##..", ".#...");
    private static final HudGlyph STOP = HudGlyph.of("#####", "#...#", "#...#", "#...#", "#####");
    private static final HudGlyph PAUSE = HudGlyph.of(".#.#.", ".#.#.", ".#.#.", ".#.#.", ".#.#.");
    private static final HudGlyph ALERT = HudGlyph.of("..#..", "..#..", "..#..", ".....", "..#..");

    static HudGlyph symbol(MachinePanel.Kind kind) {
        return switch (kind) {
            case WORKING -> PLAY;
            case STARVED -> ALERT;
            case HOT -> HudGlyph.FLAME;
            case IDLE -> PAUSE;
            case BLOCKED -> STOP;
        };
    }

    /** Silhouettes keep state readable in monochrome, including on the smallest GUI scale. */
    public static void stateMark(GuiGraphics g, int cx, int cy, MachinePanel.Kind kind) {
        var mark = symbol(kind);
        DuskArt.diamond(g, cx, cy, 8, DuskArt.opaque(Dusk.EDGE));
        DuskArt.diamond(g, cx, cy, 7, DuskArt.opaque(colour(kind)));
        DuskArt.bitmap(g, cx - 2, cy - 2, mark.rows(), 5, 5, DuskArt.opaque(Dusk.EDGE));
    }

    /** The tool or resource that fits a connection. The caption and tooltip supply its direction. */
    static Item icon(MachinePanel.Link link) {
        return switch (link) {
            case ITEM_IN, CHUTE -> Items.HOPPER;
            case ITEM_OUT, STORAGE -> Items.CHEST;
            case ITEMS -> Items.BARREL;
            case SHELF -> Items.BOOKSHELF;
            case FLUID, FLUID_IN, FLUID_OUT -> Items.BUCKET;
            case POWER_IN, POWER_OUT, POWER -> Wiring.wire(WireColour.RED);
            case SHAFT -> Items.IRON_BARS;
            case BEAM -> Items.END_ROD;
            case TRITIUM -> Items.GLASS_BOTTLE;
            case FUEL -> Items.COAL;
            case WATER -> Items.WATER_BUCKET;
            case PATIENT -> Items.STONE_PRESSURE_PLATE;
            case DIAL -> Items.CLOCK;
            case STATION -> Items.CRAFTING_TABLE;
            case CHIME -> Items.NOTE_BLOCK;
            case LASER -> Items.BEACON;
            case ACID -> Items.BREWING_STAND;
            case BRAKE -> Items.LEVER;
            case RELEASE -> Items.OAK_FENCE_GATE;
            case GUTTER -> Items.CAULDRON;
            case EXHAUST -> Items.BRICK_WALL;
        };
    }

    static void progress(GuiGraphics g, Font font, int x, int y, int width, float share, Component caption) {
        share = Math.clamp(share, 0f, 1f);
        g.drawCenteredString(font, caption, x + width / 2 - 2, y + 1, DuskArt.opaque(Dusk.TEXT));
        MachineInstruments.scale(g, x + 1, y + 12, width - 9, share, Dusk.GILT);
        for (int i = 0; i < 4; i++)
            g.fill(x + width - 6 + i, y + 10 + i, x + width - 5 + i, y + 17 - i, DuskArt.opaque(Dusk.GILT));
    }

    /** The why-mark: a small gilt-edged box with a "?", lit under the mouse. */
    public static void whyMark(GuiGraphics g, Font font, int x, int y, boolean lit) {
        g.fill(x, y, x + 11, y + 11, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON));
        DuskArt.box(g, x, y, 11, 11, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.GILT_DIM));
        g.drawString(font, "?", x + 3, y + 2, DuskArt.opaque(Dusk.HEADING), false);
    }

    /** A slot holding {@code stack}, a fill bar along its foot in {@code tint} (none when fill is 0), a lock mark. */
    public static void slot(GuiGraphics g, Font font, int x, int y, ItemStack stack, float fill, int tint, boolean locked, boolean current) {
        DuskSlots.stack(g, font, x + 1, y + 1, stack, current, false);
        // The foot of the item belongs to durability, charge and rarity. Fill lives in the outer edge.
        if (fill > 0f) g.fill(x + 1, y + 17, x + 1 + Math.round(16 * Math.clamp(fill, 0f, 1f)), y + 18, DuskArt.opaque(tint));
        if (locked) {
            int lock = DuskArt.opaque(Dusk.GILT_HI);
            DuskArt.box(g, x + 12, y, 4, 4, lock);
            g.fill(x + 11, y + 3, x + 17, y + 6, lock);
        }
    }

    /** An empty slot showing where something could go: a dim "+". */
    public static void ghostSlot(GuiGraphics g, Font font, int x, int y, boolean lit) {
        DuskSlots.well(g, x + 1, y + 1, false);
        if (lit) DuskArt.box(g, x, y, SLOT, SLOT, DuskArt.opaque(Dusk.GILT_DIM));
        g.drawString(font, "+", x + 6, y + 5, DuskArt.opaque(lit ? Dusk.HEADING : Dusk.MARK), false);
    }

    /** The width {@link #chip} takes. */
    public static int chipWidth(Font font, ItemStack icon, Component text) {
        return (icon.isEmpty() ? 4 : 19) + font.width(text) + 5;
    }

    /** A one-click chip: an icon and a short word on a button face; returns its width. */
    public static int chip(GuiGraphics g, Font font, int x, int y, ItemStack icon, Component text, boolean lit) {
        int w = chipWidth(font, icon, text);
        g.fill(x, y, x + w, y + CHIP_H, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON));
        DuskArt.box(g, x, y, w, CHIP_H, DuskArt.opaque(lit ? Dusk.GILT : Dusk.SLOT_EDGE));
        int tx = x + 4;
        if (!icon.isEmpty()) {
            g.renderItem(icon, x + 1, y + 1);
            tx = x + 19;
        }
        g.drawString(font, text, tx, y + 5, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.TEXT), false);
        return w;
    }

    /** The width {@link #stage} takes. */
    public static int stageWidth(Font font, MachinePanel.Chip chip) {
        return 17 + (chip.figure().isEmpty() ? 0 : font.width(chip.figure()) + 2);
    }

    /**
     * One stage of a job on the Jobs band (#2669): its icon, dimmed once done or while waiting; a gilt bar under a
     * running one; a red frame and an alert on a stopped one; then its time left. Returns its width.
     */
    public static int stage(GuiGraphics g, Font font, int x, int y, MachinePanel.Chip chip) {
        g.renderItem(chip.icon(), x, y + 1);
        switch (chip.status()) {
            case DONE -> g.fill(x, y + 1, x + 16, y + 17, 0xA0000000 | Dusk.PANEL);
            case WAITING -> g.fill(x, y + 1, x + 16, y + 17, 0x60000000 | Dusk.PANEL);
            case RUNNING -> g.fill(x, y + 16, x + 16, y + 18, DuskArt.opaque(Dusk.GILT));
            case STOPPED -> {
                DuskArt.box(g, x - 1, y, 18, 18, DuskArt.opaque(Dusk.HEALTH));
                DuskArt.bitmap(g, x + 10, y + 1, ALERT.rows(), 5, 5, DuskArt.opaque(Dusk.GILT_HI));
            }
        }
        if (!chip.figure().isEmpty()) {
            int colour = chip.status() == com.cybersicilian.exile.rules.ProcessJob.Status.RUNNING ? Dusk.TEXT : Dusk.MUTED;
            g.drawString(font, chip.figure(), x + 18, y + 5, DuskArt.opaque(colour), false);
        }
        return stageWidth(font, chip);
    }

    /** {@code n} gilt diamonds in a row from (x, cy): a core grade. Returns the width. */
    public static int grade(GuiGraphics g, int x, int cy, int n) {
        for (int i = 0; i < n; i++) DuskArt.diamond(g, x + 3 + i * 7, cy, 2, DuskArt.opaque(Dusk.GILT));
        return n * 7;
    }

    /** The Record: one bar per minute, oldest at the left, scaled to the busiest minute. */
    public static void spark(GuiGraphics g, int x, int y, int h, List<Integer> counts) {
        int max = 1;
        for (int c : counts) max = Math.max(max, c);
        g.fill(x - 1, y + h, x + counts.size() * 4, y + h + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
        for (int i = 0; i < counts.size(); i++) {
            int bar = Math.round(h * counts.get(i) / (float) max);
            if (bar == 0 && counts.get(i) > 0) bar = 1;
            boolean now = i == counts.size() - 1;
            g.fill(x + i * 4, y + h - bar, x + i * 4 + 3, y + h, DuskArt.opaque(now ? Dusk.GILT_HI : Dusk.GILT));
        }
    }

    static void caret(GuiGraphics g, int cx, int cy, boolean down, int ink) {
        for (int d = -2; d <= 2; d++) {
            int y = cy + (down ? 1 : -1) * (1 - Math.abs(d));
            g.fill(cx + d, y, cx + d + 1, y + 1, ink);
        }
    }

    static void tab(GuiGraphics g, Font font, int x, int y, int width, MachinePage page, MachinePanel panel,
                    boolean selected, boolean lit) {
        int metal = MachinePlate.material(panel.era()).accent();
        int ink = DuskArt.opaque(selected ? metal : lit ? Dusk.GILT_HI : Dusk.TEXT);
        int centre = x + width / 2;
        if (lit) g.fill(x, y, x + width, y + 16, DuskArt.opaque(Dusk.BUTTON));
        g.fill(x, y + 16, x + width, y + 17, DuskArt.opaque(selected ? metal : Dusk.SLOT_EDGE));
        if (selected) DuskArt.diamond(g, centre, y + 16, 2, ink);
        String count = page.count(panel);
        int cw = count.isEmpty() ? 0 : font.width(count) + 6;
        if (font.width(page.label()) + cw > width - 16) cw = 0;
        var text = MachineRows.fit(font, page.label(), width - 16 - cw);
        int start = centre - (font.width(text) + 10 + cw) / 2;
        DuskArt.bitmap(g, start, y + 6, page.mark.rows(), 5, 5, ink);
        g.drawString(font, text, start + 10, y + 4, ink, false);
        if (cw > 0) g.drawString(font, count, start + 16 + font.width(text), y + 4, DuskArt.opaque(Dusk.HEADING), false);
    }

    static void arrow(GuiGraphics g, int x, int y) {
        int ink = DuskArt.opaque(Dusk.GILT);
        g.fill(x + 1, y + 8, x + 10, y + 10, ink);
        for (int d = 0; d < 4; d++) g.fill(x + 7 + d, y + 5 + d, x + 8 + d, y + 13 - d, ink);
    }

    static void twoLines(GuiGraphics g, Font font, Component text, int x, int y, int room, int ink) {
        if (font.width(text) <= room) {
            g.drawString(font, text, x, y + 5, ink, false);
            return;
        }
        String plain = text.getString();
        String line = font.plainSubstrByWidth(plain, room);
        int space = line.lastIndexOf(' ');
        int end = space > line.length() / 2 ? space : line.length();
        g.drawString(font, plain.substring(0, end), x, y, ink, false);
        g.drawString(font, MachineRows.fit(font, Component.literal(plain.substring(end).stripLeading()), room), x, y + 9, ink, false);
    }
}
