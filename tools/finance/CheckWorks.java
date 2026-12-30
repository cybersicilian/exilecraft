package com.cybersicilian.exile_commons.world;

import java.util.*;
import com.cybersicilian.exile.rules.company.Company;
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
    private static void matchedPricing(boolean accepts) {
        var book=new Exchange();
        var m=new MarketDay(book);
        m.local=true;
        m.treasury=500;
        m.run(new MarketDay.Conditions(1,90,false,false,1,0));
        book.act("p-owner",201,book.revision,"deposit 201");
        book.act("p-owner",0,book.revision,"found factory 100");
        var market=new Market(500);
        market.setStock("ore",7.75);
        market.setStock("ingots",0.5);
        var ore=goods.require("ore");
        var ingots=goods.require("ingots");
        var close=new MarketDay(book);
        close.local=true;
        close.treasury=500;
        close.prices.putAll(Map.of("ore",market.price(ore,6),"ingots",market.price(ingots,4)));
        close.stock.putAll(Map.of("ore",5L,"ingots",0L));
        close.people.add(new MarketDay.Resident("n-smith",0,2,90,true,"smith",0));
        FinanceStock.bind(close.lots,market,ore,6,5);
        FinanceStock.bind(close.lots,market,ingots,4,0);
        if(!accepts) close.lots.bind("ingots",(n,buy)->0);
        long input=market.quotePurchase(ore,1,6,1,false,200,2).coins();
        long sale=accepts?market.quoteSale(ingots,1,4,1,false,0).coins():0;
        close.run(new MarketDay.Conditions(2,90,false,false,1,0));
        assert close.treasury==500+input-sale && close.stock.get("ore")==4;
        assert close.stock.get("ingots")== (accepts?1:0);
        assert TradingDesk.view(book,"p-owner",2,"Town",0,List.of()).stores().getOrDefault("ingots",0L)==(accepts?0L:1L);
        assert book.census()+close.treasury+close.purses.get("n-smith")==701;
    }
    private static void emergency() {
        var place=village(2026);
        var book=new Exchange();
        book.day=6;
        place.market.setStock("grain",1.25);
        place.market.setStock("tools",1);
        var baseline=PublicWorks.gaps(place,List.of(),book,goods);
        assert baseline.stream().noneMatch(g->Set.of("grain","tools").contains(g.good()));
        assert Perils.record(book,Perils.Cause.PLAGUE,6,0);
        assert Perils.record(book,Perils.Cause.GRANT,6,0);
        var needs=PublicWorks.gaps(place,List.of(),book,goods);
        assert needs.contains(new PublicWorks.Gap(Projects.Need.QUARANTINE,"grain",0.75));
        assert needs.contains(new PublicWorks.Gap(Projects.Need.OUTFIT,"tools",1));
        place.market.setStock("grain",2);
        place.market.setStock("tools",2);
        assert PublicWorks.gaps(place,List.of(),book,goods).equals(baseline);
        book.day=13;
        place.market.setStock("grain",1.25);
        place.market.setStock("tools",1);
        assert PublicWorks.gaps(place,List.of(),book,goods).equals(baseline);
        System.out.println("PASS municipal food and tool gaps reflect actual stores, emergency expiry and no demand at target");
    }

    public static void main(String[] args) {
        emergency();
        matchedPricing(true);
        matchedPricing(false);
        System.out.println("PASS actual market ask and bid on fractional stores, missing bid leaves the ingot with the producer");
        if(!CheckWorks.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        var leader=new Company.Member(new UUID(4,2),new UUID(5,2),"Leader",1,Company.Rank.LEADER,1L);
        var player=new Company.Member(new UUID(4,3),leader.account(),"Other",1,Company.Rank.MEMBER,2L);
        var guild=Company.house(new UUID(8,9),"Guild",null,leader);
        assert HouseOffice.mandate(Company.party(guild.id(),leader),leader.character())==null;
        assert HouseOffice.mandate(guild,leader.character()).equals(guild.id());
        assert guild.add(player,8) && HouseOffice.mandate(guild,player.character())==null;
        assert guild.promote(leader.character(),player.character());
        assert HouseOffice.mandate(guild,player.character()).equals(guild.id());
        assert guild.demote(leader.character(),player.character());
        assert HouseOffice.mandate(guild,player.character())==null;
        assert HouseOffice.mandate(null,leader.character())==null;
        System.out.println("PASS actual House rank, officer promotion and demotion, other character on same account and party refusal");
        // Retail and bulk sales share this receipt. The keeper keeps their
        // turnover score and the town remits only the commission.
        var market=village(4);
        var keeperId=market.people.getFirst().id;
        Exchange shop=new Exchange();
        MarketDay opening=new MarketDay(shop);
        opening.local=true; opening.treasury=5;
        opening.counters.put("smelter","n"+keeperId);
        opening.run(new MarketDay.Conditions(1,80,false,false,0,42));
        shop.act("owner",40,shop.revision,"deposit 40");
        shop.act("owner",0,shop.revision,"found shop 10");
        shop.act("owner",0,shop.revision,"manage 2 sponsor smelter");
        market.retailReceipt=(id,coins)->market.market.addTreasury(-shop.shops.sale(shop,"n"+id,coins,market.market.treasury()));
        for(int sale:List.of(19,81)) {
            market.market.addTreasury(sale);
            ShopFronts.sold(market,market.people.getFirst(),sale);
        }
        assert market.market.treasury()==95 && shop.census()==45 && market.people.getFirst().turnover>0;
        System.out.println("PASS shop front sale receipts conserve cash and preserve keeper turnover");

        Settlement seller=village(1),buyer=village(2),control=village(3);
        seller.market.setStock("stone",100);
        var shelves=new StoreCount();
        shelves.opening(Set.of(1L),true,Map.of("stone",100L),seller.market.stockView());
        var route=new Transport.Link(seller.id,buyer.id,8);
        route.built=Transport.Kind.TRAIL;
        Exchange book=observe(seller);
        var gap=new PublicWorks.Gap(Projects.Need.REPAIR,"stone",4);
        assert PublicWorks.buy(book,buyer,seller,shelves,route,gap,List.of(),goods)==null;
        book.act("buyer",200,book.revision,"deposit 200");
        book.act("buyer",0,book.revision,"subscribe 100");
        var filled=new TownTrade.Shipment(seller.id,buyer.id,"grain",8,6.8,0,0,0);
        assert PublicWorks.buy(book,buyer,seller,shelves,route,gap,List.of(filled),goods)==null;
        seller.setKeep("stone",100);
        assert PublicWorks.buy(book,buyer,seller,shelves,route,gap,List.of(),goods)==null;
        seller.setKeep("stone",0);
        Market keeper=new Market(0);
        var original=TownTrade.law();
        try {
            TownTrade.setLaw((a,b)->TownTrade.Terms.CLOSED);
            assert PublicWorks.buy(book,buyer,seller,shelves,route,gap,List.of(),goods)==null;
            TownTrade.setLaw((a,b)->new TownTrade.Terms(1,keeper));
            var c=PublicWorks.buy(book,buyer,seller,shelves,route,gap,List.of(),goods);
            assert c!=null && c.row().units()==5 && keeper.treasury()==5;
            assert shelves.available("stone",100)==95;
            assert seller.market.stock("stone")==95 && buyer.market.stock("stone")==4.25;
            assert seller.market.treasury()+keeper.treasury()+c.book().census()==200;
            assert PublicWorks.buy(c.book().draft(),buyer,seller,shelves,route,gap,List.of(),goods)==null;
            assert shelves.available("stone",100)==95;
            var tag=new net.minecraft.nbt.CompoundTag();
            shelves.write(tag);
            var restored=new StoreCount();
            restored.read(tag);
            assert restored.collect(64,(g,n)->{restored.moved(g,-n);return n;})==5;
            assert restored.collect(64,(g,n)->{throw new AssertionError();})==0;
            assert restored.available("stone",95)==95;
            FinanceStock.apply(restored,seller.market,Map.of("stone",3L));
            FinanceStock.apply(restored,seller.market,Map.of("stone",-2L));
            assert restored.available("stone",95)==95;
            FinanceStock.apply(restored,seller.market,Map.of("stone",-3L));
            assert restored.available("stone",95)==93;
            System.out.println("PASS store survey, real shipment, save/reload, one physical draw, book surplus before shelves");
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
