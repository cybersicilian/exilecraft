package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Exercises the desk-generated instructions, carried hunt proof and actual financial legs. */
public final class CheckHunt {
    private static final String OFFICER="p-officer",PATRON="p-patron";
    static Exchange start(int premium,boolean early) {
        var b=new Exchange();
        b.day=1;
        CheckControl.found(b,OFFICER,Trade.VENTURE,6);
        CheckControl.found(b,"n-insurer",Trade.INSURER,12);
        b.change(PATRON,CASH,24);
        offer(b,"f5",Kind.POLICY,CASH,1,12,premium,4);
        var writer=TradingDesk.view(b,PATRON,0,"Ash",0,List.of());
        var form=Products.create(writer,"c2").stream().filter(f->f.label().equals("Expedition Writ")).findFirst().orElseThrow();
        int grade=form.fields().getFirst().choices().indexOf("hunt");
        assert grade>=0 && form.fields().getFirst().caption(grade).equals("Great Hunt");
        String order=form.instruction(new int[]{grade,1,24,2,7});
        assert order.equals("offer writ hunt 1 24 2 7");
        var prior=b.draft();
        b.act(PATRON,0,b.revision,order);
        var terms=TradingDesk.review(prior,b,PATRON,order,0,0);
        assert terms.contains("Act IV") && terms.contains(DeskMoney.amount(24)+" less "+DeskMoney.amount(6)) && terms.contains(DeskMoney.amount(12)+" less "+DeskMoney.amount(3)) && terms.contains("Venture pays "+DeskMoney.amount(2));
        if(early) b.act(OFFICER,0,b.revision,"manage 2 take 8");
        var company=TradingDesk.view(b,OFFICER,2,"Ash",0,List.of());
        var ticket=company.claims().stream().filter(c->c.id()==9).findFirst().orElseThrow();
        assert ticket.terms().contains("Great Hunt") && ticket.instruction().equals("take 9");
        b.act(OFFICER,0,b.revision,"manage 2 "+ticket.instruction());
        if(!early) b.act(OFFICER,0,b.revision,"manage 2 take 8");
        assert b.cash(lock(9))==24 && b.cash(PATRON)==2 && b.census()==62;
        return b;
    }
    static TradingDesk.Statement hand(Exchange b) {
        return TradingDesk.read(TradingDesk.view(b,OFFICER,0,"Ash",0,List.of()).encode());
    }
    static String close(int act,boolean kill,int premium,boolean early,int indemnity,String ruling) {
        var b=start(premium,early);
        String paper=b.bulletin();
        assert !b.writs.witness(b,OFFICER,2,false,true,true);
        assert b.writs.attachHunt(b,PATRON,1,act)==0 && b.writs.attachHunt(b,OFFICER,0,act)==0;
        assert b.writs.attachHunt(b,OFFICER,1,0)==0 && b.writs.attachHunt(b,OFFICER,8,act)==0;
        assert hand(b).visit().filing().detail().contains("Take a new Great Hunt");
        assert b.writs.attachHunt(b,OFFICER,2,act)==9;
        b=b.draft();
        assert hand(b).visit().filing().detail().contains("Act "+act) && hand(b).writs().isEmpty();
        assert b.writs.attachHunt(b,OFFICER,2,act)==0;
        assert !b.writs.hunted(b,OFFICER,5,2,2,true) && !b.writs.hunted(b,PATRON,9,2,2,true);
        assert !b.writs.hunted(b,OFFICER,9,2,1,true) && !b.writs.hunted(b,OFFICER,9,1,2,true);
        assert !b.writs.hunted(b,OFFICER,9,2,8,true);
        assert b.writs.hunted(b,OFFICER,9,2,2,kill) && !b.writs.hunted(b,OFFICER,9,2,2,!kill);
        assert !hand(b).visit().filing().ready() && b.bulletin().equals(paper);
        b=b.draft();
        b.day=2;
        var s=hand(b);
        assert s.visit().filing().ready() && s.visit().filing().detail().contains(ruling);
        assert TradingDesk.view(b,PATRON,0,"Ash",0,List.of()).visit().filing()==null;
        assert TradingDesk.view(b,OFFICER,2,"Ash",0,List.of()).visit().filing()==null;
        var form=Products.create(s,"c2").stream().filter(f->f.label().equals("File Expedition Proof")).findFirst().orElseThrow();
        var order=form.instruction(new int[]{0});
        assert order.equals("file 9") && !s.hearing();
        var before=b.draft();
        CheckFinance.reject(()->before.draft().act(OFFICER,0,before.revision,"hearing 9"));
        b.act(OFFICER,0,b.revision,order);
        var review=TradingDesk.review(before,b,OFFICER,order,0,0);
        int award=ruling.equals("QUARRY")?24:12;
        assert review.contains("Award "+DeskMoney.amount(award)) && review.contains("Refund "+DeskMoney.amount(24-award)) : review;
        if(award==12 && early) assert review.contains("pays "+DeskMoney.amount(indemnity)):review;
        assert !b.deals.containsKey(9) && !b.writs.carries(OFFICER);
        var finished=b.draft();
        CheckFinance.reject(()->finished.act(OFFICER,0,finished.revision,order));
        assert b.writs.last("f2").result().name().equals(ruling);
        assert b.cash(PATRON)==26-award && b.cash(OFFICER)==award/4;
        if(early && award==12) b.act(OFFICER,0,b.revision,"manage 2 claim 8");
        else { b.day=5; settle(b); }
        assert b.cash("f2")==12-2-premium+award-award/4+indemnity;
        assert b.cash("f5")==24+premium-indemnity && b.census()==62;
        assert b.firm(5).earnings()==premium-indemnity;
        assert !b.deals.containsKey(8);
        var cover=b.writs.last("f2").cover();
        if(early && award==12) {
            assert cover.paid()==indemnity && cover.bounty()==24 && cover.premium()==premium && cover.limit()==12;
        } else assert cover==null;
        b.audit();
        return b.save();
    }
    public static void main(String[] args) {
        String paid=close(4,true,3,true,0,"QUARRY");
        assert paid.equals(close(4,true,3,true,0,"QUARRY"));
        System.out.println("PASS graphical hunt offer, director take, private proof, late clock, reloaded personal filing, one settlement");
        close(3,true,3,true,0,"PEST");
        close(3,false,3,true,0,"PEST");
        close(8,false,2,true,0,"RIVAL");
        close(8,false,3,false,0,"RIVAL");
        var rival=Exchange.load(close(8,false,3,true,9,"RIVAL"));
        assert rival.bulletin().contains("RIVAL") && !rival.bulletin().contains(OFFICER);
        System.out.println("PASS pest reclassification, competing killer, basic exclusion, net award rider, late cover refused, real insurer loss");
        var stale=start(3,true);
        assert stale.writs.attachHunt(stale,OFFICER,1,5)==9;
        assert stale.writs.hunted(stale,OFFICER,9,1,1,false);
        stale.act(OFFICER,0,stale.revision,"file 9");
        assert stale.writs.last("f2").cover()==null && !stale.bulletin().contains("\"bounty\"");
        var auto=stale.draft();
        auto.day=5;
        settle(auto);
        assert auto.writs.last("f2").cover().paid()==9 && auto.census()==62;
        stale.writs.record("f2",new Expeditions.Return(Expeditions.Outcome.LAPSED,1,0,0,0,1));
        stale=stale.draft();
        stale.day=5;
        settle(stale);
        assert stale.census()==62 && stale.cash("f2")==auto.cash("f2") && stale.writs.last("f2").cover()==null;
        System.out.println("PASS pending cover absent from public returns, real award linked at maturity but never attached to a later voyage");
        var expired=start(2,true);
        assert expired.writs.attachHunt(expired,OFFICER,2,4)==9;
        expired.day=8;
        settle(expired);
        assert expired.census()==62 && expired.cash(PATRON)==26 && !expired.writs.carries(OFFICER);
        assert !expired.writs.hunted(expired,OFFICER,9,2,3,true);
        expired.audit();
        System.out.println("PASS unsigned proof cannot outlive its writ, fee remains with the patron on expiry");
        rival.danger=65;
        rival.change(TOWN,CASH,39);
        var thin=rival.draft();
        thin.writs.commission(thin,2);
        assert thin.deals.isEmpty();
        rival.change(TOWN,CASH,83);
        var quiet=rival.draft();
        quiet.writs.commission(quiet,1);
        assert quiet.deals.values().stream().noneMatch(Expeditions::hunt);
        assert Perils.record(rival,Perils.Cause.BEAST,2,0);
        rival.writs.commission(rival,1);
        var d=rival.deals.values().stream().filter(Expeditions::hunt).findFirst().orElseThrow();
        assert d.writer().equals(TOWN) && rival.cash(lock(d.id()))==24 && rival.cash(TOWN)==98 && rival.census()==184;
        rival.audit();
        System.out.println("PASS real raid report alters the funded town mandate without a quoted price response or subsistence draw");
        if(args.length>0) System.out.println("HUNT "+rival.bulletin());
    }
}
