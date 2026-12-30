package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckHearing {
    static final String OFFICER="p-bearer",PATRON="p-patron";
    static Exchange writ() {
        Exchange b=new Exchange();
        b.day=1;
        CheckControl.found(b,OFFICER,Trade.VENTURE,6);
        b.change(PATRON,CASH,24);
        b.act(PATRON,0,b.revision,"offer writ beads 1 24 2 7");
        b.act(OFFICER,0,b.revision,"manage 2 take 5");
        return b;
    }
    static void denied(Exchange b,String who) {
        String saved=b.save();
        try {
            b.act(who,0,b.revision,"hearing 5");
            throw new AssertionError("Unwitnessed hearing");
        } catch(IllegalArgumentException ok) { assert b.save().equals(saved); }
    }
    static void cover(int cap,int premium,boolean early,boolean automatic) {
        Exchange b=new Exchange();
        b.day=1;
        CheckControl.found(b,OFFICER,Trade.VENTURE,6);
        CheckControl.found(b,"n-insurer",Trade.INSURER,12);
        b.change(PATRON,CASH,24);
        Contracts.offer(b,"f5",Contracts.Kind.POLICY,CASH,1,cap,premium,4);
        b.act(PATRON,0,b.revision,"offer writ beads 1 24 2 7");
        if(early) b.act(OFFICER,0,b.revision,"manage 2 take 8");
        b.act(OFFICER,0,b.revision,"manage 2 take 9");
        if(!early) b.act(OFFICER,0,b.revision,"manage 2 take 8");
        assert b.writs.witness(b,OFFICER,2,false,false,false);
        b.day=2;
        assert Underwriting.proof(b,b.deals.get(8))==null;
        var before=b.draft();
        b.act(OFFICER,0,b.revision,"file 9");
        b=b.draft();
        int paid=early && premium*4>=cap?Math.min(9,cap):0;
        if(early) {
            var text=TradingDesk.review(before,b,OFFICER,"file 9",0,0);
            assert text.contains("net loss "+DeskMoney.amount(9)) && text.contains("pays "+DeskMoney.amount(paid));
        } else assert Underwriting.proof(b,b.deals.get(8))==null;
        if(automatic) {
            b.day=5;
            Contracts.settle(b);
        } else b.act(OFFICER,0,b.revision,"manage 2 claim 8");
        assert b.cash("f5")==24+premium-paid && b.cash("f2")==12-2-premium+9+paid;
        assert b.cash(PATRON)==14 && b.cash(OFFICER)==3 && b.census()==62 && !b.deals.containsKey(8);
        assert b.firm(5).earnings()==premium-paid;
        b.audit();
    }
    public static void main(String[] args) {
        cover(12,3,true,false);
        cover(8,2,true,true);
        cover(12,2,true,false);
        cover(12,3,false,true);
        System.out.println("PASS net empty-tomb indemnity, cap, exclusion, expiry, post-departure refusal and insurer loss");
        var book=writ();
        String publicBefore=book.bulletin();
        assert book.writs.witness(book,OFFICER,2,false,true,true,true);
        assert book.bulletin().equals(publicBefore);
        book.day=2;
        book=book.draft();
        denied(book,PATRON);
        Exchange ordinary=book.draft();
        ordinary.act(OFFICER,0,ordinary.revision,"file 5");
        assert ordinary.cash(TOWN)==8 && ordinary.firm(2).earnings()==8;
        assert TradingDesk.review(book,ordinary,OFFICER,"file 5",0,0).contains("saves "+DeskMoney.amount(3));
        var s=TradingDesk.read(TradingDesk.view(book,OFFICER,0,"Port",0,List.of()).encode());
        var form=Products.create(s,"c2").stream().filter(f->f.label().equals("Salvage Hearing")).findFirst().orElseThrow();
        String order=CheckDesk.defaults(form);
        assert order.equals("hearing 5");
        var decision=book.draft();
        decision.act(OFFICER,0,decision.revision,order);
        assert decision.firm(2).earnings()==11 && decision.cash(TOWN)==4 && decision.cash(OFFICER)==6;
        assert decision.cash(HOARD)==2 && decision.firm(1).earnings()==2;
        assert decision.cash(PATRON)==2 && decision.census()==ordinary.census() && decision.census()==37;
        String receipt=TradingDesk.review(book,decision,OFFICER,order,0,0);
        assert receipt.contains("court fee "+DeskMoney.amount(1)) && receipt.contains(DeskMoney.amount(11)+" net");
        denied(decision.draft(),OFFICER);
        String report=decision.bulletin();
        assert report.contains("HEARING") && !report.contains("testimony") && !report.contains(OFFICER);
        if(args.length>0) System.out.println("COURT "+report);
        System.out.println("PASS private proof, matched kin charges, funded hearing, one filing, court fee and actual net");
        Exchange old=Exchange.load(book.save().replace(",\"testimony\":true,\"policy\":0",""));
        assert !old.writs.hearing(old,OFFICER);
        denied(old,OFFICER);
        old.act(OFFICER,0,old.revision,"file 5");
        assert old.cash(TOWN)==8;
        Exchange removed=book.draft();
        removed.firm(2).director="p-other";
        denied(removed,OFFICER);
        book.day=8;
        denied(book,OFFICER);
        Contracts.settle(book);
        assert book.cash(PATRON)==26 && book.cash(HOARD)==1;
        var clear=writ();
        assert clear.writs.witness(clear,OFFICER,2,false,false,true,true);
        clear.day=2;
        denied(clear,OFFICER);
        System.out.println("PASS legacy evidence, wrong officer, expiry and absent prize cannot create a new court entitlement");
    }
}
