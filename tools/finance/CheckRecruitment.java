package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;
import static com.cybersicilian.exile_commons.finance.CheckControl.*;

/** A funded letter can influence where someone moves. Only a staffed and
 * supplied factory pays the extra wage. No published worker register. */
public final class CheckRecruitment {
    public static final UUID WORKER=new UUID(0,601),FORGE=new UUID(0,602);
    static final String SEEKER="n"+WORKER;
    static final String OWNER="n-director";
    static final String HOME="f2";

    public static Exchange poster(boolean money,boolean local) {
        var b=new Exchange();
        b.day=1;
        found(b,local?OWNER:"p-chair",Trade.FACTORY,5);
        mill(b,5,14).run(day(2));
        assert b.cash(HOME)==16 && b.cash(HOARD)==2;
        // The same investor has eighty beads in both worlds. A real
        // secondary purchase pays four in commission to the filing desk.
        b.change("p-capital",CASH,80);
        b.cancel(HOME,b.best("c2",false,"").id());
        if(money) {
            b.order(local?OWNER:"p-chair","c2",false,1,80);
            b.order("p-capital","c2",true,1,80);
        }
        long fees=money?6:2;
        assert b.cash(HOARD)==fees && b.firm(1).commissions==(money?4:0);
        long before=b.census();
        var missed=mill(b,5,16);
        missed.onDuty.add("n-smith");
        missed.run(day(3));
        boolean posted=money && local;
        assert b.census()==before && b.cash(HOME)==(posted?15:16) && b.cash(HOARD)==fees+(posted?1:0);
        assert (b.firm(2).recruitment!=null)==posted;
        assert b.firm(2).vacancy==3;
        assert missed.purses.get("n-smith")==0 && missed.stock.get("ore")==1;
        return b.draft();
    }
    public static Exchange heard(Exchange poster,boolean family,long purse,boolean onDuty,boolean link) {
        var b=new Exchange();
        b.day=3;
        if(link) b.dispatches.carry(FORGE.toString(),poster,4,8,4,false);
        for(int day=4;day<=5;day++) {
            var m=new MarketDay(b);
            m.local=true; m.treasury=20;
            m.people.add(new Resident(SEEKER,purse,2,30,true,"smith",0));
            if(onDuty) m.onDuty.add(SEEKER);
            if(family) m.households.dependent(SEEKER);
            m.run(day(day));
            assert m.purses.get(SEEKER)==purse;
            if(day==4) assert b.recruitment.preference(WORKER,FORGE,4)==0;
            b=b.draft();
        }
        return b;
    }
    public static long arrive(Exchange b,Exchange from,boolean housed,boolean employed,boolean stock) {
        var m=mill(b,5,16);
        m.people.clear();
        m.people.add(new Resident(SEEKER,6,2,30,housed,"smith",0));
        if(employed) m.onDuty.add(SEEKER);
        if(!stock) m.stock.put("ore",0L);
        from.recruitment.arrivals(m,FORGE,Set.of(SEEKER),6);
        long total=m.treasury+6+b.census();
        m.run(day(6));
        long purse=m.purses.get(SEEKER);
        assert b.census()+purse+m.treasury==total;
        assert m.stock.get("ingots")==((housed && !employed && stock)?1:0);
        var copy=b.save();
        m.run(day(6));
        assert b.save().equals(copy) && b.save().equals(b.draft().save());
        return purse;
    }
    static void chair() {
        var b=poster(true,false);
        var s=TradingDesk.view(b,"p-chair",2,"Foundry",0,List.of());
        assert s.posting().bonus()==2;
        var form=Products.create(s,"c2").stream().filter(p->p.verb().equals("recruit now")).findFirst().orElseThrow();
        String instruction="manage 2 "+form.instruction(new int[0]);
        var draft=b.draft();
        draft.act("p-chair",0,b.revision,instruction);
        String terms=TradingDesk.review(b,draft,"p-chair",instruction,0,0);
        assert terms.contains(DeskMoney.amount(1)+" now") && terms.contains(DeskMoney.amount(2)+" extra") && terms.contains("nobody arrives");
        assert draft.cash(HOARD)==7 && draft.cash(HOME)==15;
        assert TradingDesk.view(draft,"p-chair",2,"Foundry",0,List.of()).posting()==null;
        var saved=draft.save();
        try { draft.act("p-chair",0,draft.revision,instruction); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert draft.save().equals(saved); }
    }
    public static void main(String[] args) {
        var b=poster(true,true);
        var a=heard(b,false,6,false,true);
        assert a.recruitment.preference(WORKER,FORGE,5)==6;
        assert a.recruitment.preference(WORKER,FORGE,11)==0;
        for(var absent:List.of(heard(b,true,6,false,true),heard(b,false,5,false,true),heard(b,false,6,true,true),
                heard(b,false,6,false,false),heard(poster(false,true),false,6,false,true)))
            assert absent.recruitment.preference(WORKER,FORGE,5)==0;
        System.out.println("PASS no premature spirit copy, closed road, underfunded counter, family, subsistence, duty and expiry controls");
        assert arrive(b.draft(),a,false,false,true)==6;
        assert arrive(b.draft(),a,true,true,true)==6;
        assert arrive(b.draft(),a,true,false,false)==6;
        assert arrive(b.draft(),heard(b,false,6,false,false),true,false,true)==8;
        assert arrive(b,a,true,false,true)==10;
        var receipt=b.firm(2).recruitment;
        assert receipt.wages()==4 && receipt.hired()==6 && receipt.posted()==3;
        var bulletin=b.bulletin();
        assert !bulletin.contains(SEEKER) && !bulletin.contains(OWNER) && !bulletin.contains(FORGE.toString());
        if(args.length>0) System.out.println("RECRUIT "+bulletin);
        System.out.println("PASS registered outside applicant doubles wages for an actual ingot, no work without supplies, housing or spare time");
        chair();
        System.out.println("PASS director review, real filing charge, repeat refusal and public anonymity");
    }
}
