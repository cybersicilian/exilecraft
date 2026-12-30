package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile_core.shop.StackSnapshot;
import com.cybersicilian.exile_core.shop.CounterTrade;
import com.cybersicilian.exile_core.shop.ShopCounter;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import com.cybersicilian.exile_core.skills.TradePerks;

/**
 * The counter strip of the shop window: a header ("Counter", the credit its goods are worth, Give, Sell and Return) over
 * nine slots, plus what the window learns from the server's quotes: slot tints (market goods gold, goods the
 * merchant buys green, counter goods nobody buys red, and stolen goods red with a red hand wherever they are) and the
 * slot tooltips that say what a stack sells for here, or why it won't sell.
 * The counter's slots themselves are ordinary menu slots, so clicks, drags and number keys work on them as on any
 * container.
 */
final class CounterView {
    /** Height of the strip: header row and slot row. */
    static final int H = 34, HEADER = 12;
    static final int GIVE_W = 26, SELL_W = 26, RETURN_W = 38, BUTTON_H = 11;
    static final int MARKET = 0xFFC9A848, BUYS = ShopDraw.WANTED, WONT = 0xFFA06060;
    static final int GOLD = 0xFFFFD75E, GREEN = 0xFF7EFC20;

    /** Give donates the counter's goods (#2508, #2514): regard, never coin; only where the merchant would buy them. */
    enum Button { NONE, GIVE, SELL, RETURN }

    private final MerchantMenu menu;
    private final StackSnapshot slots = new StackSnapshot();

    CounterView(MerchantMenu menu) {
        this.menu = menu;
    }

    CounterTrade.Quotes quotes() {
        return CounterTrade.ClientQuotes.get(menu.containerId);
    }

    /** Asks the server for fresh quotes whenever the inventory or the counter changes. */
    void tick() {
        int size = Math.clamp(menu.slots.size() - CounterTrade.FIRST_QUOTED, 0, CounterTrade.QUOTED);
        if (slots.changed(size, i -> menu.slots.get(CounterTrade.FIRST_QUOTED + i).getItem())) {
            PacketDistributor.sendToServer(new CounterTrade.Ask());
        }
    }

    boolean empty() {
        for (int i = 0; i < ShopCounter.SIZE; i++) if (menu.slots.get(ShopCounter.FIRST + i).hasItem()) return false;
        return true;
    }

    /** What the goods on the counter are worth to this merchant. */
    long credit() {
        CounterTrade.Quotes q = quotes();
        long c = 0;
        for (int i = 0; i < ShopCounter.SIZE; i++) {
            int slot = ShopCounter.FIRST + i;
            if (menu.slots.get(slot).hasItem()) c += q.copperAt(slot);
        }
        return c;
    }

    long barterBudget(long price) {
        long credit = credit();
        if (credit == 0 || !com.cybersicilian.exile_core.skills.FightSync.clientHas(TradePerks.BARTER)) return credit;
        for (int i = 0; i < ShopCounter.SIZE; i++) {
            if (com.cybersicilian.exile_core.purse.Purse.value(menu.getSlot(ShopCounter.FIRST + i).getItem()) > 0) return credit;
        }
        long offered = TradePerks.inKind(credit);
        return price == 0 ? offered : credit + TradePerks.cover(price, credit, offered);
    }

    /** A quoted slot's background: gold for a market good, green for goods sold here, red for stolen goods and junk. */
    int tint(Slot s) {
        if (!s.hasItem()) return ShopDraw.SLOT;
        byte k = quotes().kindAt(s.index);
        if (k == CounterTrade.MARKET) return MARKET;
        if (k == CounterTrade.BUYS) return BUYS;
        return k == CounterTrade.MARKED || ShopCounter.isCounter(s.index) ? WONT : ShopDraw.SLOT;
    }

    /** The red hand on each slot whose goods this merchant turns away for their owner's mark; drawn over the items. */
    void marks(GuiGraphics g, int first, int end) {
        CounterTrade.Quotes q = quotes();
        for (int i = first; i < end && i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (s.hasItem() && q.kindAt(i) == CounterTrade.MARKED) ShopDraw.redHand(g, s.x + 11, s.y - 1);
        }
    }

