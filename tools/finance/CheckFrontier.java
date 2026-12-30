package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Perils.Cause.*;
import static com.cybersicilian.exile_commons.finance.Projects.Need.*;

/** The land clerk knows a patent, the explorer knows only local expenditure. */
public final class CheckFrontier {
    private static MarketDay shift(Exchange b,long day,int supplied,boolean lost,boolean hungry,long treasury) {
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=treasury;
        m.stock.putAll(Map.of("grain",1L,"tools",(long)supplied,"ore",0L));
        m.prices.putAll(Map.of("grain",1L,"ore",5L,"tools",3L));
        m.people.add(new MarketDay.Resident("n-crew",0,2,40,!hungry,"miner",0));
        long salt=0;
        while((new Random(salt^(2L<<32)^day*7919L).nextInt(100)<5)!=lost) salt++;
        m.run(new MarketDay.Conditions(day,90,false,false,1,salt));
        return m;
    }
    static String run(boolean backing,boolean grant,boolean mine,boolean lost,boolean hungry,boolean absent) {
        var b=new Exchange();
        b.day=1;
        var crew=CheckEffects.start(b,"n-miner",Trade.VENTURE);
        var shop=CheckEffects.start(b,"n-maker",Trade.FACTORY);
        var bank=CheckEffects.start(b,"n-trust",Trade.BANK);
        b.change(shop.key(),"tools",2);
        b.quotes.put("tools",3L);
        if(!backing) bank.reserve=40;
        if(grant) {
            assert Perils.record(b,GRANT,1,0);
            assert !Perils.record(b,GRANT,1,0);
        }
        if(mine) assert Perils.record(b,STRIKE,1,0);
        String privateOnly=b.bulletin();
        assert !privateOnly.contains("STRIKE") && !privateOnly.contains("GRANT") && !privateOnly.contains("n-maker");
        long before=b.census();
        int supplied=b.projects.procure(b,OUTFIT,"tools",2);
        boolean funded=grant&&backing;
        assert supplied==(funded?2:0) : supplied;
        assert b.get(shop.key(),"tools")+supplied==2 && before==b.census();
        if(funded) {
            assert b.projects.last.lender()==bank.id && b.projects.last.principal()==6;
            assert b.projects.procure(b,OUTFIT,"tools",2)==0;
        }
        b=b.draft();
        int available=absent?0:supplied;
        var control=b.draft();
        var m=shift(b,2,available,lost,hungry,0);
        var repeated=shift(control,2,available,lost,hungry,0);
        assert m.stock.equals(repeated.stock) && b.save().equals(control.save());
        boolean worked=funded && mine && !hungry && !absent;
        assert m.stock.get("tools")==available-(worked?1:0);
        long barrels=lost || hungry?0:worked?7:5;
        assert m.stock.get("ore")+b.total("ore")==barrels;
        assert m.stock.get("ore")== (worked && !lost?1:0);
        assert b.get(crew.key(),"ore")== (barrels==0?0:worked?6:5);
        assert m.purses.get("n-crew")== (hungry?0:2);
        assert b.census()+m.treasury+m.purses.get("n-crew")==before;
        if(!funded) return "";
        var trial=b.projects.last.trial();
        assert (trial!=null)==worked;
        if(worked) assert trial.ore()==(lost?0:2);
        assert !b.bulletin().contains("STRIKE") && !b.bulletin().contains("n-miner");
        String publication=b.bulletin();
        b=b.draft();
        if(worked) {
            long tools=m.stock.get("tools");
            var next=shift(b,3,(int)tools,false,false,0);
            assert next.stock.get("tools")==tools;
            assert b.projects.last.trial().day()==2;
        }
        b.day=8;
        assert !Projects.outfitting(b);
        settle(b);
        assert b.projects.last.status()==Projects.Status.DEFAULT && b.projects.last.repaid()==0;
        assert Objects.equals(b.projects.last.trial(),trial);
        assert b.projects.barredUntil==22 && !b.projects.eligible(b);
        b.audit();
        return publication;
    }
    static void plague() {
        var b=new Exchange();
        b.day=1;
        CheckEffects.start(b,"n-leader",Trade.VENTURE);
        var grocer=CheckEffects.start(b,"n-cook",Trade.SHOP);
        b.change(grocer.key(),"grain",2);
        b.change(HOARD,CASH,60);
        b.quotes.put("grain",3L);
        long savings=7,total=b.census()+savings;
        assert b.projects.procure(b,QUARANTINE,"grain",2)==0;
        assert Perils.record(b,PLAGUE,1,0);
        assert b.projects.procure(b,QUARANTINE,"grain",2)==2;
        assert b.census()+savings==total && b.projects.last.lender()==1 && b.get(grocer.key(),"grain")==0;
        var m=shift(b,2,0,false,false,savings); // The infirmary receives the other ration.
        assert m.purses.get("n-crew")==4;
        assert m.treasury+b.census()+4==total;
        b=b.draft();
        b.day=8;
        assert !Projects.quarantine(b);
        assert m.treasury>=7;
        b.change(TOWN,CASH,m.treasury);
        settle(b);
        assert b.projects.last.status()==Projects.Status.REPAID && b.projects.last.repaid()==7;
        assert b.census()+4==total;
    }

    public static void main(String[] args) {
        String register=run(true,true,true,false,false,false);
        run(false,true,true,false,false,false);
        run(true,false,true,false,false,false);
        run(true,true,false,false,false,false);
        run(true,true,true,true,false,false);
        run(true,true,true,false,true,false);
        run(true,true,true,false,false,true);
        System.out.println("PASS private grant, competing bank, actual tool use and ore split, no credit, missing stock, loss, default and no repeated grant");
        plague();
        System.out.println("PASS plague provisions, hazard wages, Hoard advance and principal service at expiry");
        if(args.length>0) System.out.println("OUTFIT "+register);
    }
}
