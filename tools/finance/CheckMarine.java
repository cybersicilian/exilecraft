package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public class CheckMarine {
    static final String player="p-insurer";
    static Exchange book() {
        Exchange b=new Exchange();
        b.day=4;
        b.change(HOARD,CASH,60);
        b.change(TOWN,CASH,120);
        b.perils.manifest(b,true,false,0);
        b.perils.insure(b,3);
        assert b.deals.values().stream().anyMatch(d->d.live() && d.asset().equals("cargo") && d.fee()==4);
        assert b.deals.values().stream().anyMatch(d->d.live() && d.asset().equals(CASH));
        return b.draft();
    }
    static MarketDay day(Exchange b,long cash,long credit,boolean loss) {
        var m=new MarketDay(b);
        m.local=true;
        m.freight("grain",10,loss?0:9.5);
        m.invoice(cash+credit,credit,loss);
        m.run(CheckControl.day(5));
        return m;
    }
    public static void main(String[] args) {
        var b=book();
        long before=b.census();
        var calm=day(b.draft(),20,7,false);
        var onTab=day(b.draft(),0,27,true);
        var capped=day(b.draft(),30,1,true);
        var wreck=day(b,20,7,true);
        assert wreck.treasury==calm.treasury+20 && calm.treasury==onTab.treasury && capped.treasury==calm.treasury+24;
        assert b.census()+wreck.treasury==before && b.perils.atRisk(5,"grain");
        assert b.firm(1).fees==20 && b.perils.filings(5).stream().anyMatch(i->i.cause()==Perils.Cause.WRECK && i.paid()==20);
        assert !Perils.record(b,Perils.Cause.WRECK,5,20);
        assert b.deals.values().stream().noneMatch(d->d.asset().equals("cargo"));
        assert b.deals.values().stream().anyMatch(d->d.kind()==Kind.CALAMITY && d.asset().equals(CASH) && d.live());
        if(args.length>0) {
            offer(b,HOARD,Kind.CALAMITY,"cargo",1,8,2,7);
            System.out.println("MARINE "+b.bulletin());
        }
        System.out.println("PASS Hoard marine and store policies independent, real treasury, cash invoice only, transit exclusion, cap, restart and replay");
        var x=new Exchange();
        x.day=4; x.change(player,CASH,17); x.change(TOWN,CASH,100);
        var desk=TradingDesk.view(x,player,0,"Salt Bay",0,List.of());
        var ticket=Products.create(desk,"c1").stream().filter(form->form.verb().equals("offer calamity")).findFirst().orElseThrow();
        String request=ticket.instruction(new int[]{1,1,12,2,0});
        assert request.equals("offer calamity cargo 1 12 2 7");
        assert ticket.fields().getFirst().caption(1).equals("Sea Cargo");
        assert ticket.instruction(new int[]{0,1,12,2,0}).equals("offer calamity beads 1 12 2 7");
        x.act(player,0,x.revision,request);
        assert x.warning(request).contains("cash invoice");
        var other=TradingDesk.view(x,"p-other",0,"Salt Bay",0,List.of());
        assert Products.actions(other,other.claims().getFirst()).isEmpty();
        x.perils.insure(x,3);
        assert x.cash(TOWN)==100;
        x.perils.manifest(x,true,false,0);
        x.perils.insure(x,3);
        assert x.cash(TOWN)==98;
        x.perils.manifest(x,true,true,10);
        assert x.cash(TOWN)==98;
        var expired=x.draft();
        expired.day=11; settle(expired);
        expired.perils.manifest(expired,true,true,10);
        assert expired.cash(player)==19 && expired.cash(TOWN)==98;
        x.day=5; x.perils.manifest(x,true,true,10);
        assert x.cash(player)==9 && x.cash(TOWN)==108;
        System.out.println("PASS player cargo form and preview, no inland demand, prior cover required, expiry and loss");
        var rival=new Exchange();
        rival.day=1;
        CheckControl.found(rival,"n-actuary",Trade.INSURER,20);
        rival.change(HOARD,CASH,59);
        rival.change(TOWN,CASH,100);
        rival.perils.manifest(rival,true,false,0);
        rival.perils.insure(rival,3);
        var policy=rival.deals.values().stream().filter(d->d.live() && d.asset().equals("cargo")).findFirst().orElseThrow();
        assert policy.writer().equals("f2") && policy.fee()==3;
        rival.day=2; rival.perils.manifest(rival,true,true,30);
        assert rival.firm(2).fees==19 && rival.firm(2).earnings()<0;
        System.out.println("PASS resident insurer undercuts the Hoard and takes the covered loss from actual capital");
    }
}
