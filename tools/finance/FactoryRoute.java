package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.*;
import java.util.*;

import static com.cybersicilian.exile_commons.finance.CheckFactoryFinance.*;

/** Compare equal inventories, protection and roads with and without a subscribed
 * factory bond. The later toolsmith shift belongs to the receiving roster. */
public final class FactoryRoute {
    private static final CommodityRegistry goods=CommodityRegistry.defaults();
    private static final UUID A=new UUID(1,1),B=new UUID(1,2);
    private static TownTrade.Stall alderwick(Market market,double keep) {
        return new TownTrade.Stall(A,market,g->g.id().equals("ingots")?4:6,
            g->g.id().equals("ingots")?keep:5);
    }
    private static void settle(boolean funded) {
        var b=factory(funded,3);
        var market=new Market(500);
        market.setStock("ore",6.75);
        market.setStock("ingots",4);
        var consumer=new Market(500);
        consumer.setStock("ingots",1);
        var buyer=new TownTrade.Stall(B,consumer,g->g.id().equals("ingots")?8:0);
        var link=new Transport.Link(A,B,8);
        link.built=Transport.Kind.TRAIL;
        var ore=goods.require("ore");
        var ingots=goods.require("ingots");
        var m=hiring(b,market.treasury(),0);
        m.prices.putAll(Map.of("ore",market.price(ore,6),"ingots",market.price(ingots,4)));
        m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        FinanceStock.bind(m.lots,market,ore,6,1);
        FinanceStock.bind(m.lots,market,ingots,4,0);
        long inputs=market.quotePurchase(ore,1,6,1,false,200,5).coins();
        long gross=market.quoteSale(ingots,1,4,1,false,0).coins();
        assert inputs>0 && inputs+2<=12 && gross>=inputs+3 : inputs+" / "+gross;
        close(b,m,7);
        market.addTreasury(m.treasury-market.treasury());
        FinanceStock.apply(new StoreCount(),market,Map.of("ore",m.stock.get("ore")-1,"ingots",m.stock.get("ingots")));
        long wage=m.purses.get(WORKER);
        assert market.stock("ore")==6.75-(funded?1:0) && market.stock("ingots")==4+(funded?1:0);
        assert market.treasury()==500+(funded?inputs-gross:0) && wage==(funded?1:0);
        assert TownTrade.haul(link,alderwick(market,5),buyer,goods,TownTrade.Terms.FREE).isEmpty();
        assert consumer.stock("ingots")==1 && market.treasury()==m.treasury;
        var cargo=TownTrade.haul(link,alderwick(market,0),buyer,goods,TownTrade.Terms.FREE);
        if(!funded) {
            assert cargo.isEmpty() && consumer.stock("ingots")==1 && consumer.treasury()==500;
            assert b.cash(FACTORY)==2 && b.census()==19;
            System.out.println("PASS unfunded factory cannot turn a reserve release into a wage or shipment");
            return;
        }
        assert cargo.size()==1:cargo;
        var receipt=cargo.getFirst();
        assert receipt.from().equals(A) && receipt.to().equals(B) && receipt.commodity().equals("ingots");
        assert receipt.units()==1 && receipt.received()>0 && receipt.received()<=1 && receipt.paid()>0;
        assert receipt.owed()==0 && receipt.toll()==0 && !receipt.sea() && !receipt.wrecked();
        assert consumer.stock("ingots")==1+receipt.received() && market.stock("ingots")==4;
        assert market.treasury()==m.treasury+receipt.paid() && consumer.treasury()==500-receipt.paid();
        b=mature(b,market.treasury(),wage);
        assert b.cash(FACTORY)==18-inputs-2+gross-17 && b.cash(LENDER)==17;
        assert b.census()+market.treasury()+consumer.treasury()+wage==1019;
        System.out.println("PASS market-priced bond input "+inputs+", gross "+gross+", wage "+wage+
            ", received "+receipt.received()+", freight paid "+receipt.paid()+", paid creditor 17, census 1019");
    }
    public static void main(String[] args) {
        settle(false);
        settle(true);
    }
}
