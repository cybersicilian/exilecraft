package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Standalone Java 21 acceptance probe. Run with -ea and Gson. */
public final class CheckFinance {
    static Exchange b;
    static final String A="player", B="n-resident", D="director";
    static void reset() {
        b=new Exchange(); b.day=1;
        for(String w:List.of(A,B,D)) assert b.act(w,100,b.revision,"deposit 100")==0;
        trade(D,"found venture 2");
    }
    static void trade(String who,String action) {
        Exchange draft=b.draft();
        draft.act(who,0,b.revision,action);
        b=draft;
        assert b.census()==300;
    }
    static void reject(Runnable r) {
        try { r.run(); throw new AssertionError("accepted"); }
        catch(IllegalArgumentException|ArithmeticException expected) { }
    }
    static void mature() { b.day+=5; settle(b); b.audit(); assert b.census()==300; }
    static void sign(String terms) {
        trade(A,"offer "+terms);
        trade(B,"take "+(b.next-1));
    }
    static void orders() {
        reset();
        String unchanged=b.save();
        reject(()->trade(A,"buy c2 100 2"));
        assert unchanged.equals(b.save());
        long rev=b.revision;
        trade(A,"buy c2 5 3");
        reject(()->b.draft().act(A,0,rev,"buy c2 5 3"));
        assert b.cash("f2")==14 && b.cash(A)==90 && b.get(A,"c2")==5;
        trade(B,"buy c2 3 2");
        trade(A,"sell c2 2 4");
        int id=b.next-1;
        trade(D,"sell c2 1 4");
        trade(B,"buy c2 1 5");
        assert b.cash(A)==94 && b.orders.get(id).units()==1;
        reject(()->trade(D,"cancel "+id));
        trade(A,"cancel "+id);
        trade(B,"buy c2 2 1");
        assert b.census()==300;
        trade(B,"cancel "+(b.next-1));
        assert b.save().equals(b.draft().save());
        reject(()->Exchange.load(b.save().replace("\"version\":1","\"version\":5")));
        b.inherit(A,"child");
        assert b.cash("child")==94 && b.get("child","c2")==4;
        System.out.println("PASS primary, secondary, partial FIFO, limit refund, cancellation, replay, migration, estate");
    }
    static void deeds() {
        reset(); trade(A,"buy c2 4 2"); sign("call c2 2 5 1 4");
        assert b.get(A,"c2")==2;
        trade(B,"exercise "+(b.next-1));
        assert b.get(B,"c2")==2;
        sign("put c2 1 5 1 4");
        trade(B,"exercise "+(b.next-1));
        assert b.get(A,"c2")==3;
        sign("put c2 1 5 1 4");
        int last=b.next-1;
        mature(); reject(()->trade(B,"exercise "+last));
        sign("short c2 1 2 1 4");
        trade(B,"return "+(b.next-1));
        assert b.get(A,"c2")==3;
        for(String kind:List.of("future","forward","swap")) {
            b.quotes.put("ore",3L); b.change(A,"ore",2);
            long stock=b.total("ore");
            sign(kind+" ore 2 3 1 4");
            b.quotes.put("ore",7L); mature();
            assert b.total("ore")==stock;
        }
        sign("credit beads 1 7 1 4");
        trade(B,"exercise "+(b.next-1)+" 2");
        assert b.cash("f2")==19;
        sign("loan c2 1 7 1 4");
        mature(); assert b.get(A,"c2")==3;
        trade(D,"manage 2 cancel 3");
        trade(D,"manage 2 offer convertible c2 2 4 1 4");
        trade(A,"take "+(b.next-1)); trade(A,"exercise "+(b.next-1));
        assert b.get(A,"c2")==5;
        trade(D,"manage 2 offer bond beads 1 5 40 4");
        trade(A,"take "+(b.next-1)); mature();
        assert b.firms.get(2).failed;
        System.out.println("PASS calls, puts, expiry, short, delivery, swap, credit, loan, conversion, bond default");
    }
    static MarketDay dawn(long day,boolean shut) {
        MarketDay m=new MarketDay(b);
        m.local=true; m.treasury=200;
        m.prices.put("grain",2L); m.prices.put("ore",10L);
        m.stock.put("grain",10L); m.stock.put("ore",1L);
        m.people.add(new MarketDay.Resident("n1",200,2,75,true,"miner",10));
        m.people.add(new MarketDay.Resident("n2",200,2,88,true,"weaver",10));
        m.people.add(new MarketDay.Resident("n3",200,2,88,false,"trade",10));
        m.run(new MarketDay.Conditions(day,95,false,shut,2,47));
        return m;
    }
    static void obligations() {
        reset();
        trade(A,"buy c2 3 2");
        trade(A,"sell c2 1 4");
        reject(()->trade(A,"buy c2 6 5"));
        b.quotes.put("ore",6L);
        var x=b.draft();
        x.spot(A,"ore",2,12,8,100,true);
        assert x.census()==288 && x.get(A,"ore")==2;
        x.spot(A,"ore",2,12,6,112,false);
        assert x.census()==300 && x.total("ore")==0;
        reject(()->x.spot(A,"ore",9,1,8,100,true));
        trade(B,"buy p2 2 3");
        long before=b.cash(B);
        trade(D,"dividend 2");
        assert b.cash(B)==before;
        b.pay(A,"f2",12); b.firm(2).income+=12;
        trade(D,"dividend 2");
        assert b.cash(B)==before+2 && b.firm(2).paid==12;
        trade(A,"elect 2");
        assert b.firm(2).director.equals(A);
        trade(B,"offer policy beads 1 7 1 4");
        trade(A,"manage 2 take "+(b.next-1));
        b.day=3; Underwriting.loss(b,b.firm(2),Underwriting.Cause.LEVY);
        mature();
        assert b.firm(2).news==News.DISPUTE;
        trade(B,"offer policy beads 1 7 2 4");
        trade(A,"manage 2 take "+(b.next-1));
        b.day=9; Underwriting.loss(b,b.firm(2),Underwriting.Cause.LEVY);
        mature();
        assert b.firm(2).news==News.RECOVERY;
        System.out.println("PASS spot stock, wash rejection, dividend waterfall, takeover, disputed and paid loss");
    }
    static void reports() {
        reset();
        b.quotes.put("ore",12L);
        b.pay(A,HOARD,8);
        Exchange recipient=new Exchange();
        recipient.dispatches.carry("branch",b,2,300,100,false);
        var news=recipient.draft().dispatches;
        assert news.estimate(1,4,true,false)==4;
        assert news.estimate(2,4,true,false)==6;
        assert news.estimate(2,4,false,false)==4;
        assert news.estimate(4,4,false,false)==6;
        trade(A,"rumour 40");
        assert b.dispatches.estimate(2,12,false,true)>12 && b.dispatches.estimate(2,12,false,false)==12;
        b.day=3; b.dispatches.dawn(b);
        assert b.firm(1).news==News.AUDIT && b.census()==300;
        System.out.println("PASS observation delay, branch priority, rumours and investigation");
    }
    static void recovery() {
        reset();
        // 4 beads of capital and two 8-bead subscriptions shared against two 20-bead claims.
        for(String lender:List.of(A,B)) {
            trade(D,"manage 2 offer bond beads 1 8 12 4");
            trade(lender,"take "+(b.next-1));
        }
        mature();
        assert b.cash(A)==102 && b.cash(B)==102 && b.firms.get(2).failed && b.cash("f2")==0;
        reset();
        trade(D,"manage 2 offer bond beads 1 8 20 4"); trade(B,"take "+(b.next-1));
        trade(D,"manage 2 cancel 3");
        trade(D,"manage 2 offer convertible c2 2 4 1 7"); trade(A,"take "+(b.next-1));
        mature();
        assert b.cash(A)==101 && b.cash(B)==103 && b.deals.isEmpty();
        reset();
        trade(D,"found shop 2");
        trade(D,"manage 2 buy c5 1 2");
        trade(A,"buy c5 1 1");
        trade(D,"manage 2 offer bond beads 1 5 12 4"); trade(B,"take "+(b.next-1));
        mature();
        assert b.get(A,"c5")==1 && b.cash(B)==103 && b.firms.get(2).failed;
        System.out.println("PASS pro rata recovery, priority on acceleration, estate sale to a real bid");
    }
    static void margins() {
        reset(); b.quotes.put("ore",10L); b.change(A,"ore",3);
        trade(A,"forward 2 ore 1 1 1 4");
        int id=b.next-1;
        assert !b.bulletin().contains("FORWARD") && b.page(B).stream().noneMatch(s->s.contains("FORWARD"));
        reject(()->trade(B,"take "+id));
        trade(D,"manage 2 take "+id);
        assert !b.bulletin().contains("FORWARD");
        mature(); assert b.get("f2","ore")==1;
        sign("future ore 1 10 1 4");
        int x=b.next-1;
        assert b.cash(lock(x))==3;
        b.quotes.put("ore",2L); b.day++; settle(b);
        assert b.calls.containsKey(x) && margin(b,b.deals.get(x))==5;
        trade(B,"margin "+x+" 5");
        assert b.calls.isEmpty();
        mature(); assert b.get(B,"ore")==1 && b.cash(B)==89;
        sign("future ore 1 10 1 4");
        b.day++; settle(b); b=b.draft(); b.day++; settle(b);
        assert b.deals.isEmpty() && b.get(A,"ore")==1 && b.cash(B)==85;
        trade(A,"buy c2 1 2"); sign("short c2 1 2 1 5");
        b.print("c2",7,1,false);
        b.day++; settle(b); assert b.calls.size()==1;
        b.day++; settle(b);
        assert b.deals.isEmpty() && b.get(A,"c2")==1 && b.census()==300;
        System.out.println("PASS private forward, initial margin, cure, default, recall and restart");
    }
    static void longevity() {
        b=new Exchange();
        long town=2400;
        long[] purses={300,300,300,300,300,300};
        String[] jobs={"smith","miner","cook","weaver","farmer","fisher"};
        Map<String,Long> stores=new TreeMap<>();
        for(String good:List.of("grain","ore","timber","produce","ingots","furniture","meals")) stores.put(good,90L);
        for(int i=1;i<=90;i++) {
            MarketDay m=new MarketDay(b);
            m.treasury=town; m.local=true;
            m.stock.putAll(stores);
            int day=i;
            stores.forEach((k,v)->m.prices.put(k,k.equals("ore")?2L+day%13:2L));
            for(int j=0;j<6;j++) m.people.add(new MarketDay.Resident("n"+j,purses[j],2,day%4==0?40:88,j!=5,jobs[j],j));
            m.run(new MarketDay.Conditions(i,i%7==0?0:80,i%3==0,i%11==0,2,47));
            stores=m.stock;
            town=m.treasury;
            for(int j=0;j<6;j++) purses[j]=m.purses.get("n"+j);
            assert b.census()+town+Arrays.stream(purses).sum()==4200 && purses[5]==300;
            String save=b.save();
            b=Exchange.load(save);
            assert b.save().equals(save);
        }
        System.out.println("PASS 90 market days with treasury and purses carried forward and a reload every day");
    }

