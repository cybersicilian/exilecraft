package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A conversation, low on the screen over the hotbar: the speaker's portrait with the name under it, what is said, and
 * the answers under a rule, numbered as the keys that give them. Drawn on a screen that leaves the world in view.
 */
public final class TalkBox {
    /** An answer: its words, and items to show after them. */
    public record Answer(Component words, List<ItemStack> icons) {
        public Answer(Component words) { this(words, List.of()); }
    }

    private static final int WIDTH = 328, WIDE = 410, ONE_COLUMN = 7, GUTTER = 8, PAD = 11, ROW = 11, ANSWER = 12, BOTTOM = 48;
    private static final int PORTRAIT_W = 60, PORTRAIT_H = 66, PORTRAIT_GAP = 10, HEAD_SCALE = 62, MARK_W = 10, ICON = 10;
    private static final String ELLIPSIS = "\u2026";

    private final Font font;
    private final List<Answer> answers;
    private final List<FormattedCharSequence> lines, nameRows;
    @Nullable private final LivingEntity speaker;
    private final int x, w, h, textX, textW, columns, columnW, perColumn, screenH;
    private int y, answersY;
    private final List<FormattedCharSequence> labels;

    /** @param line what is said, or empty for a speaker who waits for you to begin */
    public TalkBox(Font font, int screenW, int screenH, @Nullable Entity speaker, Component name, Component line, List<Answer> answers) {
        this.font = font;
        this.screenH = screenH;
        this.answers = List.copyOf(answers);
        this.speaker = speaker instanceof LivingEntity l ? l : null;
        columns = answers.size() > ONE_COLUMN && screenW >= WIDE + 12 ? 2 : 1;
        perColumn = (answers.size() + columns - 1) / columns;
        w = Math.min(columns == 2 ? WIDE : WIDTH, screenW - 12);
        x = (screenW - w) / 2;
        textX = x + PAD + (this.speaker == null ? 0 : PORTRAIT_W + PORTRAIT_GAP);
        textW = x + w - PAD - textX;
        columnW = columns == 2 ? (textW - GUTTER) / 2 : textW;
        nameRows = font.split(name, this.speaker == null ? textW : PORTRAIT_W + 4);
        lines = line.getString().isEmpty() ? List.of() : font.split(line, textW);
        int said = (this.speaker == null ? nameRows.size() * ROW + 2 : 0) + (lines.isEmpty() ? 0 : lines.size() * ROW + 7);
        int text = said + perColumn * ANSWER;
        int portrait = this.speaker == null ? 0 : PORTRAIT_H + 4 + nameRows.size() * 10;
        h = Math.max(text, portrait) + 2 * PAD;
        y = Math.max(4, screenH - BOTTOM - h);
        answersY = y + PAD + said;
        labels = answers.stream().map(this::fitted).toList();
    }

    /** The answer under the pointer, or -1. */
    public int at(double mx, double my) {
        if (mx < textX - 3 || mx > textX + textW + 3 || my < answersY - 2) return -1;
        int i = Mth.floor((my - answersY + 2) / ANSWER);
        if (i >= perColumn) return -1;
        if (columns == 2) i += mx >= textX + columnW + GUTTER / 2.0 ? perColumn : 0;
        return i < answers.size() ? i : -1;
    }

    /** Scroll only on a short screen. Keep pointer hit-testing in the same coordinates as the visible labels. */
    public boolean scroll(int delta) {
        if (h + 8 <= screenH) return false;
        int next = Mth.clamp(y + delta, screenH - h - 4, 4);
        answersY += next - y;
        y = next;
        return true;
    }

    public int navigate(int focus, int vertical, int horizontal) {
        int next = TalkFocus.move(focus, answers.size(), perColumn, vertical, horizontal);
        int top = answersY + next % perColumn * ANSWER - 2;
        if (top < PAD) scroll(PAD - top);
        else if (top + ANSWER > screenH - PAD) scroll(screenH - PAD - top - ANSWER);
        return next;
    }

    public int focusY(int i) { return answersY + i % perColumn * ANSWER; }
    public int focusX(int i) { return textX + i / perColumn * (columnW + GUTTER); }

