package com.cybersicilian.exile_commons.finance;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.economy.trade.*;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.*;

public class SeaPassageCheck {
    static final CommodityRegistry GOODS=CommodityRegistry.defaults();
    record Report(long bought,long treasury,double grain,long tab,long claim) {}
    static Report voyage(boolean sea,boolean surveyed,boolean storm,long seed,long purse,boolean insured) {
        var a=new TownTrade.Stall(new UUID(12,5),new Market(0),c->Market.target(c,3,0));
        var b=new TownTrade.Stall(new UUID(6,17),new Market(purse),c->Market.target(c,10,0));
        a.market().setStock("grain",1000);
        var link=new Transport.Link(a.id(),b.id(),300);
        link.built=Transport.Kind.RIVER; link.sea=sea; link.surveyed=surveyed;
        var x=insured?CheckMarine.book():new Exchange();
        long reserve=x.cash(Exchange.TOWN);
        var m=new MarketDay(x);
        m.local=true;
        var loads=SeaPassage.haul(link,a,b,GOODS,TownTrade.Law.FREE,5,seed,storm);
        assert !loads.isEmpty();
        double expected=0;
        for(var d:loads) {
            assert d.to().equals(b.id()) && d.commodity().equals("grain");
            m.freight(d.commodity(),d.units(),d.received());
            if(d.sea()) m.invoice(d.paid(),d.owed(),d.wrecked());
            expected+=d.received();
        }
        assert Math.abs(b.market().stock("grain")-expected)<1e-7 && a.market().treasury()+b.market().treasury()==purse;
        m.treasury=b.market().treasury();
        m.run(CheckControl.day(5));
        return new Report(a.market().treasury(),b.market().treasury(),expected,Math.abs(link.owed),
                m.treasury-reserve-b.market().treasury());
    }
    public static void main(String[] args) {
        Market.setPriceLevel(1);
        long seed=0;
        while(seed<300 && voyage(true,true,true,seed,1000,false).grain()>0) seed++;
        assert seed<300;
        var lost=voyage(true,true,true,seed,1000,true);
        var naked=voyage(true,true,true,seed,1000,false);
        var calm=voyage(true,true,false,seed,1000,true);
        var tab=voyage(true,true,true,seed,0,true);
        assert lost.bought()==calm.bought() && lost.bought()>0 && lost.grain()==0 && calm.grain()>0;
        assert lost.claim()==Math.min(24,lost.bought()) && naked.claim()==0 && calm.claim()==0;
        assert tab.tab()>0 && tab.bought()==0 && tab.claim()==0 && tab.grain()==0;
        assert voyage(false,true,true,seed,1000,true).equals(calm);
        assert voyage(true,false,true,seed,1000,true).equals(calm);
        assert voyage(true,true,true,seed,1000,true).equals(lost);
        System.out.println("PASS TownTrade sea freight, matched weather, credit debts preserved, independent cover and inland and survey controls");
    }
}