    static void banking() {
        reset();
        trade(D,"manage 2 offer bond beads 1 10 1 6");
        trade(A,"take "+(b.next-1));
        Firm venture=b.firm(2);
        assert b.free(venture)==1 && Banking.liquid(b,venture)==9;
        long before=b.cash(D);
        trade(D,"dividend 2");
        assert b.cash(D)==before;
        b.day=6;
        assert Banking.liquid(b,venture)==b.free(venture);

        reset();
        trade(D,"found broker 2");
        Set<Integer> desks=new HashSet<>();
        for(int i=0;i<32;i++) desks.add(Banking.counter(b,"npc"+i).id);
        assert desks.equals(Set.of(1,5));
        long fee=b.cash("f5");
        reject(()->trade(A,"found shop 2 2"));
        reject(()->trade(D,"found shop 2 5"));
        trade(A,"found shop 2 5");
        assert b.cash("f5")==fee+1 && b.firm(5).income==1 && b.cash(HOARD)==2;
        trade(A,"found bank 11");
        Firm bank=b.firm(11);
        trade(D,"buy c2 1 2");
        trade(D,"offer loan c2 1 10 1 3");
        Deal loan=b.deals.get(b.next-1);
        assert !Banking.accepts(b,bank,loan);
        trade(D,"manage 2 cancel 3");
        trade(B,"buy c2 1 20");
        assert !Banking.accepts(b,bank,loan);
        b.pay(B,"f2",60);
        // A sound pledge still cannot override the single-borrower concentration limit.
        b.pay(bank.key(),A,2);
        assert !Banking.accepts(b,bank,loan);
        b.pay(A,bank.key(),2);
        assert Banking.accepts(b,bank,loan);
        take(b,bank.key(),loan);
        assert b.cash(bank.key())==12;
        trade(A,"manage 11 offer savings beads 1 8 1 4");
        assert Banking.savings(b,8)!=null;
        bank=b.firm(11); bank.missed++;
        assert Banking.savings(b,8)==null && Banking.cushion(bank)==50;
        b.audit(); assert b.census()==300;
        System.out.println("PASS usable working capital, dividend protection, competing brokers, collateral and deposit screening");
    }

