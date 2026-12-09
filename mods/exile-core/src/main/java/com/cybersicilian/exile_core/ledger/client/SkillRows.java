package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The skills you are training, at the right edge (Ian, 2026-12-02: "clearer skill xp indicators"; docs/feedback.md):
 * each its icon, name and level, a bar to its next level, and the XP gained since the row came up. Up to {@link #MOST}
 * at once; a row goes when its skill goes quiet.
 */
public final class SkillRows {
    static final int MOST = 3;
    private static final long SHOW_MS = 4000, LEVEL_MS = 6000, FADE_MS = 600;
    private static final int W = 112, ROW_H = 24, ICON = 16, EDGE = 4;

    private static final class Row {
        final Skill skill;
        long amount, until;
        int level;
        float fraction, shown;
        boolean levelled, held;
        /** The row's words and their widths, set out again only when a gain changes them (#1880). */
        String name, levelText, gainedText;
        int levelW, gainedW, laidW = -1;

        Row(Skill skill) { this.skill = skill; }

        void lay(Font font, int left, int right) {
            if (laidW == right - left) return;
            levelText = Integer.toString(level);
            gainedText = "+" + amount;
            levelW = font.width(levelText);
            gainedW = font.width(gainedText);
            name = font.plainSubstrByWidth(SkillPages.skillName(skill).getString(), right - levelW - 4 - left);
            laidW = right - left;
        }
    }

    private static final List<Row> ROWS = new ArrayList<>();
    private static long lastFrame;

    private SkillRows() {}

    static void gain(Ledger.Gain g) {
        long now = System.currentTimeMillis();
        ROWS.removeIf(r -> r.until <= now);
        Row row = ROWS.stream().filter(r -> r.skill == g.skillOf()).findFirst().orElse(null);
        if (row == null) {
            if (ROWS.size() >= MOST) ROWS.remove(ROWS.stream().min(Comparator.comparingLong(r -> r.until)).orElseThrow());
            ROWS.add(row = new Row(g.skillOf()));
            row.shown = g.leveled() ? 0f : g.fraction();
        } else if (g.leveled()) row.shown = 0f;
        row.amount += g.amount();
        row.level = g.level();
        row.fraction = g.fraction();
        row.levelled |= g.leveled();
        row.held = g.held();
        row.laidW = -1;
        row.until = now + (row.levelled ? LEVEL_MS : SHOW_MS);
    }

    /** Called by the crown, so they hide with it. */
    public static void render(GuiGraphics g, int w, int h, long now) {
        float dt = lastFrame == 0 ? 1f : Math.min(1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        Font font = Minecraft.getInstance().font;
        int x = w - EDGE - W, y = h / 2 - ROW_H;
        for (Row r : ROWS) {
            int a = Math.round(255 * Mth.clamp((r.until - now) / (float) FADE_MS, 0f, 1f));
            if (a <= 8) continue;
            r.shown += (r.fraction - r.shown) * Math.min(1f, dt * 6f);
            row(g, font, r, x, y, a);
            y += ROW_H;
        }
    }

    private static void row(GuiGraphics g, Font font, Row r, int x, int y, int a) {
        g.fill(x, y, x + W, y + ROW_H - 2, DuskArt.argb(Dusk.PANEL, a * 170 / 255));
        g.fill(x, y, x + 1, y + ROW_H - 2, DuskArt.argb(r.levelled ? Dusk.GILT_HI : Dusk.LINE, a));
        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, a / 255f);
        LedgerHud.skillIcon(g, r.skill, x + 4, y + 3, ICON);
        g.setColor(1f, 1f, 1f, 1f);
        int left = x + ICON + 8, right = x + W - 4;
        r.lay(font, left, right);
        int levelX = right - r.levelW, gainedX = right - r.gainedW;
        g.drawString(font, r.name, left, y + 3, DuskArt.argb(Dusk.TEXT, a), true);
        g.drawString(font, r.levelText, levelX, y + 3, DuskArt.argb(r.levelled ? Dusk.GILT_HI : Dusk.HEADING, a), true);
        g.drawString(font, r.gainedText, gainedX, y + 12, DuskArt.argb(r.held ? Dusk.MUTED : Dusk.GILT_HI, a), true);   // held: in the band's cache
        int barW = gainedX - 4 - left;
        g.fill(left - 1, y + 14, left + barW + 1, y + 19, DuskArt.argb(Dusk.EDGE, a * 190 / 255));
        g.fill(left, y + 15, left + Math.round(barW * Mth.clamp(r.shown, 0f, 1f)), y + 18,
                DuskArt.argb(r.levelled ? Dusk.GILT_HI : Dusk.GILT, a));
    }
}
