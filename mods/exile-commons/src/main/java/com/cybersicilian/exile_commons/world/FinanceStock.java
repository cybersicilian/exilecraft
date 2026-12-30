package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Market;
import java.util.Map;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.finance.LocalLots;

/** Finance exchanges book lots while a store may be unloaded. Record only
 * the net draw on surveyed physical stock. StoreKeeping collects it once. */
final class FinanceStock {
    private FinanceStock() {}
    static void bind(LocalLots lots,Market market,Commodity good,double target,long available) {
        double reserve=market.stock(good.id())-available;
        lots.bind(good.id(),(stock,buy)->buy?TradePrices.ask(market,good,reserve+stock,target,1,false):
                TradePrices.bid(market,good,reserve+stock,target,1,false));
    }
    static void apply(StoreCount shelves,Market market,Map<String,Long> changes) {
        var backed=shelves.beforeWork(market.stockView(),good->changes.getOrDefault(good,0L)<0);
        changes.forEach((good,delta)->{if(delta!=0) market.addStock(good,delta);});
        shelves.afterWork(backed,market.stockView());
    }
}