    /** The header row at (x, y): label and credit on the left, the two buttons on the right. */
    void drawHeader(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        Component name = Component.translatable("exile_core.shop.counter");
        long credit = credit();
        if (credit > 0) {
            int room = giveX(x, w) - x - 2;
            ShopDraw.pieces(g, font, ShopDraw.coins(credit), x + room / 2, y + 2, room);
        } else {
            g.drawString(font, name, x, y + 2, ShopDraw.TEXT, false);
        }
        boolean live = !empty();
        Button over = buttonAt(mouseX, mouseY, x, y, w);
        button(g, font, Component.translatable("exile_core.shop.give"), giveX(x, w), y, GIVE_W, live && credit > 0, over == Button.GIVE);
        button(g, font, Component.translatable("exile_core.shop.sell"), sellX(x, w), y, SELL_W, live && credit > 0, over == Button.SELL);
        button(g, font, Component.translatable("exile_core.shop.return"), returnX(x, w), y, RETURN_W, live, over == Button.RETURN);
    }

    private static void button(GuiGraphics g, Font font, Component text, int x, int y, int w, boolean live, boolean hover) {
        ShopDraw.slot(g, x, y, w, BUTTON_H, !live ? ShopDraw.SLOT : hover ? ShopDraw.HOVER : 0xFF2A2118);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + 2, live ? ShopDraw.TEXT : 0xFF6B5C44, false);
    }

    static int returnX(int x, int w) { return x + w - RETURN_W; }

    static int sellX(int x, int w) { return returnX(x, w) - 2 - SELL_W; }

    static int giveX(int x, int w) { return sellX(x, w) - 2 - GIVE_W; }

    Button buttonAt(double mx, double my, int x, int y, int w) {
        if (my < y || my >= y + BUTTON_H) return Button.NONE;
        if (mx >= giveX(x, w) && mx < giveX(x, w) + GIVE_W) return Button.GIVE;
        if (mx >= sellX(x, w) && mx < sellX(x, w) + SELL_W) return Button.SELL;
        if (mx >= returnX(x, w) && mx < returnX(x, w) + RETURN_W) return Button.RETURN;
        return Button.NONE;
    }

    /** The control hints, shown over the "Counter" label. */
    static List<Component> help() {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("exile_core.shop.counter"));
        for (String k : new String[] {"counter_help", "move_hint", "sell_now_hint", "barter_hint", "give_hint"}) {
            out.add(Component.translatable("exile_core.shop." + k).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    /** A quoted slot's tooltip: the item's own, then what it sells for here (or that it won't), then the controls. */
    List<Either<FormattedText, TooltipComponent>> slotTooltip(Minecraft mc, Slot s) {
        ItemStack stack = s.getItem();
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>();
        Screen.getTooltipFromItem(mc, stack).forEach(c -> out.add(Either.left(c)));
        stack.getTooltipImage().ifPresent(img -> out.add(Either.right(img)));
        CounterTrade.Quotes q = quotes();
        byte kind = q.kindAt(s.index);
        boolean onCounter = ShopCounter.isCounter(s.index);
        if (kind == CounterTrade.MARKED) {
            out.add(Either.left(Component.translatable("exile_core.shop.stolen").withStyle(ChatFormatting.RED)));
            out.add(Either.left(Component.translatable("exile_core.shop.stolen_fence").withStyle(ChatFormatting.GRAY)));
            return out;
        }
        if (kind == CounterTrade.NONE && !onCounter) return out; // an ordinary inventory item: its own tooltip only
        if (kind == CounterTrade.NONE) {
            out.add(Either.left(Component.translatable("exile_core.shop.wont_buy").withStyle(ChatFormatting.RED)));
        } else {
            boolean market = kind == CounterTrade.MARKET;
            out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.sells_for"), q.copperAt(s.index),
                    market ? GOLD : GREEN)));
            if (market) out.add(Either.left(Component.translatable("exile_core.shop.market").withStyle(ChatFormatting.GOLD)));
        }
        String hint = onCounter ? "counter_slot_hint" : "inv_slot_hint";
        out.add(Either.left(Component.translatable("exile_core.shop." + hint).withStyle(ChatFormatting.DARK_GRAY)));
        return out;
    }

    /** For a tile's tooltip when the counter holds credit: what it covers, what the purse pays, the change. */
    static void barterLines(List<Either<FormattedText, TooltipComponent>> out, long price, long credit) {
        if (credit <= 0 || price <= 0) return;
        out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.counter_covers"), Math.min(price, credit), GOLD)));
        if (price > credit) {
            out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.purse_pays"), price - credit, 0xFFAAAAAA)));
        } else if (credit > price) {
            out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.change"), credit - price, GREEN)));
        }
    }
}