    static void resale() {
        reset();
        trade(D,"manage 2 offer bond beads 1 10 1 6");
        final int id=b.next-1;
        trade(A,"take "+id);
        trade(A,"list "+id+" 8");
        reject(()->trade(B,"unlist "+id));
        reject(()->trade(D,"manage 2 purchase "+id));
        trade(A,"unlist "+id);
        reject(()->trade(B,"purchase "+id));
        trade(A,"list "+id+" 8");
        trade(B,"purchase "+id);
        assert b.cash(A)==98 && b.cash(B)==92 && b.cash("f2")==14;
        assert b.deals.get(id).holder().equals(B) && b.basis.get(id)==8 && b.resale.isEmpty();
        reject(()->trade(A,"purchase "+id));
        b=b.draft(); b.day=7; settle(b);
        assert b.cash(B)==103 && b.cash("f2")==3 && b.basis.isEmpty() && b.census()==300;
        b.audit();
        reset();
        trade(D,"manage 2 offer bond beads 1 10 1 6");
        assert id==b.next-1;
        trade(A,"take "+id);
        trade(A,"list "+id+" 8");
        trade(B,"found fund 10");
        int fund=b.next-3;
        trade(B,"manage "+fund+" purchase "+id);
        b.day=7; settle(b);
        assert b.firm(fund).income==3 && b.census()==300;
        System.out.println("PASS secondary bonds, withdrawal, investor authority, issuer isolation, cost basis and yield");
    }
    static void localStores() {
        reset(); b.quotes.put("meals",2L);
        b.firm(2).director="n1";
        b.change("f2","meals",4);
        trade(A,"subscribe 8");
        long cash=b.cash("f2");
        int arrived=b.projects.procure(b,Projects.Need.FOOD,"meals",3);
        assert arrived==3 && b.get("f2","meals")==1 && b.cash("f2")==cash+6 && b.census()==300;
        assert b.projects.procure(b,Projects.Need.FOOD,"meals",1)==0;
        System.out.println("PASS local public order transfers existing stock once without competing for simulated cargo");
    }

