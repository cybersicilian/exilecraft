package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Haggling;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Drawing for the shop window: dusk panels and slots, and prices as coin icons with counts (Ian: icons,
 * not letters), the same coins the purse shows.
 */
final class ShopDraw {
    static final int SLOT = DuskArt.opaque(Dusk.SLOT), SLOT_DARK = DuskArt.opaque(Dusk.SLOT_EDGE);
    static final int HOVER = DuskArt.opaque(Dusk.BUTTON_LIT), WANTED = 0xFF3E5A2C, SOLD_OUT = 0xFF3A1F1C;
    static final int TEXT = DuskArt.opaque(Dusk.TEXT), COUNT = 0xFFFFFFFF;

    private ShopDraw() {}

    /** The window: the pack's dusk panel. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) { DuskArt.panel(g, x, y, w, h, 255); }

    /** A flat slot: one edge line, {@code fill} inside. */
    static void slot(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, SLOT_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    /** Every nonzero denomination, in the same order on tiles, counter and tooltip. */
    static List<Piece> coins(long copper) {
        List<Piece> out = new ArrayList<>();
        long[] n = units(copper);
        int shown = 0;
        for (int i = 0; i < 4; i++) {
            if (n[i] == 0 && !(i == 3 && shown == 0)) continue;
            if (shown > 0) out.add(Piece.gap(2));
            ItemStack coin = Purse.coin(Purse.Kind.values()[3 - i], 1);
            if (!coin.isEmpty()) out.add(Piece.small(coin));
            out.add(Piece.text(Long.toString(n[i]), COUNT));
            shown++;
        }
        return out;
    }

    /** A tooltip line that ends in coins drawn as icons: "Price: [gold] 1 [silver] 50", every coin unit it holds. */
    static IconLine coinLine(Component label, long copper, int color) {
        List<Piece> ps = new ArrayList<>();
        ps.add(Piece.text(label, color));
        ps.add(Piece.gap(2));
        ps.addAll(coins(copper));
        return new IconLine(ps);
    }

    /** Draws pieces centred on {@code cx}, shrunk to fit {@code maxW} when they're too wide. */
    static void pieces(GuiGraphics g, Font f, List<Piece> ps, int cx, int y, int maxW) {
        if (ps.isEmpty()) return;
        int w = IconLine.width(f, ps);
        float scale = Math.min(1F, maxW / (float) w);
        g.pose().pushPose();
        g.pose().translate(cx - w * scale / 2F, y + (1 - scale) * 4F, 0);
        g.pose().scale(scale, scale, 1F);
        IconLine.draw(g, f, ps, 0, 0);
        g.pose().popPose();
    }

    /** Top corner of the tile. The full answer and percentage remain on its tooltip. */
    private static final int[] DEAL = {0, 16, 8, 5, 2};
    private static final int[] COUNTER = {2, 31, 10, 31, 8};
    private static final int[] REFUSED = {17, 10, 4, 10, 17};
    private static final int[] OFFENDED = {4, 4, 4, 0, 4};

    static void haggle(GuiGraphics g, int x, int y, int index, Haggling.Terms terms, Haggling.Answered last) {
        if (Haggling.discount(terms.at(index)) > 0) {
            badge(g, x, y, DEAL, 0xFFB7EE94);
        } else if (last != null && last.offer() == index) {
            switch (last.said()) {
                case TAKEN -> badge(g, x, y, DEAL, 0xFFB7EE94);
                case COUNTERED -> badge(g, x, y, COUNTER, 0xFFFFD75E);
                case REFUSED -> badge(g, x, y, REFUSED, 0xFFFFAB92);
                case OFFENDED -> badge(g, x, y, OFFENDED, 0xFFFF735B);
            }
        }
    }

    private static void badge(GuiGraphics g, int x, int y, int[] shape, int color) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        g.fill(x - 1, y - 1, x + 6, y + 6, 0xFF231B17);
        DuskArt.bitmap(g, x, y, shape, 5, 5, color);
        g.pose().popPose();
    }

    /** An open hand, palm out, five wide and six high: the owner's mark on stolen goods. */
    private static final String[] HAND = {".#.#.", "####.", "#####", "####.", ".###.", ".###."};
    private static final int HAND_RED = 0xFFD8342C, HAND_EDGE = 0xFF2A0C0A;

    /** The red hand at (x, y), its top-left, drawn over items (a slot's corner): goods that bear an owner's mark. */
    static void redHand(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        for (int r = 0; r < HAND.length; r++) {
            for (int c = 0; c < HAND[r].length(); c++) {
                if (HAND[r].charAt(c) == '#') g.fill(x + c - 1, y + r - 1, x + c + 2, y + r + 2, HAND_EDGE);
            }
        }
        for (int r = 0; r < HAND.length; r++) {
            for (int c = 0; c < HAND[r].length(); c++) {
                if (HAND[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, HAND_RED);
            }
        }
        g.pose().popPose();
    }

    private static long[] units(long copper) {
        Coins.Purse p = Coins.split(copper);
        return new long[] {p.diamond(), p.sapphire(), p.topaz(), p.garnet()};
    }
}
