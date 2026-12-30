package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

public final class CheckControl {
    static int found(Exchange b,String who,Trade kind,long price) {
        b.change(who,CASH,2*price+1);
        return b.found(who,kind,price);
    }
    static MarketDay mill(Exchange b,long price,long bid) {
        MarketDay m=new MarketDay(b);
        m.local=true;
        m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        m.prices.putAll(Map.of("ore",price,"ingots",bid));
        m.people.add(new Resident("n-smith",0,2,80,true,"smith",0));
        m.treasury=100;
        return m;
    }
    static Conditions day(long n) { return new Conditions(n,90,false,false,1,4); }
    static Exchange business() {
        var b=new Exchange();
        b.day=1;
        found(b,"p-original",Trade.FACTORY,5);
        var m=mill(b,5,14);
        m.run(day(2));
        assert b.cash("f2")==16 && b.firm(2).earnings()==6;
        return b;
    }
    static String acquisition(long price) {
        var b=business();
        int id=found(b,"n-chair",Trade.CORPORATION,price);
        String firm="f"+id;
        var m=mill(b,15,26);
        long total=b.census()+100;
        m.run(day(3));
        boolean acquired=price==18;
        assert b.manages("n-chair",2)==acquired && b.manages("p-original",2)!=acquired;
        assert b.cash(firm)==2*price-(acquired?15:0);
        assert b.get(firm,"c2")== (acquired?3:0) && b.get("p-original","c2")==2;
        assert m.stock.get("ingots")== (acquired?1:0) && m.purses.get("n-smith")== (acquired?2:0);
        assert total==b.census()+m.treasury+m.purses.get("n-smith");
        var copy=b.draft();
        assert copy.manages("n-chair",2)==acquired;
        m.run(day(3));
        assert copy.save().equals(b.save());
        assert b.bulletin().contains("\"parent\":"+id)==acquired;
        assert !b.bulletin().contains("n-chair") && !b.bulletin().contains("p-original");
        return b.bulletin();
    }
    static void player() {
        var b=business();
        int id=found(b,"p-chair",Trade.CORPORATION,18);
        String command="manage "+id+" ";
        b.act("p-chair",0,b.revision,command+"buy c2 3 5");
        mill(b,15,26).run(day(3));
        assert !b.manages("p-chair",2);
        String vote=command+"elect 2";
        var before=b.draft();
        b.act("p-chair",0,b.revision,vote);
        String preview=TradingDesk.review(before,b,"p-chair",vote,0,0);
        assert preview.contains("3 of 5") && preview.contains("Replaces");
        assert b.manages("p-chair",2) && !b.manages("p-original",2);
        var s=TradingDesk.view(b,"p-chair",id,"Mill",0,List.of());
        assert s.stocks().stream().anyMatch(i->i.asset().equals("c2") && i.name().contains("Board #"+id));
        int second=found(b,"p-other",Trade.CORPORATION,2);
        b.order("f"+id,"c"+second,true,3,2);
        try {
            b.act("p-chair",0,b.revision,command+"elect "+second);
            throw new AssertionError("Nested control");
        } catch(IllegalArgumentException expected) { assert expected.getMessage().contains("holding corporation"); }
    }
    static void resale() {
        var b=business();
        int id=found(b,"n-chair",Trade.CORPORATION,18);
        b.order("p-original","c2",false,2,4);
        long cash=b.cash("f2");
        CorporateControl.invest(b);
        assert b.manages("n-chair",2) && b.cash("p-original")==8 && b.cash("f2")==cash;
        assert b.issued("c2")==2 && !b.tape.getLast().primary();
        b.audit();
    }
    static void founder() {
        var b=business();
        int id=found(b,"p-other",Trade.FACTORY,5);
        var m=mill(b,5,14);
        m.people.add(new Resident("n-labour",0,2,70,true,"smith",0));
        m.stock.put("ore",2L);
        m.run(day(3));
        assert b.firm(id).earnings()>0;
        var buyer=mill(b,5,14);
        for(int i=0;i<4;i++) buyer.people.add(new Resident("n-idle"+i,0,1,50,false,"",0));
        var p=new Resident("n-merchant",300,2,90,true,"merchant",0);
        buyer.households.temperament(p.id(),10);
        while(buyer.households.risk(p)<25) p=new Resident(p.id(),300,2,90,true,"merchant",p.regard()+1);
        buyer.people.add(p);
        buyer.run(day(4));
        var office=b.firms.values().stream().filter(f->f.kind==Trade.CORPORATION).findFirst().orElseThrow();
        assert office.director.equals("n-merchant") && buyer.purses.get("n-merchant")>=6;
        assert b.firms.values().stream().filter(f->f.director.equals(office.key())).count()==1;
    }
    static void lender(boolean stale) {
        Exchange b=new Exchange();
        b.day=1;
        int bank=found(b,"p-banker",Trade.BANK,5);
        int firm=found(b,"n-chair",Trade.FACTORY,5);
        String key="f"+bank,borrower="f"+firm;
        b.branches.mandate(b,b.firm(bank),2);
        Contracts.offer(b,borrower,Contracts.Kind.BOND,CASH,1,3,2,1);
        int id=b.next-1;
        Contracts.take(b,key,b.deals.get(id));
        b.day=2;
        Contracts.settle(b);
        assert b.firm(bank).earnings()==2 && b.cash(key)==12;
        if(stale) b.day=10;
        int parent=found(b,"n-chair",Trade.CORPORATION,18);
        long census=b.census();
        CorporateControl.invest(b);
        assert b.manages("n-chair",bank)!=stale && b.census()==census;
        assert b.branches.statement(bank).isEmpty()!=stale;
        assert b.cash(key)==(stale?12:27);
        if(stale) return;
        b.firm(firm).lastRun=2;
        Contracts.offer(b,borrower,Contracts.Kind.BOND,CASH,1,2,1,7);
        var request=b.deals.get(b.next-1);
        assert !Banking.accepts(b,b.firm(bank),request);
        b.branches.mandate(b,b.firm(bank),2);
        b.change("p-dissident",CASH,54);
        b.order("p-dissident","c"+parent,true,3,18);
        b.elect("p-dissident",b.firm(parent),"p-dissident");
        assert b.branches.statement(bank).isEmpty() && b.manages("p-dissident",bank);
        assert Banking.accepts(b,b.firm(bank),request);
        b.audit();
    }
    public static void main(String[] args) {
        String filing=acquisition(18);
        acquisition(14);
        if(args.length>0) System.out.println("GROUP "+filing);
        System.out.println("PASS priced controlling issue funds the second shift, capped control stays idle, replay and privacy");
        player();
        System.out.println("PASS explicit player board vote, priced preview, director access and nested control refusal");
        resale();
        System.out.println("PASS secondary control pays seller and leaves operating cash and issued denominator unchanged");
        var b=business();
        b.firm(2).director="n-chair";
        found(b,"n-chair",Trade.CORPORATION,18);
        CorporateControl.invest(b);
        assert b.issued("c2")==2;
        System.out.println("PASS related-party block refused");
        lender(false);
        lender(true);
        System.out.println("PASS paid bank loan attracts new control, stale receipt refused, conflicts and inherited mandates checked");
        founder();
        System.out.println("PASS resident merchant founds a corporation from household surplus and buys one profitable operation");
    }
}