    static void projects() {
        Exchange seller=new Exchange();
        seller.day=1;
        seller.quotes.put("grain",2L);
        seller.quotes.put("stone",1L);
        seller.quotes.put("timber",3L);
        var meal=new Projects.Quote(Projects.Need.FOOD,"grain",7,3,2,250,.15,"hidden-supplier");
        Exchange x=new Exchange();
        x.day=2;
        x.dispatches.carry("hidden-supplier",seller,2,10,5,false);
        x.act(A,50,x.revision,"deposit 50");
        assert x.projects.fund(x,meal)==null;
        x.act(A,0,x.revision,"subscribe 20");
        assert x.projects.fund(x,meal)==null;
        x.day=3;
        Exchange control=x.draft();
        control.act(A,0,control.revision,"unsubscribe now");
        assert control.projects.fund(control,meal)==null && control.cash(A)==50;
        var first=x.projects.fund(x,meal);
        assert first.sent()==4 && first.arrived()==3.4 && first.toll()==1 && first.gross()==9;
        assert x.cash(A)==41 && x.census()+first.gross()==50 && !x.projects.mandates.containsKey(A);
        assert !x.bulletin().contains("hidden-supplier") && !x.bulletin().contains(A);
        String funded=x.save();
        Exchange copy=Exchange.load(funded);
        assert copy.projects.fund(copy,meal)==null && funded.equals(copy.save());
        copy.day=10; copy.change(TOWN,CASH,10); settle(copy);
        assert copy.projects.last.status()==Projects.Status.REPAID && copy.cash(A)==51;
        x.day=10; x.change(TOWN,CASH,2); settle(x);
        assert x.projects.last.status()==Projects.Status.DEFAULT && x.cash(A)==43 && !x.projects.eligible(x);
        assert x.census()+first.gross()==52;
        x.audit();
        Exchange bank=new Exchange(); bank.day=2; bank.change(HOARD,CASH,60);
        seller.change(HOARD,CASH,5);
        bank.dispatches.carry("hidden-supplier",seller,2,80,10,false);
        var bridge=new Projects.Quote(Projects.Need.ROAD,"stone",3,20,1,0,.05,"hidden-supplier");
        assert bank.projects.fund(bank,bridge).sent()==3 && bank.cash(HOARD)==57;
        assert bank.projects.last.lender()==1;
        bank.day=9; settle(bank);
        assert bank.projects.last.repaid()==0 && bank.firm(1).fees==3;
        System.out.println("PASS unfunded control, timed courier, rapid branch, road credit, real toll and loss, sovereign repayment and default");
    }
    static void estates() {
        reset();
        trade(A,"buy c2 2 2");
        trade(A,"sell c2 1 9");
        trade(A,"offer loan c2 1 4 1 5");
        trade(B,"take "+(b.next-1));
        trade(A,"subscribe 5");
        assert b.hasEstate(A);
        b.inherit(A,"child"); b=b.draft();
        assert !b.hasEstate(A) && b.projects.mandates.isEmpty() && b.hasEstate("child");
        assert due(b,"child")==5 && b.owners("c2").get("child")==2;
        mature(); assert b.cash("child")==95;
        System.out.println("PASS family estate transfers pledged and resting shares, debt and cash without inheriting spending consent");
    }
    static void shifts() {
        b=new Exchange();
        var m=new MarketDay(b);
        m.local=true; m.treasury=200;
        m.prices.put("grain",2L); m.prices.put("ore",10L);
        m.stock.put("grain",10L); m.stock.put("ore",1L);
        for(String id:List.of("n1","n2","n3")) {
            m.onDuty.add(id);
            m.people.add(new MarketDay.Resident(id,200,2,75,true,"miner",10));
        }
        m.run(new MarketDay.Conditions(1,95,false,false,2,47));
        assert b.issued("c2")>2 && b.firm(2).lastRun==-1 && m.stock.get("grain")==10;
        assert b.census()+m.treasury+m.purses.values().stream().mapToLong(Long::longValue).sum()==800;
        System.out.println("PASS occupied staff invest without producing twice");
    }

