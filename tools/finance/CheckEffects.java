package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckEffects {
    static Firm start(Exchange b,String name,Trade kind) {
        b.change(name,CASH,41);
        return b.firm(b.found(name,kind,20));
    }
    static long produce(boolean mill,long lots,boolean crew) {
        var b=new Exchange();
        b.day=1;
        var shop=start(b,"p-shop",Trade.SHOP);
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=80;
        m.mill=mill;
        m.stock.putAll(Map.of("produce",lots,"meals",0L));
        m.prices.putAll(Map.of("produce",2L,"meals",9L));
        m.people.add(new MarketDay.Resident("n-crew",0,2,70,crew,"",0));
        long total=b.census()+m.treasury;
        var c=new MarketDay.Conditions(2,90,false,false,1,7);
        m.run(c);
        long meals=m.stock.get("meals");
        assert m.stock.get("produce")==lots-meals;
        assert m.purses.get("n-crew")==meals*2 && shop.wages==meals*2;
        assert shop.fees==meals && shop.inputs==meals*2;
        assert b.census()+m.treasury+m.purses.get("n-crew")==total;
        assert b.bulletin().contains("MILL")==mill;
        String saved=b.save();
        m.run(c);
        assert b.save().equals(saved);
        return meals;
    }
    static void hedge(boolean lean) { hedge(lean,0); }
    static void hedge(boolean lean,int source) {
        var b=new Exchange();
        b.day=1;
        var seller=start(b,"n-grocer",Trade.TRADER);
        var buyer=start(b,"n-cook",Trade.SHOP);
        b.quotes.put("produce",4L);
        b.change(TOWN,"produce",5);
        b.change(seller.key(),"produce",1);
        long total=b.census();
        b.perils.measure(b,Map.of("produce",8.0),Map.of());
        b=b.draft();
        b.day=source==3?3:2;
        b.perils.measure(b,source==4?Map.of():Map.of("produce",source==1 || source==3?4.0:5.0),
            source==2?Map.of("produce",1.2):source==5?Map.of("ore",1.2):Map.of());
        boolean hedged=lean || source==1 || source==2;
        new InstitutionalOrders(b,new MarketDay.Conditions(b.day,85,false,false,1,2),lean).trade();
        var d=b.deals.values().stream().filter(x->x.kind()==Kind.FUTURE).findFirst().orElseThrow();
        assert d.live()==hedged;
        if(hedged) assert d.holder().equals(buyer.key());
        b=b.draft();
        b.day=d.end();
        settle(b);
        assert b.get(buyer.key(),"produce")== (hedged?1:0);
        assert b.get(seller.key(),"produce")== (hedged?0:1);
        assert b.get(TOWN,"produce")==5 && b.census()==total;
        b.audit();
    }
    static void field(String mode) {
        var b=new Exchange();
        b.day=1;
        boolean physical=!mode.equals("local");
        boolean hedge=mode.equals("field") || !physical;
        var trader=start(b,"n-trader",Trade.TRADER);
        var crew=start(b,"n-crew",Trade.VENTURE);
        b.quotes.put("grain",4L);
        b.change(TOWN,"grain",5);
        b.change(trader.key(),"grain",1);
        long total=b.census();
        if(physical) {
            assert !b.harvests.gathered(0,"ore",9);
            assert b.harvests.gathered(0,"grain",3);
            b=b.draft();
            assert b.harvests.gathered(0,"grain",5);
        }
        b.harvests.close(b,physical?Map.of():Map.of("grain",8.0));
        if(physical && !mode.equals("switch") && !mode.equals("missing"))
            assert b.harvests.gathered(1,"grain",mode.equals("stable")?5:4);
        b=b.draft();
        b.day=mode.equals("gap")?3:2;
        b.harvests.close(b,mode.equals("switch") || mode.equals("mixed") || !physical?Map.of("grain",4.0):Map.of());
        assert b.perils.atRisk(b.day,"grain")==hedge && !b.perils.atRisk(b.day,"produce");
        assert b.bulletin().contains("GRAIN")==hedge && !b.bulletin().contains("n-trader");
        new InstitutionalOrders(b,new MarketDay.Conditions(b.day,85,false,false,1,2),false).trade();
        var sale=b.deals.values().stream().filter(d->d.kind()==Kind.FUTURE).findFirst().orElseThrow();
        assert sale.live()==hedge;
        if(hedge) assert sale.holder().equals(crew.key());
        b=b.draft();
        b.day=sale.end();
        settle(b);
        assert b.get(crew.key(),"grain")== (hedge?1:0) && b.get(trader.key(),"grain")== (hedge?0:1);
        assert b.get(TOWN,"grain")==5 && b.census()==total;
        b.audit();
    }
    static void freight() {
        var b=new Exchange();
        b.day=1;
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=40;
        m.stock.put("ore",8L);
        m.freight("ore",5,4.5);
        m.freight("ore",4,3.5);
        m.freight("grain",1,Double.NaN);
        m.run(new MarketDay.Conditions(2,85,false,false,1,3));
        b=b.draft();
        var event=b.perils.filings(2).getLast();
        assert event.cause()==Perils.Cause.FREIGHT && event.lost()==1 && event.paid()==0;
        assert m.stock.get("ore")==8 && b.perils.atRisk(2,"ore") && !b.perils.atRisk(5,"ore");
        assert !b.perils.atRisk(2,"grain");
        b.change(HOARD,CASH,80);
        b.change("n-chief",CASH,41);
        var trader=b.firm(b.found("n-chief",Trade.TRADER,20));
        trader.lastRun=1;
        offer(b,trader.key(),Kind.BOND,CASH,1,10,1,10);
        var loan=b.deals.get(b.next-1);
        assert !Banking.accepts(b,b.firm(1),loan);
        b.day=9;
        assert Banking.accepts(b,b.firm(1),loan);
        b.audit();
    }
    static void proof(boolean npc) {
        var b=new Exchange();
        b.day=2;
        String owner=npc?"n-chief":"p-chief";
        var v=start(b,owner,Trade.VENTURE);
        b.change(HOARD,CASH,40);
        long total=b.census();
        offer(b,HOARD,Kind.POLICY,CASH,1,8,1,5);
        Deal d=b.deals.get(b.next-1);
        take(b,v.key(),d);
        offer(b,HOARD,Kind.POLICY,CASH,1,6,1,6);
        try { take(b,v.key(),b.deals.get(b.next-1)); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert expected.getMessage().contains("one policy"); }
        b.day=3;
        assert Underwriting.hazards(b,28).draw(30)==null;
        assert Perils.record(b,Perils.Cause.BEAST,3,0);
        var cause=Underwriting.hazards(b,28).draw(30);
        assert cause==Underwriting.Cause.BEAST;
        Underwriting.loss(b,v,cause);
        b.day=4;
        Underwriting.loss(b,v,Underwriting.Cause.LEVY);
        b=b.draft();
        assert !b.bulletin().contains("p-chief");
        var snapshot=TradingDesk.view(b,owner,v.id,"Town",0,List.of());
        assert snapshot.reports().stream().anyMatch(line->line.contains("Town watch"));
        assert !snapshot.encode().contains(owner);
        var deed=snapshot.claims().stream().filter(x->x.id()==d.id()).findFirst().orElseThrow();
        assert deed.action().equals("Claim") && deed.terms().contains("Beast raid") && deed.terms().contains("pays "+DeskMoney.amount(8));
        String cmd="manage "+v.id+" "+Products.actions(snapshot,deed).getFirst().verb();
        if(npc) new InstitutionalOrders(b,new MarketDay.Conditions(4,80,false,false,0,7)).trade();
        else {
            var after=b.draft();
            after.act(owner,0,b.revision,cmd);
            assert TradingDesk.review(b,after,owner,cmd,0,0).contains("pays "+DeskMoney.amount(8));
            b=after;
        }
        assert !b.deals.containsKey(d.id()) && b.cash(v.key())==47 && b.census()==total;
        try { b.act(owner,0,b.revision,cmd); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert b.cash(v.key())==47; }
        b=b.draft();
        b.day=10;
        settle(b);
        assert b.census()==total && b.cash(v.key())==47;
    }
    static void late(long day,boolean legacy) {
        var b=new Exchange();
        b.day=2;
        var v=start(b,"p-crew",Trade.VENTURE);
        b.change("p-writer",CASH,12);
        offer(b,"p-writer",Kind.POLICY,CASH,1,8,1,3);
        var d=b.deals.get(b.next-1);
        take(b,v.key(),d);
        b.day=day;
        if(legacy) v.lastLoss=day;
        else Underwriting.loss(b,v,Underwriting.Cause.BEAST);
        b=b.draft();
        b.day=7;
        settle(b);
        assert b.cash(v.key())==(day<5?47:39);
        b.audit();
    }
    static void lenders() {
        for(var cause:List.of(Perils.Cause.PARTITION,Perils.Cause.REVOLT)) {
            var b=new Exchange();
            b.day=1;
            b.change(HOARD,CASH,80);
            offer(b,TOWN,Kind.SOVEREIGN,CASH,1,10,1,12);
            var d=b.deals.get(b.next-1);
            assert Banking.accepts(b,b.firm(1),d);
            assert !Perils.record(b,cause,1,1);
            assert Perils.record(b,cause,1,0) && !Perils.record(b,cause,1,0);
            assert !Banking.accepts(b,b.firm(1),d);
            b=b.draft();
            b.day=8;
            assert Banking.accepts(b,b.firm(1),d);
        }
    }
    static void charter(boolean seeking) {
        var b=new Exchange();
        b.day=1;
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=12;
        if(seeking) offer(b,TOWN,Kind.SOVEREIGN,CASH,1,10,1,6);
        m.people.add(new MarketDay.Resident("n-lender",600,2,90,true,"merchant",0));
        m.run(new MarketDay.Conditions(2,90,false,false,0,1));
        assert m.treasury+m.purses.get("n-lender")+b.census()==612;
        assert m.purses.get("n-lender")>=6;
        if(!seeking) {
            assert b.firms.size()==1 && m.purses.get("n-lender")==600;
            return;
        }
        var bank=b.firms.values().stream().filter(f->f.kind==Trade.BANK).findFirst().orElseThrow();
        assert m.treasury==22 && b.deals.values().stream().anyMatch(d->d.holder().equals(bank.key()) && d.writer().equals(TOWN));
        b=b.draft();
        var next=new MarketDay(b);
        next.treasury=m.treasury;
        next.local=true;
        next.run(new MarketDay.Conditions(7,90,false,false,0,1));
        assert next.treasury==11 && b.firm(bank.id).income==1;
        assert b.census()+next.treasury+m.purses.get("n-lender")==612;
    }
    public static void main(String[] args) {
        charter(false); charter(true);
        System.out.println("PASS no forced charter, advertised debt draws a resident bank, town pays actual principal and interest");
        assert produce(false,3,true)==1 && produce(true,3,true)==2;
        assert produce(true,1,true)==1 && produce(true,3,false)==0;
        System.out.println("PASS mill converts twice the inputs at twice the wages, no production without labour");
        hedge(true); hedge(false);
        for(int source=1;source<=5;source++) hedge(false,source);
        for(String mode:List.of("local","field","mixed","stable","gap","missing","switch")) field(mode);
        System.out.println("PASS completed harvest versus a missing, mixed or changed source, actual grain futures delivery and reload");
        freight();
        System.out.println("PASS measured crop and freight shocks, missing reports, unrelated goods, real futures delivery and trader credit recovery");
        System.out.println("PASS lean crop triggers an otherwise declined physical hedge, settlement and restart");
        proof(true); proof(false);
        late(3,true); late(5,true); late(5,false);
        System.out.println("PASS first loss survives, NPC files and private ticket previews payment, duplicate, late and migration checks");
        lenders();
        System.out.println("PASS partition and revolt suspend then restore local sovereign underwriting");
    }
}
