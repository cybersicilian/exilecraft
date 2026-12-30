package com.cybersicilian.exile_core.shop.client;

import static com.cybersicilian.exile_core.shop.client.OfferGrid.*;

import com.cybersicilian.exile_core.shop.Affordability;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.CounterTrade;
import com.cybersicilian.exile_core.shop.Haggling;
import com.cybersicilian.exile_core.shop.Shop;
import com.cybersicilian.exile_core.shop.ShopCounter;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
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
 * you can. A tile shows the item and its price in coin units; barter goods (a book, a bucket) show as small icons
 * beside the coins, and the tooltip spells out the exact price, what you have, and the stock left.
 *
 * <p>Selling and barter go through the counter ({@link CounterView}, Ian 2026-11-29: "buy and sell and use coins to
 * fill the gaps"): shift-click goods onto it and their worth shows as credit; Sell cashes it in, and clicking a tile
 * while it holds goods sells them and buys in one deal, the purse covering the gap and taking the change.
 * Ctrl-click sells a stack at once. Slots are tinted by what they fetch here: gold for market goods, green for
 * goods the merchant buys, red with a red hand for stolen goods an honest merchant won't touch (docs/crime/stores.md).
 *
 * <p>Where the keeper haggles (a townsperson, {@link Haggling}), right-click a tile to ask for some percent off;
 * Ctrl-scroll over it changes the ask. Their answer shows on the tile's card: taken (the price drops), a counter (the
 * ask moves to it, so a second right-click takes it), a refusal, or offence.
 *
 * <p>While the stock scrolls, a search line with filters sits over the grid ({@link ShopSearch}, #1752).
 *
 * <p>The menu is vanilla's {@link MerchantMenu}; this screen hides its payment and result slots (the server fills
 * and empties them, {@link Shop#trade}) and moves the inventory slots under the grid. The purse panel hangs off the
 * left edge as on every container screen.
 */
public final class ShopScreen extends AbstractContainerScreen<MerchantMenu> {
    static final int W = 176, TOP = 18;
    static final int GRID_W = COLS * TILE_W, BAR_X = W - PAD - 4, BAR_W = 4, XP_W = 52;
    static final int INV_SLOTS = 36, FIRST_INV = 3, GRAY = 0xFFAAAAAA, RED = 0xFFFF5555;

    // An offer's costs are immutable, apart from demand and special price. Haggling replaces the offer.
    // Avoid allocating getCostA() stacks for every hidden or unchanged slot on each frame.
    private record Measure(MerchantOffer offer, int demand, int special, int width) {
        boolean matches(MerchantOffer current) {
            return offer == current && demand == current.getDemand() && special == current.getSpecialPriceDiff();
        }
    }
    private Measure[] measures = new Measure[0];
    private final OfferGrid allOffers = new OfferGrid(), filteredOffers = new OfferGrid();

    private final Slot[] originals;
    private final CounterView counter;
    private final ShopSearch search;
    private final Affordability affordability = new Affordability();
    /** Whether the search row shows, and the grid's top under it. */
    private boolean searching;
    private int top = TOP;
    private int rows;
    private int viewH;
    private int scroll;
    private boolean dragging;
    private int hovered = -1;
    /** Percent off the next haggle asks for, and the last answer this screen has reacted to. */
    private int ask = 10;
    private Haggling.Answered heard;

    public ShopScreen(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.originals = menu.slots.toArray(new Slot[0]);
        this.imageWidth = W;
        this.counter = new CounterView(menu);
        this.search = new ShopSearch(() -> scroll = 0);
    }

    /**
     * Tile rows to show: enough for every offer (the window shrinks for a small shop), at most five and at most what
     * fits the screen; the rest scrolls. Counted without the search, so a search never resizes the window.
     */
    int rowsWanted() {
        return Math.min(fitRows(searching), needRows());
    }

    int fitRows(boolean withSearch) {
        return Mth.clamp((height - 131 - CounterView.H - (withSearch ? ShopSearch.H : 0)) / TILE_H, 2, 5);
    }

    int needRows() {
        return Math.max(2, (layout(false).height() - LABEL_H + TILE_H - 1) / TILE_H);
    }

    /** The search line shows while the stock scrolls, and stays while it holds a search. */
    boolean searchWanted() {
        return search.active() || needRows() > fitRows(false);
    }

    @Override
    protected void init() {
        searching = searchWanted();
        top = TOP + (searching ? ShopSearch.H : 0);
        rows = rowsWanted();
        viewH = LABEL_H + rows * TILE_H;
        imageHeight = top + viewH + CounterView.H + 14 + 76 + 7;
        super.init();
        inventoryLabelX = 8;
        inventoryLabelY = counterY() + CounterView.H + 3;
        placeSlots();
    }

    /** The offers arrive just after the window opens, and a restock or level-up can add more: resize to fit. */
    @Override
    protected void containerTick() {
        super.containerTick();
        counter.tick();
        hear();
        if (searchWanted() != searching || rowsWanted() != rows) rebuildWidgets();
    }

    /** Keep the counteroffer ready for the next click. Answer marks stay visible after the sound. */
    private void hear() {
        Haggling.Answered a = Haggling.ClientState.answered(menu.containerId);
        if (a == null || a == heard) return;
        heard = a;
        float pitch = switch (a.said()) {
            case TAKEN -> 1.25F;
            case COUNTERED -> {
                ask = Mth.clamp(a.percent(), 1, Haggling.MOST);
                yield 1F;
            }
            case REFUSED -> 0.8F;
            case OFFENDED -> 0.55F;
        };
        click(pitch);
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    /** Whether the offer at {@code offer} can be haggled over right now. */
    boolean haggles(int offer) {
        return offer >= 0 && offer < menu.getOffers().size() && !menu.getOffers().get(offer).isOutOfStock()
                && Haggling.negotiable(Haggling.ClientState.terms(menu.containerId).at(offer));
    }

    /** Top of the counter strip, under the grid. */
    int counterY() { return top + viewH + 3; }

    /** Hides the payment and result slots, lays the counter out under the grid and the inventory under that. */
    private void placeSlots() {
        for (int i = 0; i < FIRST_INV; i++) menu.slots.set(i, new Hidden(originals[i], i));
        int invY = counterY() + CounterView.H + 14;
        for (int k = 0; k < INV_SLOTS; k++) place(FIRST_INV + k, 8 + (k % 9) * 18, k < 27 ? invY + (k / 9) * 18 : invY + 58);
        for (int k = 0; k < ShopCounter.SIZE; k++) place(ShopCounter.FIRST + k, 8 + k * 18, counterY() + CounterView.HEADER + 1);
    }

    private void place(int index, int x, int y) {
        Slot o = originals[index];
        Slot placed = new Slot(o.container, o.getContainerSlot(), x, y);
        placed.index = index;
        menu.slots.set(index, placed);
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

    /** The tiles of the offers the search keeps. */
    Layout layout() { return layout(searching); }

    Layout layout(boolean searched) {
        MerchantOffers offers = menu.getOffers();
        if (measures.length != offers.size()) measures = new Measure[offers.size()];
        boolean filter = searched && search.active();
        return (filter ? filteredOffers : allOffers).layout(offers.size(), i -> {
            MerchantOffer o = offers.get(i);
            if (filter && !search.keeps(o)) return 0;
            Measure previous = measures[i];
            if (previous != null && previous.matches(o)) return previous.width();
            int width = ShopPrice.buysFromPlayer(o) ? -span(ShopPrice.payout(o)) : span(ShopPrice.coins(o));
            measures[i] = new Measure(o, o.getDemand(), o.getSpecialPriceDiff(), width);
            return width;
        });
    }

    int maxScroll(Layout l) { return Math.max(0, l.height() - viewH); }

    boolean inGrid(double mx, double my) {
        return mx >= leftPos + PAD && mx < leftPos + PAD + GRID_W && my >= topPos + top && my < topPos + top + viewH;
    }

    boolean inBar(double mx, double my) {
        return mx >= leftPos + BAR_X && mx < leftPos + BAR_X + BAR_W && my >= topPos + top && my < topPos + top + viewH;
    }

    int tileAt(double mx, double my) {
        return inGrid(mx, my) ? tileAt(layout(), mx, my) : -1;
    }

    private int tileAt(Layout layout, double mx, double my) {
        return layout.at(mx - leftPos, my - topPos - top + scroll);
    }

    // ---- Drawing -------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (searching && menu.getCarried().isEmpty() && search.tooltip(g, font, mouseX, mouseY)) return;
        if (hovered >= 0 && hovered < menu.getOffers().size() && menu.getCarried().isEmpty()) {
            MerchantOffer o = menu.getOffers().get(hovered);
            g.renderComponentTooltipFromElements(font, tooltip(o), mouseX, mouseY, ShopPrice.shown(o));
        } else if (hoveredSlot != null && hoveredSlot.hasItem() && menu.getCarried().isEmpty()
                && hoveredSlot.index >= FIRST_INV && hoveredSlot.index < ShopCounter.FIRST + ShopCounter.SIZE) {
            g.renderComponentTooltipFromElements(font, counter.slotTooltip(minecraft, hoveredSlot), mouseX, mouseY, hoveredSlot.getItem());
        } else if (overCounterLabel(mouseX, mouseY)) {
            g.renderComponentTooltip(font, CounterView.help(), mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        ShopDraw.panel(g, x, y, imageWidth, imageHeight);
        affordability.refresh(minecraft.player.getInventory(), budget(), menu.getOffers().size());
        if (searching) search.draw(g, font, x + PAD, y + TOP + 1, W - 2 * PAD, menu.getOffers(), affordability);
        ShopDraw.slot(g, x + PAD - 1, y + top - 1, GRID_W + 1, viewH + 2, 0xFF130E0A);
        Layout l = layout();
        scroll = Mth.clamp(scroll, 0, maxScroll(l));
        hovered = inGrid(mouseX, mouseY) ? tileAt(l, mouseX, mouseY) : -1;
        g.enableScissor(x + PAD, y + top, x + PAD + GRID_W, y + top + viewH);
        for (Label lb : l.labels()) {
            Component text = Component.translatable(lb.buys() ? "exile_core.shop.will_buy" : "exile_core.shop.for_sale");
            g.drawString(font, text, x + PAD + 2, y + top + lb.y() - scroll + 3, ShopDraw.TEXT, false);
        }
        Haggling.Terms terms = Haggling.ClientState.terms(menu.containerId);
        for (Tile t : l.tiles()) {
            int ty = y + top + t.y() - scroll;
            if (ty + TILE_H < y + top || ty > y + top + viewH) continue;
            tile(g, t, x + t.x(), ty, t.offer() == hovered, terms);
        }
        if (l.tiles().isEmpty()) emptyLine(g, x, y);
        g.disableScissor();
        scrollbar(g, l);
        for (int i = FIRST_INV; i < ShopCounter.FIRST + ShopCounter.SIZE; i++) {
            Slot s = menu.slots.get(i);
            ShopDraw.slot(g, x + s.x - 1, y + s.y - 1, 18, 18, counter.tint(s));
        }
        counter.drawHeader(g, font, x + 8, y + counterY(), W - 16, mouseX, mouseY);
    }

    /** What an empty grid says: nothing matches the search, or nothing is for sale and the counter is how to sell. */
    private void emptyLine(GuiGraphics g, int x, int y) {
        Component none = Component.translatable(search.active() ? "exile_core.shop.none_found" : "exile_core.shop.empty_counter");
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(none, GRID_W - 8);
        int ly = y + top + (viewH - lines.size() * 9) / 2;
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            g.drawString(font, line, x + PAD + (GRID_W - font.width(line)) / 2, ly, ShopDraw.TEXT, false);
            ly += 9;
        }
    }

    /** Spendable on a tile: the purse plus what the counter's goods fetch. */
    long budget() {
        long purse = Purse.ClientState.copper();
        long loose = ShopPrice.spendable(minecraft.player.getInventory(), 0);
        return Math.max(purse + counter.credit(), counter.barterBudget(0) - loose);
    }

    boolean overCounterLabel(double mx, double my) {
        int lx = leftPos + 8, ly = topPos + counterY();
        return mx >= lx && mx < CounterView.giveX(lx, W - 16) && my >= ly && my < ly + CounterView.HEADER;
    }

    private void tile(GuiGraphics g, Tile tile, int x, int y, boolean hover,
                      Haggling.Terms terms) {
        MerchantOffer o = menu.getOffers().get(tile.offer());
        int itemX = x + tile.width() / 2 - 9;
        boolean out = o.isOutOfStock();
        boolean can = affordability.test(o);
        ShopDraw.slot(g, x, y, tile.width() - 1, TILE_H - 1, out ? ShopDraw.SOLD_OUT : hover ? ShopDraw.HOVER : ShopDraw.SLOT);
        ItemStack shown = ShopPrice.shown(o);
        g.renderItem(shown, itemX, y + 3);
        g.renderItemDecorations(font, shown, itemX, y + 3);
        ShopDraw.pieces(g, font, label(o, out), x + tile.width() / 2, y + 20, tile.width() - 3);
        if (!can) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(x + 1, y + 1, x + tile.width() - 2, y + TILE_H - 2, 0x90120D0A);
            g.pose().popPose();
        }
        if (!out) ShopDraw.haggle(g, x + tile.width() - 8, y + 2, tile.offer(), terms, heard);
    }

    /** A tile's label: the entire price, then barter goods as small icons. */
    private static List<Piece> label(MerchantOffer o, boolean out) {
        if (out) return List.of(Piece.text("sold", 0xFFE06060));
        boolean buys = ShopPrice.buysFromPlayer(o);
        long coins = buys ? ShopPrice.payout(o) : ShopPrice.coins(o);
        List<Piece> ps = new ArrayList<>(coins > 0 ? ShopDraw.coins(coins) : List.of());
        List<ShopPrice.Good> goods = ShopPrice.goods(o);
        for (int i = buys ? 1 : 0; i < goods.size(); i++) {
            ItemStack g = goods.get(i).shown();
            ps.add(Piece.small(g));
            if (coins == 0 && goods.size() == 1) ps.add(Piece.text("×" + g.getCount(), 0xFFFFFFFF));
        }
        return ps;
    }

    private void scrollbar(GuiGraphics g, Layout l) {
        int max = maxScroll(l);
        int bx = leftPos + BAR_X, by = topPos + top;
        g.fill(bx, by, bx + BAR_W, by + viewH, 0xFF0E0A08);
        if (max == 0) return;
        int th = Math.max(10, viewH * viewH / l.height());
        int ty = by + (viewH - th) * scroll / max;
        g.fill(bx, ty, bx + BAR_W, ty + th, 0xFFC9A45A);
        g.fill(bx + 1, ty + 1, bx + BAR_W, ty + th, 0xFF7D6334);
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
        counter.marks(g, FIRST_INV, ShopCounter.FIRST + ShopCounter.SIZE);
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
        long purse = Purse.ClientState.copper(), credit = counter.barterBudget(ShopPrice.coins(o));
        boolean buys = ShopPrice.buysFromPlayer(o);
        ItemStack shown = ShopPrice.shown(o);
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>();
        Screen.getTooltipFromItem(minecraft, shown).forEach(c -> out.add(Either.left(c)));
        shown.getTooltipImage().ifPresent(img -> out.add(Either.right(img)));
        if (buys) {
            out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.pays", o.getCostA().getCount()),
                    ShopPrice.payout(o), GRAY)));
        } else if (ShopPrice.coins(o) > 0) {
            out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.price"), ShopPrice.coins(o), GRAY)));
            CounterView.barterLines(out, ShopPrice.coins(o), credit);
            long spend = ShopPrice.spendable(inv, purse + credit);
            if (spend < ShopPrice.coins(o)) {
                out.add(Either.right(ShopDraw.coinLine(Component.translatable("exile_core.shop.purse"), spend, RED)));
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
        if (sample(o)) lines.add(Component.translatable("exile_core.shop.sample_hint").withStyle(ChatFormatting.GOLD));
        haggleLines(o, lines);
        lines.forEach(c -> out.add(Either.left(c)));
        return out;
    }

    /** The haggle on an offer's card: what was agreed, what they last said to an ask, and how to ask. */
    private boolean sample(MerchantOffer offer) {
        return minecraft.player != null && com.cybersicilian.exile_core.skills.FeatKit.feat(minecraft.player, "free_sample")
                && !offer.isOutOfStock() && !ShopPrice.buysFromPlayer(offer)
                && com.cybersicilian.exile_core.skills.StallTrial.supports(offer.getResult());
    }

    private void haggleLines(MerchantOffer o, List<Component> lines) {
        int index = menu.getOffers().indexOf(o);
        int agreed = Haggling.discount(Haggling.ClientState.terms(menu.containerId).at(index));
        if (agreed > 0) {
            lines.add(Component.translatable("exile_core.shop.haggle.agreed", agreed).withStyle(ChatFormatting.GREEN));
        }
        if (!haggles(index)) return;
        Haggling.Answered a = Haggling.ClientState.answered(menu.containerId);
        if (a != null && a.offer() == index) {
            switch (a.said()) {
                case COUNTERED -> lines.add(Component.translatable("exile_core.shop.haggle.countered", a.percent())
                        .withStyle(ChatFormatting.YELLOW));
                case REFUSED -> lines.add(Component.translatable("exile_core.shop.haggle.refused").withStyle(ChatFormatting.RED));
                case OFFENDED -> lines.add(Component.translatable("exile_core.shop.haggle.offended").withStyle(ChatFormatting.RED));
                default -> { }
            }
        }
        lines.add(Component.translatable("exile_core.shop.haggle.hint", ask).withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---- Input ---------------------------------------------------------------------------------------------

    /** Sends the trade, or gives a low click when it can't be made. */
    void trade(int offer, boolean batch) {
        MerchantOffer o = menu.getOffers().get(offer);
        if (o.isOutOfStock() || !ShopPrice.affordable(o, minecraft.player.getInventory(), budget())) {
            click(0.6F);
            return;
        }
        PacketDistributor.sendToServer(new Shop.Trade(offer, batch));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (searching && search.clicked(mx, my)) return true;
        if (button == 0 && inBar(mx, my) && maxScroll(layout()) > 0) {
            dragging = true;
            scrollTo(my);
            return true;
        }
        if (button == 0 && menu.getCarried().isEmpty()) {
            CounterView.Button b = counter.buttonAt(mx, my, leftPos + 8, topPos + counterY(), W - 16);
            if (b != CounterView.Button.NONE) {
                if (!counter.empty()) {
                    if (b == CounterView.Button.GIVE) PacketDistributor.sendToServer(new CounterTrade.Donate());
                    else PacketDistributor.sendToServer(new CounterTrade.Settle(b == CounterView.Button.SELL));
                    click(1F);
                }
                return true;
            }
        }
        int t = tileAt(mx, my);
        if (t >= 0 && button == 0 && hasAltDown() && menu.getCarried().isEmpty()
                && com.cybersicilian.exile_core.skills.FeatKit.feat(minecraft.player, "free_sample")) {
            // An unsupported or sold-out sample must never fall through to a purchase.
            if (t < menu.getOffers().size() && sample(menu.getOffers().get(t)))
                PacketDistributor.sendToServer(new Shop.Sample(menu.containerId, t));
            return true;
        }
        if (t >= 0 && button == 1 && menu.getCarried().isEmpty() && haggles(t)) {
            PacketDistributor.sendToServer(new Haggling.Ask(t, ask));   // right-click: ask for less (#2280)
            return true;
        }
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
        if (hasControlDown() && haggles(tileAt(mx, my))) {
            ask = Mth.clamp(ask + (int) Math.signum(scrollY), 1, Haggling.MOST);   // Ctrl-scroll: the ask
            return true;
        }
        if (inGrid(mx, my) || inBar(mx, my)) {
            scroll = Mth.clamp(scroll - (int) Math.round(scrollY * 16), 0, maxScroll(layout()));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    private void scrollTo(double my) {
        Layout l = layout();
        int max = maxScroll(l);
        int th = Math.max(10, viewH * viewH / Math.max(1, l.height()));
        double f = (my - (topPos + top) - th / 2.0) / Math.max(1, viewH - th);
        scroll = Mth.clamp((int) Math.round(f * max), 0, max);
    }

    /** Keys go to the search line first while it shows: Ctrl/Cmd+F goes to it, and typing never closes the window. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return searching && search.keyPressed(key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return searching && search.charTyped(ch, modifiers) || super.charTyped(ch, modifiers);
    }

    /**
     * Shift-click moves a stack onto the counter or back off it; ctrl-click sells an inventory stack outright, when
     * the merchant buys it. Everything else is the ordinary container click.
     */
    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        if (slot != null && slot.hasItem() && slot.index >= FIRST_INV && slot.index < ShopCounter.FIRST + ShopCounter.SIZE) {
            if (type == ClickType.QUICK_MOVE) {
                PacketDistributor.sendToServer(new CounterTrade.Move(slot.index));
                return;
            }
            if (type == ClickType.PICKUP && button == 0 && hasControlDown() && !ShopCounter.isCounter(slot.index)
                    && menu.getCarried().isEmpty()) {
                byte kind = counter.quotes().kindAt(slot.index);
                if (kind == CounterTrade.NONE || kind == CounterTrade.MARKED) {
                    click(0.6F);
                }
                // Marked goods go too, so the server notes the refusal in the Diary.
                if (kind != CounterTrade.NONE) PacketDistributor.sendToServer(new CounterTrade.SellNow(slot.index));
                return;
            }
        }
        super.slotClicked(slot, slotId, button, type);
    }
}
