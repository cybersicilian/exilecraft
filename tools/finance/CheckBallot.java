package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Endowments are explicit. Every voting share comes from an actual issue. */
public final class CheckBallot {
    static final String A="p-nominee",B="p-backer",OLD="p-founder",COMMON="c2";
    private static void buy(Exchange b,String who,int shares) {
        b.change(who,CASH,shares*20L);
        b.order(who,COMMON,true,shares,20);
    }
    private static Exchange open() {
        var b=new Exchange();
        b.day=1;
        CheckEffects.start(b,OLD,Trade.SHOP);
        return b;
    }
    private static void reject(Exchange book,String who,String order) {
        var b=book.draft();
        try { b.act(who,0,b.revision,order); throw new AssertionError(order); }
        catch(IllegalArgumentException expected) { }
    }
    private static Ballot.Notice board(Exchange b,String who) {
        String statement=TradingDesk.view(b,who,0,"Seat",0,List.of()).encode();
        for(String secret:List.of(OLD,A,B,"n-clerk","n-investor")) assert !statement.contains(secret);
        var s=TradingDesk.read(statement);
        var p=s.stocks().stream().filter(q->q.asset().equals("p2")).findFirst().orElseThrow();
        var common=s.common(p);
        assert s.preferred(common).equals(p);
        return common.board();
    }
    private static String action(Exchange b,String who,String label) {
        return board(b,who).choices().stream().filter(c->c.label().contains(label)).findFirst().orElseThrow().order();
    }
    private static String election() {
        var b=open();
        buy(b,A,2);
        buy(b,B,1);
        b.change("p-pref",CASH,21);
        b.order("p-pref","p2",true,1,21);
        long before=b.census();
        assert board(b,"p-pref").choices().isEmpty();
        reject(b,"p-pref","elect 2");
        reject(b,"p-visitor","elect 2 incumbent");
        reject(b,OLD,"manage 2 elect 2 incumbent");
        String stand=action(b,A,"Stand · Retain");
        assert stand.equals("elect 2 retain");
        b.act(A,0,b.revision,stand);
        assert b.manages(OLD,2) && !b.firm(2).retain && board(b,A).cast()==2;
        String support=action(b,B,"#1");
        assert support.equals("elect 2 back 1");
        assert action(b,A,"Yours").equals("elect 2 abstain");
        reject(b,A,support);
        reject(b,B,"elect 2 back 2");
        reject(b,B,"elect 2 back 1 extra");
        var draft=b.draft();
        draft.act(B,0,b.revision,support);
        var review=TradingDesk.review(b,draft,B,support,0,0);
        assert review.contains("3 of 5") && review.contains("Replaces") && review.contains("Retain Earnings");
        assert b.manages(OLD,2) && b.census()==before;
        long stale=b.revision;
        b.act(B,0,b.revision,support);
        assert b.save().equals(draft.save()) && b.save().equals(b.draft().save());
        try { b.act(B,0,stale,support); throw new AssertionError(); } catch(IllegalArgumentException expected) { }
        assert b.manages(A,2) && !b.manages(OLD,2) && b.firm(2).retain && b.census()==before;
        reject(b,OLD,"dividend 2");
        reject(b,B,support);
        String report=b.bulletin();
        assert report.contains("\"meeting\":[3,1]") && report.contains("ELECTION");
        assert !report.contains(A) && !report.contains(OLD) && !report.contains(B) && !report.contains("slate");
        var past=b.draft();
        b.act(B,0,b.revision,action(b,B,"Withdraw"));
        assert board(b,A).cast()==2 && TradingDesk.review(past,b,B,"elect 2 abstain",0,0).contains("Withdraw");
        return report;
    }
    private static void custody() {
        var b=open();
        buy(b,A,1);
        buy(b,B,1);
        long start=b.census();
        b.act(A,0,b.revision,"elect 2 retain");
        b.act(B,0,b.revision,"elect 2 back 1");
        assert b.manages(OLD,2); // 2/4 is a tie
        b.act(A,0,b.revision,"elect 2 pay");
        assert board(b,B).cast()==1;
        reject(b,B,"elect 2 back 1");
        b.act(B,0,b.revision,"elect 2 back 2");
        b.act(A,0,b.revision,"offer call c2 1 3 1 4");
        int contract=b.next-1;
        assert board(b,B).cast()==2 && b.get(A,COMMON)==0;
        b.change("p-buyer",CASH,4);
        b.act("p-buyer",0,b.revision,"take "+contract);
        b.act("p-buyer",0,b.revision,"exercise "+contract);
        assert board(b,B).cast()==0 && b.census()==start+4;
        reject(b,B,"elect 2 back 2");
        buy(b,A,1);
        assert board(b,B).cast()==0;
        b.act(A,0,b.revision,"elect 2 retain");
        b.act(A,0,b.revision,"sell c2 1 1");
        assert board(b,B).cast()==1 && b.get(A,COMMON)==0;
        b.change(B,CASH,1);
        b.order(B,COMMON,true,1,1);
        assert board(b,B).cast()==0;
        b.inherit(B,"p-heir");
        assert board(b,"p-heir").cast()==0;
        b.audit();
    }
    private static Exchange family(boolean married,boolean fed) {
        var b=open();
        buy(b,"n-clerk",2);
        buy(b,"n-family",1);
        b.firm(2).clerk="n-clerk";
        var d=new MarketDay(b);
        d.local=true; d.treasury=12;
        d.people.add(new MarketDay.Resident("n-clerk",6,1,65,true,"shopkeeper",1));
        d.people.add(new MarketDay.Resident("n-family",6,1,65,fed,"miner",1));
        if(married) {
            d.households.married("n-clerk","n-family");
            d.households.married("n-family","n-clerk");
        }
        var opening=b.census();
        d.run(new MarketDay.Conditions(2,95,false,false,1,7));
        assert d.purses.values().stream().allMatch(p->p==6);
        assert b.census()+d.treasury==opening+12;
        return b;
    }
    private static Exchange institutional(Trade kind,boolean solvent,boolean autonomous) {
        var b=open();
        var investor=CheckEffects.start(b,autonomous?"n-investor":"p-banker",kind);
        buy(b,A,2);
        b.order(investor.key(),COMMON,true,1,20);
        b.firm(2).retain=true;
        if(solvent) {
            b.change("p-client",CASH,15);
            b.pay("p-client","f2",15);
            b.firm(2).income+=15;
        }
        b.act(A,0,b.revision,"elect 2 pay");
        long before=b.census();
        var d=new MarketDay(b);
        d.treasury=40; d.local=true;
        d.run(new MarketDay.Conditions(5,90,false,false,1,14));
        assert b.census()+d.treasury==before+40;
        return b;
    }
    private static void migration() {
        var b=open();
        buy(b,A,3);
        var before=b.draft();
        b.act(A,0,b.revision,"elect 2 pay");
        assert TradingDesk.review(before,b,A,"elect 2 pay",0,0).contains("Resume Dividends");
        String old=before.save().replace("\"ballot\":{\"last\":0,\"slate\":{}},","")
            .replace(",\"ballot\":{\"last\":0,\"slate\":{}}","");
        assert !old.contains("ballot");
        var restored=Exchange.load(old);
        assert before.save().equals(restored.save());
        var ballot=restored.firm(2);
        ballot.votes.put(A,A);
        ballot.votes.put("p-gone",A);
        var resealed=restored.draft();
        assert board(resealed,B).cast()==3 && resealed.manages(OLD,2);
        assert resealed.save().equals(resealed.draft().save());
    }
    public static void main(String[] args) {
        String report=election();
        System.out.println("PASS anonymous player nomination, minority coalition, real authority transfer, turnout, preview and replay");
        migration();
        System.out.println("PASS older books without a slate, legacy voting rights, unchanged board and immediate majority policy preview");
        custody();
        System.out.println("PASS changed platform, tie, pledge, exercise, sale, exit and re-entry without revived votes");
        assert family(true,true).manages("n-clerk",2);
        assert family(false,true).manages(OLD,2);
        assert family(true,false).manages(OLD,2);
        System.out.println("PASS co-resident household supports an actual worker-owner, unrelated or hungry household abstains from the coalition");
        for(Trade kind:List.of(Trade.BANK,Trade.INDEX,Trade.FUND)) {
            var yes=institutional(kind,true,true);
            assert yes.manages(A,2) && !yes.firm(2).retain && yes.firm(2).paid==15 && yes.cash(A)==6;
            assert institutional(kind,false,true).manages(OLD,2);
            assert institutional(kind,true,false).manages(OLD,2);
        }
        System.out.println("PASS independent banks and funds change board and payments, reject unfunded distribution and respect managed authority");
        if(args.length>0) System.out.println("BALLOT "+report);
    }
}
