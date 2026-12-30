package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.CheckStaff.CLERK;

/** Three distinct treasuries. The publisher knows only delivered ordinary mail.
 * The reader gets one observation, never the mine's address or trade terms. */
public final class CheckPress {
    private static final String MINE="secret-diggings",PORT="private-harbour",FARM="private-farm";
    static Exchange mine(long ore) {
        var b=new Exchange();
        b.day=9;
        b.quotes.putAll(Map.of("ore",ore,"grain",16L));
        b.change(HOARD,CASH,10);
        Contracts.offer(b,TOWN,Contracts.Kind.SOVEREIGN,CASH,1,8,1,4);
        return b;
    }
    static Exchange issue(boolean rich,boolean busy,boolean arrived,boolean manual,boolean exposed,int roads,boolean spirit) {
        var b=new Exchange();
        b.day=10;
        var desk=spirit?b.firm(1):start(b,manual?"p-chief":"n-chief",Trade.BANK,20);
        if(spirit) b.change(HOARD,CASH,40);
        if(exposed) b.change(desk.key(),"ore",1);
        if(!rich) desk.reserve=b.cash(desk.key());
        b.dispatches.carry(PORT,MINE,mine(48),10,arrived?2:7,1,false);
        if(manual) {
            String cmd="manage "+desk.id+" staff editor 2";
            var view=TradingDesk.view(b,"p-chief",desk.id,"Pier",0,List.of());
            var hire=Products.staffing(view).stream().filter(row->row.label().equals("Hire Editor")).findFirst().orElseThrow();
            assert hire.instruction(new int[]{2}).equals("staff editor 2");
            var trial=b.draft();
            trial.act("p-chief",0,b.revision,cmd);
            assert TradingDesk.review(b,trial,"p-chief",cmd,0,0).contains("licence");
            assert desk.staff==null;
            b.act("p-chief",0,b.revision,cmd);
        }
        long initial=b.census();
        long balance=b.cash(desk.key());
        MarketDay m=new MarketDay(b);
        m.local=true;
        m.people.add(CLERK);
        if(busy) m.onDuty.add(CLERK.id());
        m.treasury=100;
        m.prices.put("ore",3L);
        Conditions c=new Conditions(11,100,false,false,roads,4);
        m.run(c);
        boolean printed=rich && !busy && arrived && roads>=2 && (manual || exposed);
        assert (desk.shift!=null)==printed:b.save();
        if(printed) {
            assert desk.shift.role()==DeskStaff.Role.EDITOR && desk.wages==1 && desk.fees==1;
            assert DeskStaff.greeting(b,CheckStaff.EMPLOYEE).words().contains("assays");
            // The Hoard may also have posted separately secured expedition and town cover.
            long cover=b.deals.values().stream().filter(d->d.writer().equals(desk.key()) &&
                    (d.kind()==Contracts.Kind.POLICY || d.kind()==Contracts.Kind.CALAMITY))
                .mapToLong(d->b.cash(lock(d.id()))).sum();
            assert desk.staff==null && b.cash(desk.key())+cover==balance+desk.income-2:b.save();
        }
        assert m.purses.get(CLERK.id())==(printed?1:0) && m.treasury==(printed?101:100)-desk.income;
        assert b.census()+m.purses.get(CLERK.id())+m.treasury==initial+100;
        String snapshot=b.save();
        m.run(c);
        assert snapshot.equals(b.save()) && snapshot.equals(b.draft().save());
        String report=b.bulletin();
        for(String secret:List.of(MINE,PORT,"n-chief","p-chief",CLERK.id(),"observed","printed","origin"))
            assert !report.contains(secret):secret;
        return b;
    }
    static void farm(Exchange port,boolean fast,boolean printed,int day) {
        Exchange b=new Exchange();
        b.day=11;
        Firm issuer=start(b,"p-founder",Trade.VENTURE,3);
        b.dispatches.carry(FARM,PORT,port,12,3,1,fast);
        String once=b.save();
        b.dispatches.carry(FARM,PORT,port,12,3,1,fast);
        assert b.save().equals(once);
        var news=b.draft().dispatches;
        boolean delivered=printed && (fast || day>=14);
        assert news.estimate(day,3,false,false)==(delivered?12:3);
        assert news.estimate(day,3,true,false)==(delivered?12:3);
        assert news.price(MINE,"grain",day,true)==0 && !news.hasCredit(MINE,day);
        assert news.offers(MINE,day,true).isEmpty() && news.leak(day)==null;
        List<String> reports=new ArrayList<>();
        news.read(day,reports);
        assert reports.stream().anyMatch(r->r.contains("Daily Assay") && r.contains("day 9") && r.contains("48"))==delivered;
        assert !reports.toString().contains(MINE);
        long initial=b.census();
        var twin=b.draft();
        MarketDay m=morning(b,day);
        morning(twin,day);
        assert b.save().equals(twin.save()) && b.save().equals(b.draft().save());
        assert m.treasury+m.purses.values().stream().mapToLong(Long::longValue).sum()+b.census()==initial+220;
        assert b.get("n-reader","c"+issuer.id)==(delivered?1:0):b.save();
        assert m.purses.get("n-reader")== (delivered?117:120);
        assert m.purses.get("n-miner")== (delivered?1:0);
        assert m.stock.get("grain")== (delivered?0:1);
        assert m.stock.get("ore")== (delivered?5:0):m.stock;
        assert (issuer.lastRun==day)==delivered;
        assert !b.bulletin().contains(MINE) && !b.bulletin().contains(PORT);
        var next=new Exchange();
        next.dispatches.carry("end",FARM,b,day+1,1,1,false);
        assert next.dispatches.estimate(day+1,3,false,false)==3;
    }
    static MarketDay morning(Exchange b,int day) {
        var m=new MarketDay(b);
        m.local=true;
        m.people.add(new Resident("n-reader",120,1,60,true,"trader",2));
        m.onDuty.add("n-reader");
        m.people.add(new Resident("n-miner",0,1,40,true,"miner",1));
        m.stock.putAll(Map.of("grain",1L,"ore",0L));
        m.prices.putAll(Map.of("grain",2L,"ore",3L));
        m.treasury=100;
        m.run(new Conditions(day,100,false,false,1,4));
        return m;
    }
    static void boundaries(Exchange port) {
        Exchange b=new Exchange();
        b.day=12;
        var d=b.dispatches;
        d.carry(FARM,PORT,port,12,1,1,true);
        d.carry(FARM,MINE,mine(48),12,8,1,false);
        assert d.leak(12)==null;
        d.carry(FARM,"second-road",port,12,1,1,false);
        assert d.estimate(12,3,true,false)==10 && d.estimate(17,3,false,false)==10;
        assert d.estimate(20,3,false,false)==3;
        var update=mine(24);
        update.day=12;
        d.carry(FARM,MINE,update,13,1,1,false);
        assert d.estimate(13,3,false,false)==6;
        var back=new Exchange();
        back.dispatches.carry(MINE,PORT,port,12,2,1,true);
        assert back.dispatches.estimate(12,3,false,false)==3;
        var old=b.save();
        String legacy=new Exchange().save().replace("\"paper\":{\"copies\":[]},","");
        assert !legacy.contains("\"paper\"");
        Exchange.load(legacy).audit();
        CheckStaff.refuse(()->Exchange.load(old.replace("\"printed\":11","\"printed\":9")));
    }
    static void editor(Exchange port) {
        var b=port.draft();
        var desk=b.firm(2);
        long before=b.cash(desk.key());
        b.change("p-bard",CASH,8);
        b.dispatches.rumour(b,"p-bard",240);
        b.day=12;
        assert !b.dispatches.publish(b,desk,1,2);
        assert b.cash(desk.key())==before;
        var hazard=mine(48);
        hazard.firm(1).lastLoss=9;
        var road=new Exchange();
        road.dispatches.carry(FARM,MINE,hazard,10,3,1,false);
        assert road.dispatches.estimate(12,4,false,false)==9;
        assert road.dispatches.estimate(20,4,false,false)==4;
    }
    static void seal(Exchange port) {
        var b=new Exchange();
        b.day=11;
        b.change("p-reader",CASH,8);
        b.change(HOARD,CASH,24);
        start(b,"n-broker",Trade.BROKER,15);
        b.dispatches.carry(FARM,MINE,mine(48),10,8,1,false);
        b.intelligence.subscribe(b,"p-reader");
        assert b.cash("p-reader")==0;
        b.dispatches.carry(FARM,PORT,port,12,2,1,false);
        b.day=12;
        b.intelligence.dawn(b);
        assert b.cash("p-reader")==0;
        b=b.draft();
        b.day=13;
        b.intelligence.dawn(b);
        assert b.cash("p-reader")==6 && b.cash(TOWN)==0;
        b.audit();
    }
    public static void main(String[] args) {
        Exchange port=issue(true,false,true,false,true,2,false);
        issue(true,false,true,false,true,2,true);
        issue(true,false,true,true,false,2,false);
        issue(true,true,true,false,true,2,false);
        issue(true,false,true,false,true,1,false);
        issue(true,false,true,false,false,2,false);
        issue(true,false,false,false,true,2,false);
        System.out.println("PASS paid Editor at rival and spirit desks, director form, absent exposure, thin route, unavailable labour and sealed mail");
        var poor=issue(false,false,true,false,true,2,false);
        farm(poor,false,false,14);
        farm(port,false,true,13);
        farm(port,false,true,14);
        farm(port,true,true,12);
        System.out.println("PASS paid second road changes household subscription, wages, grain and ore, no duplicate or remote trading rights");
        boundaries(port);
        editor(port);
        seal(port);
        System.out.println("PASS deduplicated direct and reprinted observations, expiry, early public release of a numbered seal and save recovery");
        if(List.of(args).contains("--export")) System.out.println("PRESS "+port.bulletin());
    }
}
