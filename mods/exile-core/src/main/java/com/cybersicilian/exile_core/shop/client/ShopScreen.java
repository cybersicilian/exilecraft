package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.List;
import com.mojang.datafixers.util.Either;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The shop window that replaces vanilla's trade screen. Every offer is a tile in a grid, "For sale" first and then
 * "Will buy" (offers that pay coins). Click a tile to make the trade once, shift-click to make it as many times as
 * you can; shift-click an item in your inventory that the merchant buys to sell all of it. A tile shows the item and
 * its price in coin units; barter goods (a book, a bucket) show as small icons beside the coins, and the tooltip
 * spells out the exact price, what you have, and the stock left. Inventory slots holding something the merchant
 * buys are tinted green.
 *
 * <p>The menu is vanilla's {@link MerchantMenu}; this screen hides its payment and result slots (the server fills
 * and empties them, {@link Shop#trade}) and moves the inventory slots under the grid. The purse panel hangs off the
 * left edge as on every container screen.
 */
public final class ShopScreen extends AbstractContainerScreen<MerchantMenu> {
    static final int W = 176, PAD = 7, TOP = 18, TILE_W = 30, TILE_H = 30, COLS = 5, LABEL_H = 12;
    static final int GRID_W = COLS * TILE_W, BAR_X = W - PAD - 4, BAR_W = 4, XP_W = 52;
    static final int INV_SLOTS = 36, FIRST_INV = 3, GRAY = 0xFFAAAAAA, RED = 0xFFFF5555;

    record Tile(int offer, int x, int y) {}

    record Label(Component text, int y) {}

    record Layout(List<Tile> tiles, List<Label> labels, int height) {}

    private final Slot[] originals;
    private int rows;
    private int viewH;
    private int scroll;
    private boolean dragging;
    private int hovered = -1;

    public ShopScreen(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.originals = menu.slots.toArray(new Slot[0]);
        this.imageWidth = W;
    }

    /**
     * Tile rows to show: enough for every offer (the window shrinks for a small shop), at most five and at most what
     * fits the screen; the rest scrolls.
     */
    int rowsWanted() {
        int fit = Mth.clamp((height - 131) / TILE_H, 2, 5);
        int need = Math.max(2, (layout().height - LABEL_H + TILE_H - 1) / TILE_H);
        return Math.min(fit, need);
    }

    @Override
    protected void init() {
        rows = rowsWanted();
        viewH = LABEL_H + rows * TILE_H;
        imageHeight = TOP + viewH + 14 + 76 + 7;
        super.init();
        inventoryLabelX = 8;
        inventoryLabelY = TOP + viewH + 3;
        placeSlots();
    }

    /** The offers arrive just after the window opens, and a restock or level-up can add more: resize to fit. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (rowsWanted() != rows) rebuildWidgets();
    }

    /** Hides the payment and result slots and lays the inventory out under the grid. */
    private void placeSlots() {
        for (int i = 0; i < FIRST_INV; i++) menu.slots.set(i, new Hidden(originals[i], i));
        int invY = TOP + viewH + 14;
        for (int k = 0; k < INV_SLOTS; k++) {
            Slot o = originals[FIRST_INV + k];
            int y = k < 27 ? invY + (k / 9) * 18 : invY + 58;
            Slot placed = new Slot(o.container, o.getContainerSlot(), 8 + (k % 9) * 18, y);
            placed.index = FIRST_INV + k;
            menu.slots.set(FIRST_INV + k, placed);
        }
    }

    /** A payment or result slot: still holds what the server puts there, but never drawn or clicked. */
    static final class Hidden extends Slot {
        Hidden(Slot o, int index) {
            super(o.container, o.getContainerSlot(), -10_000, -10_000);
            this.index = index;
        }

        @Override
        public boolean isActive() { return false; }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }

        @Override
        public boolean mayPickup(net.minecraft.world.entity.player.Player player) { return false; }
    }

    // ---- Layout --------------------------------------------------------------------------------------------

    Layout layout() {
        MerchantOffers offers = menu.getOffers();
        List<Integer> sale = new ArrayList<>(), wanted = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) (ShopPrice.buysFromPlayer(offers.get(i)) ? wanted : sale).add(i);
        List<Tile> tiles = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        int y = section(Component.translatable("exile_core.shop.for_sale"), sale, 0, tiles, labels);
        y = section(Component.translatable("exile_core.shop.will_buy"), wanted, y, tiles, labels);
        return new Layout(tiles, labels, y);
    }

    private static int section(Component name, List<Integer> offers, int y, List<Tile> tiles, List<Label> labels) {
        if (offers.isEmpty()) return y;
        labels.add(new Label(name, y));
        y += LABEL_H;
        for (int k = 0; k < offers.size(); k++) {
            tiles.add(new Tile(offers.get(k), PAD + (k % COLS) * TILE_W, y + (k / COLS) * TILE_H));
        }
        return y + ((offers.size() + COLS - 1) / COLS) * TILE_H;
    }

    int maxScroll(Layout l) { return Math.max(0, l.height - viewH); }

    boolean inGrid(double mx, double my) {
        return mx >= leftPos + PAD && mx < leftPos + PAD + GRID_W && my >= topPos + TOP && my < topPos + TOP + viewH;
    }

    boolean inBar(double mx, double my) {
        return mx >= leftPos + BAR_X && mx < leftPos + BAR_X + BAR_W && my >= topPos + TOP && my < topPos + TOP + viewH;
    }

    int tileAt(double mx, double my) {
        if (!inGrid(mx, my)) return -1;
        for (Tile t : layout().tiles) {
            int x = leftPos + t.x, y = topPos + TOP + t.y - scroll;
            if (mx >= x && mx < x + TILE_W - 1 && my >= y && my < y + TILE_H - 1) return t.offer;
        }
        return -1;
    }

    /** The first "will buy" offer that takes this item and still has stock, or -1. */
    int buyerFor(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        MerchantOffers offers = menu.getOffers();
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer o = offers.get(i);
            if (ShopPrice.buysFromPlayer(o) && !o.isOutOfStock() && o.getItemCostA().test(stack)) return i;
        }
        return -1;
    }

    // ---- Drawing -------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (hovered >= 0 && hovered < menu.getOffers().size() && menu.getCarried().isEmpty()) {
            MerchantOffer o = menu.getOffers().get(hovered);
            g.renderComponentTooltipFromElements(font, tooltip(o), mouseX, mouseY, ShopPrice.shown(o));
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        ShopDraw.panel(g, x, y, imageWidth, imageHeight);
        ShopDraw.slot(g, x + PAD - 1, y + TOP - 1, GRID_W + 1, viewH + 2, 0xFFAEAEAE);
        Layout l = layout();
        scroll = Mth.clamp(scroll, 0, maxScroll(l));
        hovered = tileAt(mouseX, mouseY);
        Inventory inv = minecraft.player.getInventory();
        long purse = Purse.ClientState.copper();
        g.enableScissor(x + PAD, y + TOP, x + PAD + GRID_W, y + TOP + viewH);
        for (Label lb : l.labels) g.drawString(font, lb.text, x + PAD + 2, y + TOP + lb.y - scroll + 3, ShopDraw.TEXT, false);
        for (Tile t : l.tiles) {
            int ty = y + TOP + t.y - scroll;
            if (ty + TILE_H < y + TOP || ty > y + TOP + viewH) continue;
            tile(g, menu.getOffers().get(t.offer), x + t.x, ty, t.offer == hovered, inv, purse);
        }
        if (l.tiles.isEmpty()) {
            Component none = Component.translatable("exile_core.shop.empty");
            g.drawString(font, none, x + PAD + (GRID_W - font.width(none)) / 2, y + TOP + viewH / 2 - 4, ShopDraw.TEXT, false);
        }
        g.disableScissor();
        scrollbar(g, l);
        for (int i = FIRST_INV; i < FIRST_INV + INV_SLOTS; i++) {
            Slot s = menu.slots.get(i);
            ShopDraw.slot(g, x + s.x - 1, y + s.y - 1, 18, 18, buyerFor(s.getItem()) >= 0 ? ShopDraw.WANTED : ShopDraw.SLOT);
        }
    }

    private void tile(GuiGraphics g, MerchantOffer o, int x, int y, boolean hover, Inventory inv, long purse) {
        boolean out = o.isOutOfStock();
        boolean can = !out && ShopPrice.affordable(o, inv, purse);
        ShopDraw.slot(g, x, y, TILE_W - 1, TILE_H - 1, out ? ShopDraw.SOLD_OUT : hover ? ShopDraw.HOVER : ShopDraw.SLOT);
        ItemStack shown = ShopPrice.shown(o);
        g.renderItem(shown, x + 5, y + 3);
        g.renderItemDecorations(font, shown, x + 5, y + 3);
        ShopDraw.pieces(g, font, label(o, out), x + TILE_W / 2, y + 20, TILE_W - 3);
        if (!can) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(x + 1, y + 1, x + TILE_W - 2, y + TILE_H - 2, 0x705A5A5A);
            g.pose().popPose();
        }
    }

    /** A tile's label: its coins (two largest units), then barter goods as small icons. */
    private static List<ShopDraw.Piece> label(MerchantOffer o, boolean out) {
        if (out) return List.of(ShopDraw.Piece.text("sold", 0xFFE06060));
        boolean buys = ShopPrice.buysFromPlayer(o);
        long coins = buys ? ShopPrice.payout(o) : ShopPrice.coins(o);
        List<ShopDraw.Piece> ps = new ArrayList<>(coins > 0 ? ShopDraw.coins(coins, 2) : List.of());
        List<ShopPrice.Good> goods = ShopPrice.goods(o);
        for (int i = buys ? 1 : 0; i < goods.size(); i++) {
            ItemStack g = goods.get(i).shown();
            ps.add(ShopDraw.Piece.icon(g));
            if (coins == 0 && goods.size() == 1) ps.add(ShopDraw.Piece.text("×" + g.getCount(), 0xFFFFFFFF));
        }
        return ps;
    }

    private void scrollbar(GuiGraphics g, Layout l) {
        int max = maxScroll(l);
        int bx = leftPos + BAR_X, by = topPos + TOP;
        g.fill(bx, by, bx + BAR_W, by + viewH, 0xFF6F6F6F);
        if (max == 0) return;
        int th = Math.max(10, viewH * viewH / l.height);
        int ty = by + (viewH - th) * scroll / max;
        g.fill(bx, ty, bx + BAR_W, ty + th, ShopDraw.LIGHT);
        g.fill(bx + 1, ty + 1, bx + BAR_W, ty + th, 0xFFA0A0A0);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int level = menu.getTraderLevel();
        boolean bar = menu.showProgressBar() && level > 0 && level <= 5;
        Component name = bar ? Component.translatable("merchant.title", title, Component.translatable("merchant.level." + level)) : title;
        int room = W - 2 * PAD - (bar && level < 5 ? XP_W + 4 : 0);
        g.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(name, room)), PAD + 1, 6, ShopDraw.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, ShopDraw.TEXT, false);
        if (bar && level < 5 && VillagerData.canLevelUp(level)) xpBar(g, level);
    }

    /** The trader's progress to the next level; hovering an offer previews the XP it would add. */
    private void xpBar(GuiGraphics g, int level) {
        int x = W - PAD - XP_W, y = 7, min = VillagerData.getMinXpPerLevel(level);
        float span = VillagerData.getMaxXpPerLevel(level) - min;
        int now = Mth.clamp(Mth.floor((menu.getTraderXp() - min) / span * XP_W), 0, XP_W);
        int extra = hovered >= 0 && hovered < menu.getOffers().size()
                ? Mth.clamp(Mth.floor(menu.getOffers().get(hovered).getXp() / span * XP_W), 0, XP_W - now) : 0;
        g.fill(x - 1, y - 1, x + XP_W + 1, y + 6, ShopDraw.SLOT_DARK);
        g.fill(x, y, x + XP_W, y + 5, 0xFF2A2A2A);
        g.fill(x, y, x + now, y + 5, 0xFF7EFC20);
        g.fill(x + now, y, x + now + extra, y + 5, 0xFFC8FFA0);
    }

    /** The item's own tooltip, then the price in coin icons, what you have, stock, XP and the click hints. */
    private List<Either<FormattedText, TooltipComponent>> tooltip(MerchantOffer o) {
        Inventory inv = minecraft.player.getInventory();
        long purse = Purse.ClientState.copper();
        boolean buys = ShopPrice.buysFromPlayer(o);
        ItemStack shown = ShopPrice.shown(o);
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>();
        Screen.getTooltipFromItem(minecraft, shown).forEach(c -> out.add(Either.left(c)));
        shown.getTooltipImage().ifPresent(img -> out.add(Either.right(img)));
        if (buys) {
            out.add(Either.right(new CoinLine(Component.translatable("exile_core.shop.pays", o.getCostA().getCount()),
                    ShopPrice.payout(o), GRAY)));
        } else if (ShopPrice.coins(o) > 0) {
            out.add(Either.right(new CoinLine(Component.translatable("exile_core.shop.price"), ShopPrice.coins(o), GRAY)));
            long spend = ShopPrice.spendable(inv, purse);
            if (spend < ShopPrice.coins(o)) {
                out.add(Either.right(new CoinLine(Component.translatable("exile_core.shop.purse"), spend, RED)));
            }
        }
        List<Component> lines = new ArrayList<>();
        List<ShopPrice.Good> goods = ShopPrice.goods(o);
        for (ShopPrice.Good good : goods) {
            int have = ShopPrice.have(inv, good.cost());
            boolean enough = have >= good.shown().getCount();
            String key = buys && good == goods.getFirst() ? "exile_core.shop.have" : "exile_core.shop.also";
            lines.add(Component.translatable(key, good.shown().getCount(), good.shown().getHoverName(), have)
                    .withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (o.isOutOfStock()) {
            lines.add(Component.translatable(menu.canRestock() ? "exile_core.shop.restocks" : "exile_core.shop.sold_out")
                    .withStyle(ChatFormatting.RED));
        } else if (o.getMaxUses() < 1000) {
            lines.add(Component.translatable(buys ? "exile_core.shop.wants" : "exile_core.shop.stock", ShopPrice.left(o))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (o.getXp() > 0 && menu.showProgressBar()) {
            lines.add(Component.translatable("exile_core.shop.xp", o.getXp()).withStyle(ChatFormatting.DARK_GREEN));
        }
        lines.add(Component.translatable(buys ? "exile_core.shop.sell_hint" : "exile_core.shop.buy_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.forEach(c -> out.add(Either.left(c)));
        return out;
    }

    // ---- Input ---------------------------------------------------------------------------------------------

    /** Sends the trade, or plays the merchant's "no" when it can't be made. */
    void trade(int offer, boolean batch) {
        MerchantOffer o = menu.getOffers().get(offer);
        if (o.isOutOfStock() || !ShopPrice.affordable(o, minecraft.player.getInventory(), Purse.ClientState.copper())) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1F));
            return;
        }
        PacketDistributor.sendToServer(new Shop.Trade(offer, batch));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && inBar(mx, my) && maxScroll(layout()) > 0) {
            dragging = true;
            scrollTo(my);
            return true;
        }
        int t = tileAt(mx, my);
        if (t >= 0 && (button == 0 || button == 1)) {
            if (menu.getCarried().isEmpty()) trade(t, hasShiftDown());
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            scrollTo(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inGrid(mx, my) || inBar(mx, my)) {
            scroll = Mth.clamp(scroll - (int) Math.round(scrollY * 16), 0, maxScroll(layout()));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    private void scrollTo(double my) {
        Layout l = layout();
        int max = maxScroll(l);
        int th = Math.max(10, viewH * viewH / Math.max(1, l.height));
        double f = (my - (topPos + TOP) - th / 2.0) / Math.max(1, viewH - th);
        scroll = Mth.clamp((int) Math.round(f * max), 0, max);
    }

    /** Shift-clicking an item the merchant buys sells all of it, as in a Terraria shop. */
    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        if (type == ClickType.QUICK_MOVE && slot != null && slot.index >= FIRST_INV) {
            int offer = buyerFor(slot.getItem());
            if (offer >= 0) {
                trade(offer, true);
                return;
            }
        }
        super.slotClicked(slot, slotId, button, type);
    }
}
