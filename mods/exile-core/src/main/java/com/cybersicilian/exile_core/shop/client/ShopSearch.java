package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;

/**
 * The shop window's search line and filters (#1752): the Ledger's {@link ListSearch} in the dusk panel's colours, over
 * the grid while the stock scrolls. It finds offers by the good's name and keeps what you can trade now (afford, or
 * have the goods for) or what the shop buys; Ctrl/Cmd+F goes to the line and Escape empties it. The window hands over
 * its input and asks it for tooltips.
 */
final class ShopSearch {
    /** Height of the search row over the grid. */
    static final int H = 14;
    static final ListSearch.Ink DUSK = new ListSearch.Ink(ShopDraw.TEXT, 0xFF8C7A5E, 0xFFC9A45A, ShopDraw.SLOT_DARK, ShopDraw.SLOT);

    /** A spot the line or a filter answers: its click and its tooltip. */
    private record Box(int x, int y, int w, int h, @Nullable Runnable click, @Nullable List<Component> tip) {
        boolean holds(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final ListSearch<MerchantOffer> search;
    private final List<Box> boxes = new ArrayList<>();
    /** The offers the last draw kept; null until the first draw, which keeps them all. */
    @Nullable private Set<MerchantOffer> kept;

    /** {@code onChange}: the words or filters changed, so the grid scrolls back to the top. */
    ShopSearch(Runnable onChange) {
        search = new ListSearch<>(Component.translatable("exile_core.shop.search"), ShopSearch::words, 1) {
            @Override
            protected void changed() {
                super.changed();
                onChange.run();
            }
        };
        search.inked(DUSK);
    }

    /** Whether anything is typed or any filter is on. */
    boolean active() { return search.active(); }

    /** Whether the last draw kept {@code offer}. */
    boolean keeps(MerchantOffer offer) { return kept == null || kept.contains(offer); }

    /** Draws the line and filters across {@code w} at (x, y), sifting {@code offers}. */
    void draw(GuiGraphics g, Font font, int x, int y, int w, List<MerchantOffer> offers, Inventory inv, long budget) {
        boxes.clear();
        search.draw(g, font, x, y, w, offers, filters(inv, budget),
                (bx, by, bw, bh, click, tip) -> boxes.add(new Box(bx, by, bw, bh, click, tip)));
        Set<MerchantOffer> now = Collections.newSetFromMap(new IdentityHashMap<>());
        now.addAll(search.kept());
        kept = now;
    }

    /** The tooltip of the line or filter under the mouse; false when there is none. */
    boolean tooltip(GuiGraphics g, Font font, int mx, int my) {
        for (Box b : boxes) {
            if (b.tip() != null && b.holds(mx, my)) {
                g.renderComponentTooltip(font, b.tip(), mx, my);
                return true;
            }
        }
        return false;
    }

    /** A click: leaves the line, then focuses it, clears it or flips a filter when it lands on one. */
    boolean clicked(double mx, double my) {
        search.focus(false);
        for (Box b : List.copyOf(boxes)) {
            if (b.click() != null && b.holds(mx, my)) {
                b.click().run();
                return true;
            }
        }
        return false;
    }

    boolean keyPressed(int key, int scan, int modifiers) { return search.keyPressed(key, scan, modifiers); }

    boolean charTyped(char ch, int modifiers) { return search.charTyped(ch, modifiers); }

    /** Ready to trade (you can pay, or have the goods it wants), and what this shop buys. */
    private static List<ListSearch.Filter<MerchantOffer>> filters(Inventory inv, long budget) {
        ItemStack coin = Purse.coin(Purse.Kind.TOPAZ, 1);
        ItemLike purse = coin.isEmpty() ? Items.GOLD_NUGGET : coin.getItem();
        return List.of(
                new ListSearch.Filter<>("can", "ready", purse, Component.translatable("exile_core.shop.filter.ready"),
                        o -> !o.isOutOfStock() && ShopPrice.affordable(o, inv, budget)),
                new ListSearch.Filter<>("side", "buys", Items.CHEST, Component.translatable("exile_core.shop.filter.buys"),
                        ShopPrice::buysFromPlayer));
    }

    /** What an offer is found by: the good's name and the names of the goods it asks for. */
    private static String words(MerchantOffer o) {
        StringBuilder out = new StringBuilder(ShopPrice.shown(o).getHoverName().getString());
        for (ShopPrice.Good g : ShopPrice.goods(o)) out.append(' ').append(g.shown().getHoverName().getString());
        return out.toString();
    }
}
