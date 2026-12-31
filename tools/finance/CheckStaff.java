package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.DeskStaff.Role.*;

public final class CheckStaff {
    static final UUID EMPLOYEE=new UUID(27,191);
    static final Resident CLERK=new Resident("n"+EMPLOYEE,0,1,63,true,"merchant",2);
    static final Resident SMITH=new Resident("n-smith",0,2,41,true,"smith",0);
    static Exchange town() { Exchange b=new Exchange(); b.day=10; return b; }
    static Conditions morning(long day) { return new Conditions(day,90,false,false,1,44); }
    static MarketDay day(Exchange b,boolean busy,boolean mill) {
        long supply=b.census()+100;
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=100;
        m.people.add(CLERK);
        if(busy) m.onDuty.add(CLERK.id());
        if(mill) {
            m.people.add(SMITH);
            m.prices.putAll(Map.of("ore",5L,"ingots",16L));
            m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        }
        m.run(morning(11));
        assert b.census()+m.treasury+m.purses.values().stream().mapToLong(Long::longValue).sum()==supply;
        String save=b.save();
        m.run(morning(11));
        assert b.save().equals(save);
        assert Exchange.load(save).save().equals(save);
        return m;
    }
    static String work(Exchange b,Firm desk) {
        return TradingDesk.view(b,desk.director,desk.id,"Harbour",0,List.of()).encode();
    }
    static void refuse(Runnable r) {
        try { r.run(); throw new AssertionError("forbidden action"); }
        catch(IllegalArgumentException e) { }
    }
    static String subscription(boolean busy,boolean tight,boolean related,boolean spirit) {
        var b=town();
        var bank=spirit?b.firm(1):start(b,"n-chief",Trade.BANK,25);
        if(spirit) b.change(HOARD,CASH,50);
        if(tight) bank.reserve=b.cash(bank.key());
        var issuer=start(b,related?"n-chief":"p-issuer",Trade.FACTORY,3);
        var twin=b.draft();
        var m=day(b,busy,true);
        day(twin,busy,true);
        assert b.save().equals(twin.save());
        boolean placed=!busy && !tight && !related;
        assert m.purses.get(CLERK.id())==(placed?1:0):m.purses;
        assert m.purses.get(SMITH.id())==(placed?2:0):m.purses;
        assert m.stock.get("ingots")== (placed?1:0) && m.stock.get("ore")== (placed?0:1);
        assert bank.wages==(placed?1:0);
        assert b.get(bank.key(),"c"+issuer.id)==(placed?2:0);
        if(placed) {
            assert bank.shift.role()==UNDERWRITER && issuer.lastRun==11 && issuer.wages==2;
            assert bank.clerk.equals(CLERK.id()) && issuer.clerk.equals(SMITH.id());
            assert b.statements.get(issuer.key()).stream().anyMatch(x->x.contains("6 paid for 2"));
            assert Gazette.reports(b).stream().anyMatch(x->x.contains("Underwriter"));
            var greeting=DeskStaff.greeting(b,EMPLOYEE);
            assert greeting.office()==bank.id && greeting.title().equals("Underwriter");
            assert DeskStaff.greeting(b,new UUID(0,0))==null;
            var visit=new TradingDesk.Visit(greeting,List.of(),0);
            var at=TradingDesk.view(b,"p-customer",0,"Harbour",0,List.of(),0,false,"",visit);
            assert at.stocks().get(visit.initial(at.stocks())).asset().equals("c"+bank.id);
            assert at.reports().getFirst().contains("prospectus") && !at.encode().contains(EMPLOYEE.toString());
            twin.day++;
            assert DeskStaff.greeting(twin,EMPLOYEE)==null;
        }
        String report=b.bulletin();
        assert !report.contains("n-chief") && !report.contains(EMPLOYEE.toString()) && !report.contains("p-issuer");
        return report;
    }
    static void secondOfficer(boolean busy,boolean fails) {
        Exchange b=town();
        var bank=start(b,"n-banker",Trade.BANK,40);
        var plants=List.of(start(b,"p-baker",Trade.SHOP,20),start(b,"p-miller",Trade.WORKSHOP,20));
        for(var plant:plants) {
            plant.lastRun=9;
            offer(b,plant.key(),Kind.BOND,CASH,1,6,2,4);
        }
        var m=day(b,busy,false);
        assert b.deals.values().stream().filter(d->d.kind()==Kind.BOND && d.live()).count()==(busy?1:2);
        assert m.purses.get(CLERK.id())==(busy?0:1) && (busy?bank.shift==null:bank.shift.role()==BANKER);
        if(busy) return;
        long sum=b.census();
        var debtor=plants.getLast();
        if(fails) b.pay(debtor.key(),TOWN,b.cash(debtor.key()));
        long capital=b.cash(bank.key());
        b.day=14;
        settle(b);
        assert b.census()==sum && debtor.failed==fails;
        assert b.cash(bank.key())==capital+(fails?8:16);
        assert bank.events.stream().anyMatch(e->e.result()==(fails?BranchRecord.Result.DEFAULT:BranchRecord.Result.REPAID));
        b.audit();
    }
    static void spread(boolean busy,int bid,boolean insider) {
        Exchange b=town();
        Firm desk=start(b,"n-bursar",Trade.EXCHANGE,30);
        b.change("p-merchant",CASH,100);
        var shop=b.firm(b.found("p-merchant",Trade.SHOP,4,desk.id));
        String a="c"+shop.id;
        b.order("p-merchant",a,false,1,3,desk.id);
        b.change("p-visitor",CASH,100);
        String buyer=insider?"p-merchant":"p-visitor";
        b.order(buyer,a,true,1,bid,1);
        long purse=b.cash(desk.key()),before=desk.earnings();
        long fees=b.firm(1).commissions;
        var m=day(b,busy,false);
        boolean placed=!busy && bid>4 && !insider;
        assert b.get("p-visitor",a)==(placed?1:0) && b.get(desk.key(),a)==0;
        assert b.cash(desk.key())-purse==(placed?bid-bid/20-4:0);
        assert before==1 && desk.earnings()-before==b.cash(desk.key())-purse;
        assert b.firm(1).commissions==fees+(placed?bid/20:0);
        assert m.purses.get(CLERK.id())==(placed?1:0);
        assert placed?desk.shift.role()==BROKER:desk.shift==null;
    }
    static void analysis(boolean recent,boolean profitable) {
        Exchange b=town();
        var desk=start(b,"n-investor",Trade.BANK,30);
        var shop=start(b,"p-owner",Trade.SHOP,20);
        if(profitable) {
            b.change("p-customer",CASH,8);
            b.pay("p-customer",shop.key(),8);
            income(b,shop.key(),8);
        }
        shop.lastRun=recent?9:1;
        long before=b.cash(shop.key());
        b.order("p-owner","c"+shop.id,false,1,4);
        var m=day(b,false,false);
        boolean purchased=recent && profitable;
        assert m.purses.get(CLERK.id())==(purchased?1:0);
        assert purchased?desk.shift.role()==ANALYST:desk.shift==null;
        assert b.cash(shop.key())==before && b.cash("p-owner")==(purchased?4:0);
    }
    static void managed() {
        Exchange b=town();
        var desk=start(b,"p-president",Trade.BANK,25);
        var mill=start(b,"p-smith",Trade.FACTORY,3);
        var s=TradingDesk.read(work(b,desk));
        var forms=Products.staffing(s);
        assert forms.size()==5 && s.assignment()==null;
        var hire=forms.stream().filter(f->f.label().equals("Hire Underwriter")).findFirst().orElseThrow();
        String prefix="manage "+desk.id+" ";
        String order=prefix+hire.instruction(new int[]{7});
        refuse(()->b.draft().act("p-stranger",0,b.revision,order));
        refuse(()->b.draft().act("p-smith",0,b.revision,"manage "+mill.id+" staff broker 8"));
        refuse(()->b.draft().act("p-president",0,b.revision,"staff broker 8"));
        refuse(()->b.draft().act("p-president",0,b.revision,prefix+"staff broker 1"));
        Exchange signed=b.draft();
        signed.act("p-president",0,b.revision,order);
        String quote=TradingDesk.review(b,signed,"p-president",order,0,0);
        assert quote.contains(DeskMoney.amount(7)+" including wages") && quote.contains("worthless") && quote.contains("day 17"):quote;
        assert b.census()==signed.census();
        var next=TradingDesk.read(work(signed,desk));
        assert next.assignment().limit()==7 && Products.staffing(next).size()==1;
        assert !TradingDesk.view(signed,"p-other",0,"Harbour",0,List.of()).encode().contains("assignment");
        String cancel=prefix+Products.staffing(next).getFirst().instruction(new int[]{});
        var cancelled=signed.draft();
        cancelled.act("p-president",0,signed.revision,cancel);
        assert cancelled.firm(desk.id).staff==null && day(cancelled,false,true).stock.get("ingots")==0;
        var revoked=signed.draft();
        CorporateControl.revoke(revoked,revoked.firm(desk.id));
        assert revoked.firm(desk.id).staff==null;
        var expired=signed.draft();
        new MarketDay(expired).run(morning(18));
        assert expired.firm(desk.id).staff==null;
        var small=b.draft();
        small.act("p-president",0,b.revision,prefix+"staff underwriter 6");
        assert day(small,false,true).stock.get("ingots")==0 && small.firm(desk.id).staff!=null;
        assert day(signed,false,true).stock.get("ingots")==1;
        assert signed.firm(desk.id).staff==null && signed.firm(desk.id).shift.role()==UNDERWRITER;
        refuse(()->signed.draft().act("p-president",0,signed.revision,cancel));
    }
    public static void main(String[] args) {
        String record=subscription(false,false,false,false);
        subscription(true,false,false,false);
        subscription(false,true,false,false);
        subscription(false,false,true,false);
        subscription(false,false,false,true);
        System.out.println("PASS paid Hoard and competitor underwriting funds real shifts, same clerk busy, related, reserved, replay and save controls");
        secondOfficer(false,false);
        secondOfficer(false,true);
        secondOfficer(true,false);
        System.out.println("PASS paid second banker screens an independent second firm through repayment and default");
        spread(false,42,false);
        spread(true,42,false);
        spread(false,4,false);
        spread(false,42,true);
        System.out.println("PASS paid broker clears real directed quotes after commission and wages, no insider or uneconomic match");
        analysis(true,true);
        analysis(false,true);
        analysis(true,false);
        System.out.println("PASS analyst buys the secondary share from surplus and recent work, no proceeds to issuer, stale and losing refused");
        managed();
        System.out.println("PASS graphical staffing, issuance cap includes wages, cancellation, authority change, expiry and private approval");
        if(args.length>0) System.out.println("STAFF "+record);
    }
}
