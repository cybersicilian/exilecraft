package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The shop (Ian, 2026-11-29: "more like Terraria's, with the variety of Minecraft's"): one click on an offer makes
 * the trade, with no payment slots to fill. The server side here drives vanilla's own {@link MerchantMenu} (select
 * the offer, fill its payment from the purse and inventory, take the result), so stock, demand, special prices,
 * trader XP and every mod's merchant keep working; the window itself is {@code shop/client/ShopScreen}.
 *
 * <p>Results that are coins go straight into the purse; anything left in the payment slots goes back (coins to
 * the purse, items to the inventory), so the hidden slots are always empty between clicks.
 */
public final class Shop {
    /** The most trades one shift-click makes. */
    public static final int BATCH = 64;
    static final int PAY_A = 0, PAY_B = 1, RESULT = 2, FIRST_INV = 3, INV_SLOTS = 36;

    private Shop() {}

    public record Sample(int containerId, int offer) implements CustomPacketPayload {
        public static final Type<Sample> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shop_sample"));
        public static final StreamCodec<FriendlyByteBuf, Sample> CODEC = StreamCodec.of(
                (buf, s) -> { buf.writeVarInt(s.containerId); buf.writeVarInt(s.offer); },
                buf -> new Sample(buf.readVarInt(), buf.readVarInt()));
        @Override public Type<Sample> type() { return TYPE; }
    }

