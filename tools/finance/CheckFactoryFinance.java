package com.cybersicilian.exile_commons.finance;

import com.google.gson.JsonParser;
import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

/** P01 preflight. Two actual account ledgers on both sides of an unsecured
 * charter bond. The road probe replaces the fixed prices with a real market.
 * Neither is an in-game receipt. */
public final class CheckFactoryFinance {
    public static final String OWNER="p-owner",LENDER="p-subscriber",WORKER="n-free",ROSTER="n-roster",FACTORY="f2";
    private static long sign(Exchange b,String actor,long ledger,String order) {
        var copy=b.draft();
        long next=copy.act(actor,ledger,b.revision,order);
        String review=TradingDesk.review(b,copy,actor,order,ledger,next);
        assert !review.contains(LENDER) && !review.contains(OWNER);
        long actual=b.act(actor,ledger,b.revision,order);
        assert actual==next && b.save().equals(copy.save());
        return actual;
    }
    public static Exchange factory(boolean funded,int term) {
        var b=new Exchange();
        b.day=6;
        long owner=sign(b,OWNER,3,"deposit 3");
        long lender=sign(b,LENDER,16,"deposit 15");
        assert lender==1 && owner==0 && b.census()==18;
        sign(b,OWNER,owner,"found factory 1");
        sign(b,OWNER,owner,"retain 2");
        for(var o:List.copyOf(b.orders.values())) {
            assert o.who().equals(FACTORY);
            sign(b,OWNER,owner,"manage 2 cancel "+o.id());
        }
        assert b.cash(HOARD)==1 && b.cash(FACTORY)==2 && b.orders.isEmpty();
        assert Banking.liquid(b,b.firm(2))==0;
        var id=b.next;
        var state=TradingDesk.view(b,OWNER,2,"Alderwick",owner,List.of());
        var form=Products.create(state,"c2").stream().filter(f->f.verb().equals("offer bond")).findFirst().orElseThrow();
        sign(b,OWNER,0,"manage 2 "+form.instruction(new int[]{0,1,16,1,term}));
        var offer=TradingDesk.view(b,LENDER,0,"Alderwick",lender,List.of()).claims().getFirst();
        assert !offer.live() && offer.id()==id && offer.action().equals("Take");
        String instruction=offer.instruction(),saved=b.save();
        try { b.draft().act(LENDER,lender,b.revision,instruction); throw new AssertionError("Borrowed a bead from nowhere"); }
        catch(IllegalArgumentException ex) { assert ex.getMessage().equals("Insufficient free beads"):ex; }
        assert b.save().equals(saved) && b.cash(LENDER)==15 && b.cash(lock(id))==0;
        lender=sign(b,LENDER,lender,"deposit 1");
        assert lender==0 && b.census()==19;
        if(funded) {
            long rev=b.revision;
            sign(b,LENDER,lender,instruction);
            assert b.cash(LENDER)==0 && b.cash(FACTORY)==18;
            assert b.statements.get(FACTORY).stream().anyMatch(s->s.contains(amount(16)+" received"));
            assert b.statements.get(LENDER).stream().anyMatch(s->s.contains(amount(16)+" advanced"));
            var fresh=b.draft();
            try { fresh.act(LENDER,0,rev,instruction); throw new AssertionError("Replayed an old signature"); }
            catch(IllegalArgumentException ex) { assert ex.getMessage().contains("book changed"); }
            assert fresh.save().equals(b.save());
            try { fresh.act(LENDER,0,fresh.revision,instruction); throw new AssertionError("Took a signed deed twice"); }
            catch(IllegalArgumentException ex) { assert ex.getMessage().contains("Unavailable"); }
            assert fresh.save().equals(b.save());
        }
        assert b.get(lock(id),CASH)==0 && b.census()==19;
        return b.draft();
    }
    public static MarketDay hiring(Exchange b,long treasury,long purse) {
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=treasury;
        m.people.add(new MarketDay.Resident(ROSTER,0,1,40,true,"smith",0));
        m.people.add(new MarketDay.Resident(WORKER,purse,1,40,true,"",0));
        m.onDuty.add(ROSTER);
        return m;
    }
    public static void close(Exchange b,MarketDay market,int day) {
        var c=new MarketDay.Conditions(day,95,false,false,1,897L);
        market.run(c);
        String save=b.save();
        var purse=Map.copyOf(market.purses);
        var stores=Map.copyOf(market.stock);
        long cash=market.treasury;
        market.run(c);
        assert market.purses.equals(purse) && market.stock.equals(stores) && market.treasury==cash;
        assert b.save().equals(save) && b.draft().save().equals(save);
        assert market.purses.get(ROSTER)==0;
    }
    private static Exchange shift(boolean funded,int term,boolean idle,long available) {
        var b=factory(funded,term);
        var m=hiring(b,500,0);
        if(!idle) m.onDuty.add(WORKER);
        m.prices.putAll(Map.of("ore",8L,"ingots",21L));
        m.stock.putAll(Map.of("ore",available,"ingots",0L));
        close(b,m,7);
        assert m.treasury+b.census()+m.purses.get(WORKER)==519;
        boolean worked=funded && term>=3 && idle && available>0;
        assert m.stock.get("ore")==available-(worked?1:0) && m.stock.get("ingots")== (worked?1:0);
        assert m.purses.get(WORKER)==(worked?1:0) && b.cash(HOARD)==(worked?2:1);
        assert b.cash(FACTORY)==(worked?29:funded?18:2);
        assert m.treasury==(worked?487:500);
        assert (b.firm(2).batch!=null)==worked;
        return b;
    }
    public static Exchange mature(Exchange b,long treasury,long purse) {
        for(int day=8;day<=9;day++) {
            b=b.draft();
            var m=hiring(b,treasury,purse);
            close(b,m,day);
            assert b.cash(LENDER)==(day==9?17:0);
            assert m.treasury==treasury && m.purses.get(WORKER)==purse;
        }
        assert b.deals.isEmpty() && b.statements.get(LENDER).stream().anyMatch(s->
            s.contains("Day 9") && s.contains("repaid "+amount(17)));
        return b;
    }
    public static void main(String[] args) {
        shift(false,3,true,1);
        shift(true,2,true,1);
        shift(true,3,false,1);
        shift(true,3,true,0);
        System.out.println("PASS insufficient vault, same-day replay, unfunded shift, next-day creditor priority, occupied worker and protected ore");
        var b=shift(true,3,true,1);
        assert b.firm(2).batch.equals(new ShiftReceipt(7,1,1,8,1,1,21,0));
        var stock=TradingDesk.read(TradingDesk.view(b,OWNER,2,"Alderwick",0,List.of()).encode()).stocks()
            .stream().filter(s->s.asset().equals("c2")).findFirst().orElseThrow();
        assert stock.batch().net()==11 && stock.batch().detail(stock.kind()).contains("1 ore → 1 ingot");
        var json=JsonParser.parseString(b.save()).getAsJsonObject();
        var factory=json.getAsJsonObject("firms").getAsJsonObject("2");
        var receipt=factory.getAsJsonObject("batch");
        receipt.addProperty("wages",2);
        try { Exchange.load(json.toString()); throw new AssertionError("Invented wage"); }
        catch(IllegalArgumentException ex) { assert ex.getMessage().contains("shift receipt"); }
        factory.remove("batch");
        var prior=Exchange.load(json.toString());
        assert prior.firm(2).batch==null && prior.cash(FACTORY)==29 && prior.census()==b.census();
        var finalBook=mature(b,487,1);
        assert finalBook.cash(FACTORY)==12 && finalBook.cash(HOARD)==2 && finalBook.census()==31;
        assert finalBook.save().equals(mature(shift(true,3,true,1),487,1).save());
        assert !finalBook.bulletin().contains(WORKER) && !finalBook.bulletin().contains(LENDER);
        System.out.println("PASS three-day 16+1 bond funds ore, one wage and one clearing fee, 21 gross, 11 cash margin, payoff once, census 519");
        if(args.length>0) System.out.println("FACTORY "+finalBook.bulletin());
    }
}
