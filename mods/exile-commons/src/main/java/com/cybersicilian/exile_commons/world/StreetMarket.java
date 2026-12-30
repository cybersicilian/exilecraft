package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.skills.HoardStock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** A resident buys one displayed unit or bargains once for all the goods offered together. */
public final class StreetMarket {
    private StreetMarket() {}

    /** Price as one lot. Recheck the exact offered terms before transferring plain, unmarked stock. */
    public static HoardStock.Quote bulk(ServerPlayer seller, SettlementData.Town home, Townsperson resident,
                                         Mob customer, HoardStock.Quote agreed) {
        var sample = seller.getMainHandItem();
        var town = home.settlement;
        var level = seller.serverLevel();
        if (!CountingHouse.local() || sample.isEmpty() || !sample.getComponentsPatch().isEmpty() || ShopPrice.marked(sample)
                || Purse.value(sample) != 0 || Purse.refuses(sample) || !customer.isAlive() || customer.isSleeping()
                || resident.isChild(town.day) || !customer.hasLineOfSight(seller) || TownShop.shunned(seller)) return null;
        var good = EconomyData.commodityFor(sample).orElse(null);
        if (good == null || good.localOrder() || !good.canSupply(town.tier,ProfessionWares.townAct(level,home.center))) return null;
        long unit = MarketBuyer.travellerPrice(good,RingPrices.levelAt(level,customer.blockPosition()));
        var lots = seller.getInventory().items.stream()
                .filter(s -> !s.isEmpty() && ItemStack.isSameItemSameComponents(s,sample)).toList();
        int available = lots.stream().mapToInt(ItemStack::getCount).sum();
        var quote = HoardStock.price(available,unit,resident.purse,Purse.balance(seller));
        if (quote == null) return null;
        int capacity = quote.count() - TownStock.put(level,home,sample.copyWithCount(quote.count()),true).getCount();
        quote = HoardStock.price(capacity,unit,resident.purse,Purse.balance(seller));
        if (agreed == null) return quote;
        if (!agreed.equals(quote)) return null;
        var label = sample.getHoverName().copy();
        int moved = quote.count() - TownStock.put(level,home,sample.copyWithCount(quote.count()),false).getCount();
        if (moved <= 0) return null;
        int left = moved;
        for (var stack : lots) {
            int n = Math.min(left,stack.getCount());
            stack.shrink(n);
            left -= n;
            if (left == 0) break;
        }
        long price = moved * unit;
        town.market.addStock(good.id(),moved);
        PriceBook.traded(seller.server,town,good.id(),moved);
        resident.purse -= price;
        Purse.add(seller,price);
        seller.getInventory().setChanged();
        SettlementData.get(seller.server).setDirty();
        Cue.say(customer,Component.literal(moved+" × ").append(label).append(" · +"+Purse.format(price)));
        return new HoardStock.Quote(moved,price);
    }

    public static boolean trade(ServerPlayer seller, SettlementData.Town home, Townsperson resident,
                                Mob customer, List<ItemStack> stacks) {
        var level = seller.serverLevel();
        var town = home.settlement;
        if (stacks.isEmpty() || !customer.isAlive() || resident.isChild(town.day) || customer.isSleeping()
                || !customer.hasLineOfSight(seller) || TownShop.shunned(seller)) return false;
        double prices = RingPrices.levelAt(level,customer.blockPosition());
        var goods = new ArrayList<Commodity>(stacks.size());
        long total = 0;
        for (ItemStack item : stacks) {
            if (item.isEmpty() || ShopPrice.marked(item) || !item.getComponentsPatch().isEmpty() || Purse.value(item) != 0) return false;
            var good = EconomyData.commodityFor(item).orElse(null);
            if (good == null || good.localOrder() || !good.canSupply(town.tier,ProfessionWares.townAct(level,home.center))) return false;
            long unit = MarketBuyer.travellerPrice(good,prices);
            if (unit <= 0 || unit > (resident.purse-total)/item.getCount()) return false;
            total += unit * item.getCount();
            goods.add(good);
        }
        if (stacks.size() > 1) {
            var reply = TownHaggle.answer(home,resident,Characters.id(seller),TownHaggle.custom(level,home,resident),
                    TownHaggle.buyer(seller,home,resident,true),10);
            total += Math.min(resident.purse-total, Math.round(total * reply.percent()/100.0));
        }
        resident.purse -= total;
        for (int i = 0; i < goods.size(); i++) {
            var stack = stacks.get(i);
            var id = goods.get(i).id();
            var sold = stack.copy();
            stack.setCount(0);
            TownStock.buyInto(level,home,resident.id,sold);
            town.market.addStock(id,sold.getCount());
            PriceBook.traded(seller.server,town,id,sold.getCount());
        }
        Purse.add(seller,total);
        Cue.say(customer,Component.literal("+"+Purse.format(total)));
        SettlementData.get(seller.server).setDirty();
        return true;
    }
}
