package com.cybersicilian.exile_core.shop.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * A tooltip line that ends in coins drawn as icons: "Price: [gold] 1 [silver] 50". The label is ordinary text in a
 * colour; the amount is every coin unit it holds. Registered in {@link ShopClient#initMod}.
 */
public record CoinLine(Component label, long copper, int color) implements TooltipComponent {
    /** Draws a {@link CoinLine}. */
    record Client(CoinLine line) implements ClientTooltipComponent {
        List<ShopDraw.Piece> pieces() {
            List<ShopDraw.Piece> ps = new ArrayList<>();
            ps.add(ShopDraw.Piece.text(line.label.getString(), line.color));
            ps.add(ShopDraw.Piece.gap(2));
            ps.addAll(ShopDraw.coins(line.copper, 4));
            return ps;
        }

        @Override
        public int getHeight() { return 10; }

        @Override
        public int getWidth(Font font) { return ShopDraw.width(font, pieces()); }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            ShopDraw.draw(g, font, pieces(), x, y);
        }
    }
}
