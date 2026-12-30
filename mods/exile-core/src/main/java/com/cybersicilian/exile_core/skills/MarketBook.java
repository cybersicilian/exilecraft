package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;

/** Prices the holder actually saw. A lot of five and a single can be compared without rounding a bead up. */
public final class MarketBook {
    private MarketBook() {}
    static final String KEY = "exile_market_book";

    static int size(ServerPlayer p) { return PerkAction.state(p).getCompound(KEY).size(); }
    public static boolean keeps(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p,TradePerks.LEDGER_KEEPING);
    }

    public static void offers(ServerPlayer p, MerchantMenu m) {
        if (!keeps(p)) return;
        for (var offer : m.getOffers()) {
            if (offer.isOutOfStock()) continue;
            boolean sell = ShopPrice.buysFromPlayer(offer);
            if (sell ? !offer.getCostB().isEmpty() : !ShopPrice.goods(offer).isEmpty()) continue;
            record(p,ShopPrice.shown(offer),sell ? ShopPrice.payout(offer) : ShopPrice.coins(offer),!sell);
        }
    }

    public static void sold(ServerPlayer p,ItemStack before,ItemStack left,long paid) {
        int count = before.getCount()-left.getCount();
        if (count>0 && paid>0) record(p,before.copyWithCount(count),paid,false);
    }

    public static void record(ServerPlayer p,ItemStack stack,long total,boolean buy) {
        if (total<=0 || stack.isEmpty() || Purse.value(stack)>0 || ShopPrice.marked(stack) || !keeps(p)) return;
        var data = PerkAction.state(p);
        var book = data.getCompound(KEY);
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var entry = book.getCompound(id);
        String side = buy ? "buy" : "sell";
        double each = (double)total/stack.getCount();
        entry.putDouble(side,each);
        double best = entry.getDouble(side+"_best");
        if (best==0 || (buy ? each<best : each>best)) {
            entry.putDouble(side+"_best",each);
            entry.putString(side+"_at",p.blockPosition().toShortString()+" · "+p.level().dimension().location().getPath());
        }
        book.put(id,entry);
        data.put(KEY,book);
    }

    private static String price(double price) {
        return BigDecimal.valueOf(price).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    static boolean read(PerkAction c) {
        String id = BuiltInRegistries.ITEM.getKey(c.h.getItem()).toString();
        var entry = PerkAction.state(c.p).getCompound(KEY).getCompound(id);
        if (entry.isEmpty()) return c.say("No price seen for this good.");
        var lines = new ArrayList<Component>();
        lines.add(c.h.getHoverName().copy().append(" · garnet beads each"));
        for (String side : new String[]{"buy","sell"}) {
            if (!entry.contains(side)) continue;
            lines.add(Component.literal((side.equals("buy") ? "Buy" : "Sell")+" · last "+price(entry.getDouble(side))
                    +" · best "+price(entry.getDouble(side+"_best"))+" · "+entry.getString(side+"_at")));
        }
        Cue.read(c.p,lines);
        return true;
    }
}