    static void claims() {
        reset();
        trade(A,"offer calamity beads 1 12 2 7");
        int id=b.next-1;
        reject(()->trade(B,"take "+id));
        trade(B,"relief 50");
        b.perils.insure(b,3);
        assert b.cash(A)==90 && b.cash(TOWN)==48 && b.cash(lock(id))==12;
        var uncovered=b.draft();
        uncovered.day=8; settle(uncovered);
        assert uncovered.cash(A)==102 && uncovered.cash(TOWN)==48 && uncovered.census()==300;
        assert Perils.record(uncovered,Perils.Cause.FLOOD,8,16) && uncovered.cash(TOWN)==48;
        assert Perils.record(b,Perils.Cause.SACK,1,60) && b.cash(TOWN)==48;
        assert Perils.record(b,Perils.Cause.WILDFIRE,1,5);
        b=b.draft();
        assert b.cash(TOWN)==53 && b.cash(A)==97 && b.census()==300 && !b.deals.containsKey(id);
        assert !Perils.record(b,Perils.Cause.WILDFIRE,1,5);
        assert Perils.record(b,Perils.Cause.FLOOD,1,6) && b.cash(TOWN)==53;
        MarketDay day=new MarketDay(b); day.local=true;
        day.run(new MarketDay.Conditions(2,50,false,false,1,0));
        assert day.treasury==53 && b.census()==247 && b.cash(TOWN)==0;
        System.out.println("PASS real underwriting custody, exclusion, timed expiry, replay, loss cap and one treasury release");
        Exchange bank=new Exchange(); bank.day=3; bank.change(HOARD,CASH,60);
        offer(bank,TOWN,Kind.SOVEREIGN,CASH,1,10,1,7);
        var bond=bank.deals.get(bank.next-1);
        assert Banking.accepts(bank,bank.firm(1),bond);
        assert Perils.record(bank,Perils.Cause.CONTEST,3,0);
        assert !Banking.accepts(bank,bank.firm(1),bond);
        var control=bank.draft(); control.perils=new Perils();
        var road=new Projects.Quote(Projects.Need.ROAD,"stone",3,3,1,0,0,"maker");
        Exchange source=new Exchange(); source.day=2; source.quotes.put("stone",1L);
        for(var x:List.of(bank,control)) x.dispatches.carry("maker",source,3,1,1,false);
        assert bank.projects.fund(bank,road)==null && control.projects.fund(control,road)!=null;
        bank.day=10;
        assert !bank.perils.unrest(bank.day);
        bank.perils.insure(bank,2);
        assert bank.census()==60;
        System.out.println("PASS disputed title changes bank decisions for seven days without setting a price");
    }


