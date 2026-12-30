package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckHire {
    private static void shift(String test,boolean export) {
        boolean resident=test.equals("resident"),hire=resident || test.equals("hired");
        String who=resident?"n-owner":"p-owner";
        var b=new Exchange();
        b.day=1;
        b.change(who,CASH,41);
        b.found(who,Trade.FACTORY,20);
        if(!resident) {
            var s=TradingDesk.view(b,who,2,"Mill",0,List.of());
            String request=CheckDesk.defaults(Products.create(s,"c2").stream()
                .filter(f->f.label().equals("Hire Evening Crew")).findFirst().orElseThrow());
            var old=b.draft();
            String action="manage 2 "+request;
            b.act(who,0,b.revision,action);
            assert TradingDesk.review(old,b,who,action,0,0).contains("up to "+DeskMoney.amount(10));
            if(test.equals("cancelled")) b.act(who,0,b.revision,"manage 2 unhire now");
            if(test.equals("new chief")) b.firm(2).director="p-next";
        }
        b=b.draft();
        var m=new MarketDay(b);
        m.local=true;
        m.workshops=test.equals("no room")?0:1;
        m.treasury=100;
        m.stock.putAll(Map.of("ore",2L,"ingots",0L));
        m.prices.putAll(Map.of("ore",5L,"ingots",test.equals("low bid")?8L:13L));
        m.people.add(new MarketDay.Resident("n-smith",0,2,80,true,"smith",0));
        m.people.add(new MarketDay.Resident("n-alt",0,test.equals("expensive")?5:2,80,!test.equals("hungry"),"",0));
        if(test.equals("busy")) m.onDuty.add("n-alt");
        long money=b.census()+m.treasury;
        var day=new MarketDay.Conditions(test.equals("expired")?9:2,90,false,false,1,4);
        m.run(day);
        assert m.stock.get("ore")== (hire?0:1) && m.stock.get("ingots")== (hire?2:1):test;
        assert m.purses.get("n-alt")== (hire?2:0) && m.purses.get("n-smith")==2;
        assert b.firm(2).news==News.EVENING==hire;
        if(hire) {
            assert b.firm(2).hire==null && b.firm(2).earnings()==10;
            assert b.cash(HOARD)==2 && m.treasury==85;
        }
        assert b.census()+m.treasury+(hire?4:2)==money;
        String save=b.save();
        m.run(day);
        assert save.equals(b.save()) && b.draft().save().equals(save);
        assert !b.bulletin().contains("n-alt") && !b.bulletin().contains(who);
        if(export) System.out.println("HIRE "+b.bulletin());
    }
    public static void main(String[] args) {
        for(String test:List.of("hired","cancelled","expired","busy","no room","new chief","expensive","low bid","hungry"))
            shift(test,false);
        System.out.println("PASS graphical workshop cap, room availability, cancellation, late filling, authority and idle crew");
        shift("resident",args.length>0);
        System.out.println("PASS resident rents a surveyed evening workshop, pays a second worker and doubles the ingots");
    }
}
