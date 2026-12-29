package com.cybersicilian.exile_commons.world;

import java.util.*;
import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_commons.town.*;

/** Exercise the game's actual market, capacity, repair and road rules without launching Minecraft. */
public final class CheckWorks {
    private static final CommodityRegistry goods=CommodityRegistry.defaults();
    private static Settlement village(long id) {
        var s=new Settlement(new UUID(0,id),"Village",0);
        var person=new Townsperson(new UUID(1,id),null);
        person.profession="builder";
        s.people.add(person);
        return s;
    }
    private static Exchange observe(Settlement seller) {
        var book=new Exchange();
        book.day=2;
        var origin=new Exchange();
        var day=new MarketDay(origin);
        for(var g:goods.all()) day.prices.put(g.id(),seller.market.price(g,seller.target(g)));
        day.run(new MarketDay.Conditions(1,75,false,false,1,0));
        book.dispatches.carry(seller.id.toString(),origin,2,8,8,true);
        return book;
    }
    public static void main(String[] args) {
        if(!CheckWorks.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        Settlement seller=village(1),buyer=village(2),control=village(3);
        seller.market.setStock("stone",100);
        var route=new Transport.Link(seller.id,buyer.id,8);
        route.built=Transport.Kind.TRAIL;
        Exchange book=observe(seller);
        var gap=new PublicWorks.Gap(Projects.Need.REPAIR,"stone",4);
        assert PublicWorks.buy(book,buyer,seller,route,gap,List.of(),goods)==null;
        book.act("buyer",200,book.revision,"deposit 200");
        book.act("buyer",0,book.revision,"subscribe 100");
        var filled=new TownTrade.Shipment(seller.id,buyer.id,"grain",8,6.8,0,0,0);
        assert PublicWorks.buy(book,buyer,seller,route,gap,List.of(filled),goods)==null;
        seller.setKeep("stone",100);
        assert PublicWorks.buy(book,buyer,seller,route,gap,List.of(),goods)==null;
        seller.setKeep("stone",0);
        Market keeper=new Market(0);
        var original=TownTrade.law();
        try {
            TownTrade.setLaw((a,b)->TownTrade.Terms.CLOSED);
            assert PublicWorks.buy(book,buyer,seller,route,gap,List.of(),goods)==null;
            TownTrade.setLaw((a,b)->new TownTrade.Terms(1,keeper));
            var c=PublicWorks.buy(book,buyer,seller,route,gap,List.of(),goods);
            assert c!=null && c.row().units()==5 && keeper.treasury()==5;
            assert seller.market.stock("stone")==95 && buyer.market.stock("stone")==4.25;
            assert seller.market.treasury()+keeper.treasury()+c.book().census()==200;
            assert PublicWorks.buy(c.book().draft(),buyer,seller,route,gap,List.of(),goods)==null;
            for(Settlement town:List.of(buyer,control)) {
                town.market.setStock("timber",8);
                town.rebuilding.derelicts.add(123L);
                for(int i=0;i<3;i++) town.rebuilding.workDay(town);
            }
            assert buyer.freeBedrooms==control.freeBedrooms+1 && buyer.market.stock("stone")==.25;
            assert buyer.rebuilding.pending.size()==1 && control.rebuilding.pending.isEmpty();
            var road=new Transport.Link(buyer.id,control.id,16);
            road.building=Transport.Kind.ROAD;
            assert Transport.build(road,1,1,buyer.market)==.5;
            assert buyer.market.stock("stone")==0;
            System.out.println("PASS embargo, capacity, seller keep, tolls, reloaded shipment, a repaired bedroom and real road progress");
        } finally {
            TownTrade.setLaw(original);
        }
    }
}
