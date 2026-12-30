package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckProduction {
    // The same stores, purses and offers face a different pair of local returns.
    // The contract locks and delivers existing grain. A receipt supplies none.
    public static String grain(Map<String,Double> first,Map<String,Double> second,boolean included) {
        var b=new Exchange();
        b.day=1;
        var trader=CheckEffects.start(b,"n-factor",Trade.TRADER);
        var venture=CheckEffects.start(b,"n-crew",Trade.VENTURE);
        b.quotes.put("grain",4L);
        b.change(TOWN,"grain",5);
        b.change(trader.key(),"grain",1);
        long total=b.census();
        assert b.harvests.receive(b.day,0,first);
        assert !b.harvests.receive(b.day,0,Map.of("grain",70.0));
        assert b.perils.filings(b.day).isEmpty();
        b=b.draft();
        b.day=2;
        b.harvests.close(b,Map.of());
        assert !b.harvests.receive(b.day,0,first);
        assert b.harvests.receive(b.day,1,second);
        assert !b.perils.atRisk(b.day,"grain") && !b.bulletin().contains("GRAIN");
        b=b.draft();
        b.day=3;
        b.harvests.close(b,Map.of());
        var committed=b.save();
        b.harvests.close(b,Map.of());
        assert b.save().equals(committed) && total==b.census();
        assert b.perils.atRisk(3,"grain")==included && !b.perils.atRisk(3,"produce");
        assert b.perils.filings(3).size()==(included?1:0);
        var report=b.bulletin();
        if(included) {
            var filing=b.perils.filings(3).getFirst();
            assert filing.day()==3 && filing.harvest().observed()==1 && filing.harvest().source()==Harvests.Source.ANNAL;
            assert filing.harvest().before()==first.get("grain") && filing.harvest().after()==second.get("grain");
            assert Gazette.observed(b,2).getFirst().contains("Annal return") && Gazette.observed(b,3).isEmpty();
        }
        assert !report.contains("n-factor") && !report.contains("n-crew");
        new InstitutionalOrders(b,new MarketDay.Conditions(3,85,false,false,1,2),false).trade();
        var sale=b.deals.values().stream().filter(d->d.kind()==Kind.FUTURE).findFirst().orElseThrow();
        assert sale.live()==included;
        if(included) assert sale.holder().equals(venture.key());
        b=b.draft();
        b.day=sale.end();
        settle(b);
        assert b.get(venture.key(),"grain")== (included?1:0) && b.get(trader.key(),"grain")== (included?0:1);
        assert b.get(TOWN,"grain")==5 && b.census()==total;
        b.audit();
        return report;
    }

    private static void cutover() {
        var b=new Exchange();
        b.day=1;
        b.harvests.close(b,Map.of("grain",20.0));
        b=Exchange.load(b.save().replace(",\"simulated\":false","").replace(",\"delayed\":{}",""));
        assert b.harvests.receive(1,0,Map.of("grain",1.0));
        b.day=2;
        b.harvests.close(b,Map.of());
        assert !b.perils.atRisk(2,"grain");
        assert !b.harvests.receive(2,0,Map.of("grain",0.0));
        assert !b.harvests.receive(2,1,Map.of("grain",Double.NaN));
        assert b.harvests.receive(2,1,Map.of("grain",0.0));
        b=b.draft();
        b.day=4;
        b.harvests.close(b,Map.of());
        assert !b.perils.atRisk(4,"grain");
        b.day=5;
        assert b.harvests.gathered(4,"grain",18);
        b.harvests.close(b,Map.of());
        assert b.harvests.receive(5,4,Map.of("grain",1.0));
        b.day=6;
        b.harvests.close(b,Map.of());
        assert b.perils.filings(6).isEmpty();
    }

    public static void main(String[] args) {
        var base=Map.of("grain",8.25);
        grain(base,Map.of("grain",4.25),false);
        grain(base,Map.of("produce",1.0),false);
        String report=grain(base,Map.of("grain",0.0),true);
        System.out.println("PASS delayed measured grain decline leads to autonomous futures delivery from real stock, unlike stable or unrelated output");
        cutover();
        System.out.println("PASS old direct books, physical handover, queued returns, skipped date, rejected late and repeated reports");
        if(args.length>0) System.out.println("YIELD "+report);
    }
}