    public void draw(GuiGraphics g, int mx, int my, int focus) {
        DuskArt.panel(g, x, y, w, h, 238);
        int ty = y + PAD;
        if (speaker != null) {
            portrait(g, mx, my);
            int ny = y + PAD + PORTRAIT_H + 5;
            for (FormattedCharSequence row : nameRows) {
                g.drawString(font, row, x + PAD + (PORTRAIT_W - font.width(row)) / 2, ny, DuskArt.opaque(Dusk.HEADING), true);
                ny += 10;
            }
        } else {
            for (FormattedCharSequence row : nameRows) {
                g.drawString(font, row, textX, ty, DuskArt.opaque(Dusk.HEADING), true);
                ty += ROW;
            }
            ty += 2;
        }
        for (FormattedCharSequence row : lines) {
            g.drawString(font, row, textX, ty, DuskArt.opaque(Dusk.TEXT), true);
            ty += ROW;
        }
        if (!lines.isEmpty()) g.fill(textX, ty + 1, textX + textW, ty + 2, DuskArt.opaque(Dusk.LINE));
        int over = focus >= 0 ? focus : at(mx, my);
        for (int i = 0; i < answers.size(); i++) answer(g, i, i == over);
    }

    private void answer(GuiGraphics g, int i, boolean over) {
        Answer a = answers.get(i);
        int left = textX + i / perColumn * (columnW + GUTTER);
        int ay = answersY + i % perColumn * ANSWER, ax = left + MARK_W;
        if (over) {
            g.fill(left - 2, ay - 2, left + columnW + 2, ay + ANSWER - 2, DuskArt.argb(Dusk.BUTTON_LIT, 170));
            DuskArt.diamond(g, left + 3, ay + 3, 2, DuskArt.opaque(Dusk.GILT_HI));
        }
        String key = i < 9 ? String.valueOf(i + 1) : "";
        FormattedCharSequence words = labels.get(i);
        g.drawString(font, words, ax, ay, DuskArt.opaque(over ? Dusk.GILT_HI : Dusk.TEXT), true);
        int ix = ax + font.width(words) + 3;
        for (ItemStack icon : a.icons()) {
            g.pose().pushPose();
            g.pose().translate(ix, ay - 1, 0);
            g.pose().scale(0.625f, 0.625f, 1f);
            g.renderItem(icon, 0, 0);
            g.renderItemDecorations(font, icon, 0, 0);
            g.pose().popPose();
            ix += ICON;
        }
        g.drawString(font, key, left + columnW - font.width(key), ay, DuskArt.opaque(over ? Dusk.GILT_HI : Dusk.MUTED), true);
    }

    /** The room an answer's words have: its column, less the mark, the key and its fee's icons after the words. */
    private int room(Answer a) {
        return columnW - MARK_W - 12 - (a.icons().isEmpty() ? 0 : 3 + a.icons().size() * ICON);
    }

    /** Whether an answer's words are too long for their row and are drawn cut, with an ellipsis. */
    private boolean clipped(Answer a) {
        return font.width(a.words()) > room(a);
    }

    /** An answer's words as drawn: whole, or cut at the last word that fits and ended with an ellipsis. */
    private FormattedCharSequence fitted(Answer a) {
        if (!clipped(a)) return a.words().getVisualOrderText();
        String full = a.words().getString();
        String cut = font.plainSubstrByWidth(full, room(a) - font.width(ELLIPSIS));
        int space = cut.lastIndexOf(' ');
        if (space > cut.length() / 2) cut = cut.substring(0, space);
        return Component.literal(cut.stripTrailing() + ELLIPSIS).withStyle(a.words().getStyle()).getVisualOrderText();
    }

    /** The whole words of the answer under the pointer when its row cuts them, for a tooltip; else null. */
    @Nullable
    public Component clippedAt(int i) {
        return i >= 0 && clipped(answers.get(i)) ? answers.get(i).words() : null;
    }

    /** Head and shoulders, turned to the pointer. */
    private void portrait(GuiGraphics g, int mx, int my) {
        int px = x + PAD, py = y + PAD;
        g.fillGradient(px, py, px + PORTRAIT_W, py + PORTRAIT_H, 0xFF241A11, DuskArt.opaque(Dusk.SLOT));
        float tall = speaker.getBbHeight(), eye = speaker.getEyeHeight();
        int scale = Math.round(HEAD_SCALE * Mth.clamp(1.9f / tall, 0.35f, 1.6f));
        float look = (float) Math.atan((px + PORTRAIT_W / 2f - mx) / 160f), nod = (float) Math.atan((py + PORTRAIT_H / 2f - my) / 160f);
        InventoryScreen.renderEntityInInventoryFollowsAngle(g, px + 1, py + 1, px + PORTRAIT_W - 1, py + PORTRAIT_H - 1, scale,
                (eye - tall / 2 - 0.08f) / speaker.getScale(), look, nod, speaker);
        DuskArt.box(g, px, py, PORTRAIT_W, PORTRAIT_H, DuskArt.opaque(Dusk.LINE));
    }
}
