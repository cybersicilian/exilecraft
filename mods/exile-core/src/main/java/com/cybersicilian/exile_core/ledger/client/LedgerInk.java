package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Skill;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The Ledger's pen: how its pages write text, headers and bars, and draw a perk's icon. Shared by its page classes. */
public final class LedgerInk {
    private LedgerInk() {}

    public static boolean has(ResourceLocation sprite) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(sprite).contents().name()
                .equals(MissingTextureAtlasSprite.getLocation());
    }

    public static void text(GuiGraphics g, Font font, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    public static void right(GuiGraphics g, Font font, String s, int xRight, int y, int colour) {
        g.drawString(font, s, xRight - font.width(s), y, colour, false);
    }

    /** Writes {@code c} wrapped to {@code w}; returns the y under it. */
    public static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int w, int colour) {
        for (FormattedCharSequence line : font.split(c, w)) {
            g.drawString(font, line, x, y, colour, false);
            y += font.lineHeight;
        }
        return y;
    }

    /** A heading in the pen's larger hand, its first letter in red, over a pen stroke across the column. */
    public static void header(GuiGraphics g, Font font, Component c, int x, int y) { header(g, font, c, x, y, 0); }

    /** A skill's name as a heading, its icon before it. */
    static void header(GuiGraphics g, Font font, Skill skill, Component c, int x, int y) {
        skill(g, skill, x, y - 5);
        header(g, font, c, x, y, 20);
    }

    private static void header(GuiGraphics g, Font font, Component c, int x, int y, int indent) {
        String words = c.getString();
        int first = words.isEmpty() ? 0 : Character.charCount(words.codePointAt(0));
        String initial = words.substring(0, first);
        g.pose().pushPose();
        g.pose().translate(x + indent, y, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, initial, 0, 0, RED_INK, false);
        g.drawString(font, words.substring(first), font.width(initial), 0, INK, false);
        g.pose().popPose();
        g.blitSprite(LedgerScreen.sprite("flourish"), x, y + 12, pageW() - 6, 5);
    }

    /** A bar drawn with the pen: an inked outline with open corners, its fill hatched. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float f, int colour) {
        outline(g, x, y, w, h, FADED);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PAPER_SHADE);
        int fill = Math.round((w - 2) * Math.max(0, Math.min(1, f)));
        if (fill <= 0) return;
        hatched(g, x + 1, y + 1, fill, h - 2, colour);
    }

    /** A box drawn with the pen: four strokes that leave its corners open. */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x + 1, y, x + w - 1, y + 1, colour);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, colour);
        g.fill(x, y + 1, x + 1, y + h - 1, colour);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, colour);
    }

    /** An area filled in with the pen: the colour laid down and hatched over, as a bar's fill is. */
    public static void hatched(GuiGraphics g, int x, int y, int w, int h, int colour) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, colour);
        if (h < 3 || w < 2) return;
        RenderSystem.enableBlend();
        g.blitSprite(LedgerScreen.sprite("hatch"), x, y, w, h);
    }

    /** The faint blue rule under each line of a diary's paper, and its red margin rule. */
    static final int RULE = 0x2A3A5A8A, MARGIN_RULE = 0x50A03A2A;

    /**
     * Ruled paper down a column {@code w} wide: a faint rule under each of {@code rows} lines {@code line} apart, and the
     * red margin rule {@code margin} in, where a line's mark is drawn. The Diary's, History's and Places' paper.
     */
    static void ruled(GuiGraphics g, int x, int y0, int w, int rows, int line, int margin) {
        for (int i = 1; i <= rows; i++) g.fill(x, y0 + i * line - 1, x + w, y0 + i * line, RULE);
        g.fill(x + margin - 4, y0 - 4, x + margin - 3, y0 + rows * line + 4, MARGIN_RULE);
    }

    /** A heading on ruled paper: red ink, underlined with a pen stroke on the rule beneath it. */
    static void dated(GuiGraphics g, Font font, FormattedCharSequence c, int x, int y, int line) {
        g.drawString(font, c, x, y + 1, RED_INK, false);
        g.fill(x, y + line - 1, x + font.width(c), y + line, 0x998A2A1A);
    }

    /**
     * A small mark drawn with the pen from rows of {@code #} and {@code .}, centred on ({@code cx}, {@code cy}): a map's
     * glyph, a margin's mark.
     */
    static void glyph(GuiGraphics g, String[] rows, int cx, int cy, int colour) {
        int x0 = cx - rows[0].length() / 2, y0 = cy - rows.length / 2;
        for (int r = 0; r < rows.length; r++) {
            for (int i = 0; i < rows[r].length(); i++) {
                if (rows[r].charAt(i) == '#') g.fill(x0 + i, y0 + r, x0 + i + 1, y0 + r + 1, colour);
            }
        }
    }

    /** An item drawn half size, a margin's mark (8 px). */
    public static void smallItem(GuiGraphics g, ItemStack item, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderItem(item, 0, 0);
        g.pose().popPose();
    }

    /** A slip of paper pasted to the page, {@code on} when it is the chosen one. */
    public static void slip(GuiGraphics g, int x, int y, int w, int h, boolean on) {
        g.blitSprite(LedgerScreen.sprite(on ? "note_on" : "note"), x, y, w, h);
    }

    /** An attribute's 16x16 icon ({@code ledger/attribute/<id>}, drawn by tools/textures/stat_icons.py). */
    static void attribute(GuiGraphics g, Attribute a, int x, int y) {
        g.blitSprite(ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/attribute/" + a.id()), x, y, 16, 16);
    }

    /** What an attribute gives, each figure beside its stat's icon, on a 16 px row; a stat it never gives is left out. */
    static void gains(GuiGraphics g, Font font, Attribute a, int health, int stamina, int carry, int mana, int x, int y, int colour) {
        if (a.limbHealth > 0) x = gain(g, font, "health", health, x, y, colour);
        if (a.stamina > 0) x = gain(g, font, "stamina", stamina, x, y, colour);
        if (a.carry > 0) x = gain(g, font, "carry", carry, x, y, colour);
        if (a.mana > 0) gain(g, font, "mana", mana, x, y, colour);
    }

    /** One figure and its stat's icon (health is vanilla's heart); returns the x after them. */
    private static int gain(GuiGraphics g, Font font, String stat, int n, int x, int y, int colour) {
        String figure = "+" + n;
        g.drawString(font, figure, x, y + 4, colour, false);
        x += font.width(figure) + 1;
        if (stat.equals("health")) {
            g.blitSprite(ResourceLocation.withDefaultNamespace("hud/heart/container"), x + 2, y + 3, 9, 9);
            g.blitSprite(ResourceLocation.withDefaultNamespace("hud/heart/full"), x + 2, y + 3, 9, 9);
        } else {
            g.blitSprite(ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/stat/" + stat), x, y, 16, 16);
        }
        return x + 18;
    }

    // ---- The 16x16 icons of skills and what they give, each its own (tools/skills/skill_icons.py) ----------------

    public static void skill(GuiGraphics g, Skill skill, int x, int y) { icon(g, "ledger/skill/" + skill.id(), x, y); }

    /** A perk ({@code <skill>.<node>}) or a boon. */
    public static void perk(GuiGraphics g, String id, int x, int y) { icon(g, "perk/" + id.replace('.', '/'), x, y); }

    /**
     * A perk not found yet: its icon's shape in flat dark ink, none of its colours. One still without its own sprite
     * shows its skill's shape instead.
     */
    static void silhouette(GuiGraphics g, String id, int x, int y) {
        String path = "perk/" + id.replace('.', '/');
        if (!has(ResourceLocation.fromNamespaceAndPath("exile_core", path))) path = "ledger/skill/" + id.substring(0, Math.max(0, id.indexOf('.')));
        RenderSystem.enableBlend();
        g.setColor(0.10f, 0.07f, 0.04f, 0.6f);
        icon(g, path, x, y);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** An item not reached yet: its shape in the same flat dark ink as a locked perk. */
    static void silhouette(GuiGraphics g, ItemStack item, int x, int y) {
        g.setColor(0.12f, 0.09f, 0.06f, 1f);
        g.renderFakeItem(item, x, y);
        g.setColor(1f, 1f, 1f, 1f);
    }

    static void unlock(GuiGraphics g, Skill skill, int level, int x, int y) { icon(g, "unlock/" + skill.id() + "/" + level, x, y); }

    /** A skill's bonus, by its stat ({@code <skill>.<stat>}). */
    static void bonus(GuiGraphics g, String stat, int x, int y) { icon(g, "bonus/" + stat.replaceFirst("\\.", "/"), x, y); }

    /** A trait of the character: its species' gift or price, a boon or a flaw. Drawn only once it has its sprite. */
    static void trait(GuiGraphics g, String path, int x, int y) {
        if (!path.isEmpty() && has(ResourceLocation.fromNamespaceAndPath("exile_core", path))) icon(g, path, x, y);
    }

    private static void icon(GuiGraphics g, String path, int x, int y) {
        g.blitSprite(ResourceLocation.fromNamespaceAndPath("exile_core", path), x, y, 16, 16);
    }
}