    static void counters() {
        reset();
        b.shops.staff(b,Map.of("smelter","n-smith"));
        trade(D,"found shop 10");
        int shop=b.next-3;
        String manage="manage "+shop+" sponsor smelter";
        reject(()->trade(B,manage));
        trade(D,manage);
        reject(()->trade(D,manage));
        assert b.cash(TOWN)==4 && b.cash("n-smith")==2 && b.cash("f"+shop)==14;
        assert b.shops.expanded(b,"smelter") && !b.shops.expanded(b,"sawyer");
        assert b.shops.sale(b,"n-cook",99,99)==0;
        assert b.shops.sale(b,"n-smith",19,19)==0;
        b=b.draft();
        assert b.shops.sale(b,"n-smith",21,40)==2;
        assert b.census()+38==340 && b.firm(shop).earnings()==-4;
        String notice=b.bulletin();
        assert !notice.contains("n-smith") && notice.contains("smelter");
        b.shops.staff(b,Map.of("smelter","n-new"));
        assert b.shops.sale(b,"n-new",100,100)==0 && !b.shops.expanded(b,"smelter");
        b.day+=7;
        b.shops.staff(b,Map.of("smelter","n-smith"));
        assert b.shops.sale(b,"n-smith",100,100)==0;
        reset();
        trade(B,"found factory 10");
        int factory=b.next-3;
        b.shops.staff(b,Map.of("smelter",B));
        assert b.shops.report(factory).end()==8 && b.census()==300;
        b.day=8;
        b.shops.staff(b,Map.of("smelter",B));
        assert !b.shops.expanded(b,"smelter");
        System.out.println("PASS private and resident sponsorship, real receipts, split purchases, replacement, expiry and loss");
    }