    /** Client to server: make the trade at {@code offer} once, or as many times as it can (up to {@link #BATCH}). */
    public record Trade(int offer, boolean batch) implements CustomPacketPayload {
        public static final Type<Trade> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shop_trade"));
        public static final StreamCodec<FriendlyByteBuf, Trade> CODEC = StreamCodec.of(
                (buf, t) -> { buf.writeVarInt(t.offer); buf.writeBoolean(t.batch); },
                buf -> new Trade(buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client after a trade: each offer's uses and the trader's XP, which vanilla only predicts on the
     * client when the player clicks the result slot themselves.
     */
    public record Uses(int containerId, int[] uses, int xp) implements CustomPacketPayload {
        public static final Type<Uses> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shop_uses"));
        public static final StreamCodec<FriendlyByteBuf, Uses> CODEC = StreamCodec.of(
                (buf, u) -> { buf.writeVarInt(u.containerId); buf.writeVarIntArray(u.uses); buf.writeVarInt(u.xp); },
                buf -> new Uses(buf.readVarInt(), buf.readVarIntArray(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Sample.TYPE, Sample.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p)
                        com.cybersicilian.exile_core.skills.StallTrial.choose(p, msg.containerId, msg.offer);
                }))
                .playToServer(Trade.TYPE, Trade.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) trade(p, msg.offer, msg.batch);
                }))
                .playToClient(Uses.TYPE, Uses.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player().containerMenu instanceof MerchantMenu m && m.containerId == msg.containerId)
                        applyUses(m, msg);
                })));
        CounterTrade.init(modBus);
        Haggling.init(modBus);   // the ask and the answer on an offer's card (#2280)
        MerchantCoins.init(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // other mods' merchants trade in coins (#640)
        com.cybersicilian.exile_core.progress.CutGear.init(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // cut items in frames, stands and mob drops (#2647)
    }

    /** Makes the trade at {@code index} once, or up to {@link #BATCH} times; returns how many trades were made. */
    public static int trade(ServerPlayer player, int index, boolean batch) {
        if (!(player.containerMenu instanceof MerchantMenu m) || !m.stillValid(player)) return 0;
        MerchantOffers offers = m.getOffers();
        if (index < 0 || index >= offers.size()) return 0;
        MerchantOffer offer = offers.get(index);
        long concession = CounterTrade.barter(player, m, offer);
        if (concession < 0) {
            CounterTrade.after(player, m, 0);
            return 0;
        }
        if (concession > 0) Purse.add(player, concession);
        m.setSelectionHint(index);
        Slot out = m.getSlot(RESULT);
        int made = 0;
        while (made < (batch ? BATCH : 1) && !offer.isOutOfStock()) {
            returnPayment(player, m);
            fill(m, offer);
            topUp(player, m, PAY_A, offer.getCostA());
            topUp(player, m, PAY_B, offer.getCostB());
            ItemStack ready = out.getItem();
            if (ready.isEmpty()) break;
            if (made > 0 && Purse.value(ready) == 0 && !fits(player.getInventory(), ready)) break;
            if (Artefacts.refuses(player.server, ready)) {   // made by someone else since it was listed (#2485)
                offer.setToOutOfStock();
                break;
            }
            ItemStack taken = out.remove(ready.getCount());
            out.onTake(player, taken);
            give(player, taken);
            made++;
        }
        returnPayment(player, m);
        if (made == 0 && concession > 0) Purse.pay(player, concession);
        if (made > 0) Artefacts.sweep(player);   // a bought Artefact is claimed as it lands
        if (made > 0) {
            player.playNotifySound(SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.6F, 1.5F + player.getRandom().nextFloat() * 0.3F);
            if (!ShopPrice.buysFromPlayer(offer))
                com.cybersicilian.exile_core.skills.FieldNews.ordered(player, m);
            sendUses(player, m);
        }
        m.broadcastChanges();
        CounterTrade.sendQuotes(player, m);
        return made;
    }

    /** Each offer's uses and the trader's XP to the client. */
    static void sendUses(ServerPlayer player, MerchantMenu m) {
        MerchantOffers offers = m.getOffers();
        int[] uses = new int[offers.size()];
        for (int i = 0; i < uses.length; i++) uses[i] = offers.get(i).getUses();
        com.cybersicilian.exile_core.skills.MarketBook.offers(player,m);
        ToClient.send(player, new Uses(m.containerId, uses, m.getTraderXp()));
    }

    /**
     * Fills the payment slots from the inventory as vanilla's {@link MerchantMenu#tryMoveItems} does, but never with
     * marked goods ({@link ShopPrice#marked}): stolen goods don't pay an honest merchant, as sales or as barter.
     */
    static void fill(MerchantMenu m, MerchantOffer offer) {
        fill(m, PAY_A, offer.getItemCostA());
        offer.getItemCostB().ifPresent(cost -> fill(m, PAY_B, cost));
    }

    private static void fill(MerchantMenu m, int slot, ItemCost cost) {
        Slot pay = m.getSlot(slot);
        for (int i = FIRST_INV; i < FIRST_INV + INV_SLOTS; i++) {
            ItemStack s = m.getSlot(i).getItem();
            if (s.isEmpty() || !cost.test(s) || ShopPrice.marked(s) || ShopValues.holdsContents(s)) continue;
            ItemStack in = pay.getItem();
            if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(s, in)) continue;
            int max = s.getMaxStackSize(), moved = Math.min(max - in.getCount(), s.getCount());
            ItemStack next = s.copyWithCount(in.getCount() + moved);
            s.shrink(moved);
            pay.set(next);
            if (next.getCount() >= max) break;
        }
    }

    /**
     * The purse fill pays an offer's base price; demand and reputation move the real price ({@link
     * MerchantOffer#getCostA()}), so coins short of it come from the purse too.
     */
    static void topUp(ServerPlayer player, MerchantMenu m, int slot, ItemStack price) {
        long each = Purse.value(price);
        if (each == 0) return;
        Slot pay = m.getSlot(slot);
        ItemStack in = pay.getItem();
        if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(in, price)) return;
        int short_ = Math.min(price.getCount(), price.getMaxStackSize()) - in.getCount();
        if (short_ <= 0 || Purse.spendable(player) < short_ * each || !Purse.take(player, short_ * each)) return;
        pay.set(in.isEmpty() ? price.copyWithCount(short_) : in.copyWithCount(in.getCount() + short_));
    }

    /** Empties the payment slots: coins into the purse, anything else back into the inventory. */
    static void returnPayment(ServerPlayer player, MerchantMenu m) {
        for (int i = PAY_A; i <= PAY_B; i++) {
            Slot pay = m.getSlot(i);
            if (!pay.hasItem()) continue;
            ItemStack s = pay.getItem();
            pay.set(ItemStack.EMPTY);
            give(player, s);
        }
    }

    /** Coins go into the purse; anything else into the inventory, or at the player's feet when it's full. */
    static void give(ServerPlayer player, ItemStack stack) {
        long each = Purse.value(stack);
        if (each > 0) {
            Purse.add(player, each * stack.getCount());
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) player.drop(stack, false);
    }

    static boolean fits(Inventory inv, ItemStack stack) {
        return inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(stack) >= 0;
    }

    static void applyUses(MerchantMenu m, Uses msg) {
        MerchantOffers offers = m.getOffers();
        for (int i = 0; i < Math.min(offers.size(), msg.uses.length); i++) {
            MerchantOffer o = offers.get(i);
            o.resetUses();
            for (int n = 0; n < msg.uses[i]; n++) o.increaseUses();
        }
        m.setXp(msg.xp);
    }
}
