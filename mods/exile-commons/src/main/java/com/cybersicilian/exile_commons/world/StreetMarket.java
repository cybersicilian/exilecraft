package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** A resident buys one displayed unit or bargains once for all the goods offered together. */
public final class StreetMarket {
    private StreetMarket() {}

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
        Cue.say(customer,Component.literal("+"+total));
        SettlementData.get(seller.server).setDirty();
        return true;
    }
}