    static void writs() {
        for(var result:Expeditions.Outcome.values()) {
            if(result==Expeditions.Outcome.HEARING || result==Expeditions.Outcome.ASSAY || result==Expeditions.Outcome.LOST) continue;
            reset();
            trade(A,"found venture 6");
            int firm=b.next-3;
            String id="f"+firm;
            trade(B,"offer writ beads 1 24 2 7");
            int serial=b.next-1;
            reject(()->trade(A,"take "+serial));
            trade(A,"manage "+firm+" take "+serial);
            assert b.cash(B)==78 && b.cash(id)==10 && b.cash(lock(serial))==24;
            String filing=b.bulletin();
            b=b.draft();
            reject(()->trade(A,"file "+serial));
            assert !b.writs.witness(b,D,2,true,false,false);
            if(result==Expeditions.Outcome.LAPSED) {
                assert !b.writs.witness(b,A,8,true,false,false);
                b.day=8; settle(b);
                assert b.cash(B)==102 && b.cash(id)==10 && b.census()==300;
            } else {
                assert b.writs.witness(b,A,2,result==Expeditions.Outcome.REST,result!=Expeditions.Outcome.CLEAR,
                        result==Expeditions.Outcome.KIN);
                b=b.draft();
                assert b.bulletin().equals(filing) && !b.writs.witness(b,A,2,true,false,false);
                b.day=2;
                reject(()->trade(B,"file "+serial));
                trade(A,"file "+serial);
                long award=result==Expeditions.Outcome.CLEAR?12:24;
                long prior=result==Expeditions.Outcome.KIN?8:0;
                assert b.cash(TOWN)==prior && b.cash(A)==87+award/4 && b.cash(B)==102-award;
                assert b.firm(firm).earnings()==award-award/4-prior-2;
            }
            assert b.writs.last(id).result()==result && !b.writs.carries(A);
            reject(()->trade(A,"file "+serial));
            b.audit();
        }
        System.out.println("PASS five writ outcomes, escrow, private proof, kin restitution, reload, wrong filer and duplicate return");
    }


