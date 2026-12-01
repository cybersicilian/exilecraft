package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;

import com.cybersicilian.exile.rules.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The Ledger's pen: how its pages write text, headers and bars, and draw a perk's icon. Shared by its page classes. */
final class LedgerInk {
    private LedgerInk() {}

    static boolean has(ResourceLocation sprite) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(sprite).contents().name()
                .equals(MissingTextureAtlasSprite.getLocation());
    }

    static void text(GuiGraphics g, Font font, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    static void right(GuiGraphics g, Font font, String s, int xRight, int y, int colour) {
        g.drawString(font, s, xRight - font.width(s), y, colour, false);
    }

    /** Writes {@code c} wrapped to {@code w}; returns the y under it. */
    static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int w, int colour) {
        for (FormattedCharSequence line : font.split(c, w)) {
            g.drawString(font, line, x, y, colour, false);
            y += font.lineHeight;
        }
        return y;
    }

    static void header(GuiGraphics g, Font font, Component c, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, c, 0, 0, INK, false);
        g.pose().popPose();
        g.fill(x, y + 13, x + pageW() - 6, y + 14, PAPER_EDGE);
    }

    static void bar(GuiGraphics g, int x, int y, int w, int h, float f, int colour) {
        g.fill(x, y, x + w, y + h, PAPER_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PAPER_SHADE);
        int fill = Math.round((w - 2) * Math.max(0, Math.min(1, f)));
        if (fill > 0) g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, colour);
    }

    /**
     * A perk's or feat's 16x16 icon: its drawn sprite {@code exile_core:perk/<id, dots as slashes>} when one exists,
     * else its stand-in item from the perk icons table, else the skill's stand-in, else a book.
     */
    static void icon(GuiGraphics g, String id, String item, Skill skill, int x, int y) {
        ResourceLocation sprite = ResourceLocation.fromNamespaceAndPath("exile_core", "perk/" + id.replace('.', '/'));
        if (has(sprite)) {
            g.blitSprite(sprite, x, y, 16, 16);
            return;
        }
        ResourceLocation rl = item.isEmpty() ? null : ResourceLocation.tryParse(item);
        Item it = rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
        if (it == Items.AIR && skill != null) it = LedgerHud.ICONS.getOrDefault(skill, Items.AIR);
        g.renderItem(new ItemStack(it == Items.AIR ? Items.WRITABLE_BOOK : it), x, y);
    }
}