    static void world() {
        b=new Exchange();
        assert b.harvests.gathered(0,"grain",8);
        var m=dawn(1,false);
        assert b.harvests.gathered(1,"grain",3);
        assert m.purses.get("n3")==200 && b.issued("c2")>=3 && b.cash("f1")>0;
        assert b.firms.get(2).wages>0 && m.stock.get("grain")==9;
        assert b.act(A,10,b.revision,"deposit 10")==0;
        b.act(A,0,b.revision,"buy c2 2 2");
        String save=b.save();
        dawn(1,false); assert b.save().equals(save);
        dawn(2,true); assert b.firms.get(2).lastRun==1;
        String next=b.save();
        b=Exchange.load(save); dawn(2,true); assert b.save().equals(next);
        assert !b.bulletin().contains(A) && !b.bulletin().contains("n1");
        System.out.println("PASS offline NPC, protected needs, venture funding, fees, road closure, deterministic restart");
        String snapshot=b.bulletin();
        Exchange lender=b.draft();
        lender.act(A,0,lender.revision,"subscribe 5");
        Exchange seller=new Exchange(); seller.day=1; seller.quotes.put("grain",1L);
        lender.dispatches.carry("private-source",seller,2,8,8,false);
        assert lender.projects.fund(lender,new Projects.Quote(Projects.Need.FOOD,"grain",3,4,1,0,.15,"private-source"))!=null;
        assert !lender.bulletin().contains("private-source");
        lender.act("underwriter",20,lender.revision,"deposit 20");
        lender.act("underwriter",0,lender.revision,"offer calamity beads 1 12 1 7");
        lender.change(TOWN,CASH,50);
        lender.perils.insure(lender,3);
        assert Perils.record(lender,Perils.Cause.FLOOD,2,18) && lender.cash(TOWN)==61;
        assert Perils.record(lender,Perils.Cause.SACK,2,5);
        assert Perils.record(lender,Perils.Cause.CONTEST,2,0);
        assert Perils.record(lender,Perils.Cause.BEAST,2,0);
        assert !lender.bulletin().contains("underwriter");
        lender.act("shop-owner",60,lender.revision,"deposit 60");
        lender.act("shop-owner",0,lender.revision,"found shop 10");
        int shop=lender.next-3;
        lender.shops.staff(lender,Map.of("smelter","n-smith"));
        lender.act("shop-owner",0,lender.revision,"manage "+shop+" sponsor smelter");
        assert lender.shops.sale(lender,"n-smith",121,121)==6;
        lender.quotes.put("timber",1L);
        lender.act("shop-owner",0,lender.revision,"expand "+shop);
        String officer="p-private";
        lender.act(officer,40,lender.revision,"deposit 40");
        lender.act(officer,0,lender.revision,"found venture 6");
        int charter=lender.next-3;
        lender.act("shop-owner",0,lender.revision,"offer writ beads 1 24 2 7");
        int serial=lender.next-1;
        lender.act(officer,0,lender.revision,"manage "+charter+" take "+serial);
        assert lender.writs.witness(lender,officer,2,false,true,true);
        lender.act(officer,0,lender.revision,"file "+serial);
        assert !lender.bulletin().contains(officer);
        offer(lender,HOARD,Kind.SAVINGS,CASH,1,4,1,7);
        int deposit=lender.next-1;
        take(lender,officer,lender.deals.get(deposit));
        lender.act(officer,0,lender.revision,"redeem "+deposit);
        assert lender.firm(1).events.getFirst().result()==BranchRecord.Result.RETURNED;
        assert !lender.bulletin().contains(officer);
        System.out.println("WORKS "+lender.bulletin());
        assert snapshot.contains("basket");
        b.act(A,0,b.revision,"offer call c2 1 3 1 5");
        b.act(A,0,b.revision,"offer put c2 1 3 1 5");
        offer(b,"f2",Kind.BOND,CASH,1,10,1,4);
        int bond=b.next-1;
        b.act("investor",20,b.revision,"deposit 20");
        b.act("investor",0,b.revision,"take "+bond);
        b.act("investor",0,b.revision,"list "+bond+" 8");
        offer(b,"f6",Kind.SWAP,"ore",1,2,1,5);
        offer(b,"f6",Kind.LOAN,"c2",1,3,1,6,true);
        int loan=b.next-1;
        b.act("investor",0,b.revision,"take "+loan);
        command(b,"f6",new String[]{"instalment",""+loan,"1"});
        b.audit();
        b.perils.measure(b,Map.of(),Map.of("ore",2.5));
        System.out.println("CONTRACTS "+b.bulletin());
        System.out.println(snapshot);
    }
    public static void main(String[] args) {
        if(!CheckFinance.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        orders(); deeds(); obligations(); reports(); recovery(); margins(); longevity(); banking(); resale(); localStores(); projects(); estates(); shifts(); claims(); counters(); writs(); world();
    }
}
