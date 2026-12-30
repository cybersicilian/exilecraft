package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.BranchRecord.Result.*;
import static java.lang.Math.*;

/** A single draw decides both the outcome and the cause. Only a funded policy
 * already in force when the crew sets out can acquire evidence. */
final class Underwriting {
    private Underwriting() {}
    enum Cause { WILDS, BEAST, LEVY, LEGACY, EMPTY, PEST, RIVAL }
    record Evidence(int policy,long day,Cause cause,long loss) {
        Evidence(int policy,long day,Cause cause) { this(policy,day,cause,0); }
    }
    record Hazards(int wilds,int beast,int levy) {
        int danger() { return wilds+beast+levy; }
        Cause draw(int roll) {
            if(roll<wilds) return Cause.WILDS;
            if(roll<wilds+beast) return Cause.BEAST;
            return roll<danger()?Cause.LEVY:null;
        }
    }
    static Hazards hazards(Exchange b,long base) {
        int beast=b.perils.active(b.day,Perils.Cause.BEAST)?20:0;
        int levy=b.perils.unrest(b.day)?12:0;
        return new Hazards(clamp(base,5,97-beast-levy),beast,levy);
    }
    static void loss(Exchange b,Firm firm,Cause cause) {
        firm.lastLoss=b.day;
        firm.report(News.EATEN,b.day);
        for(Deal d:b.deals.values()) {
            if(d.kind()!=Kind.POLICY || !d.holder().equals(firm.key()) || b.day<d.opened() || b.day>=d.end()) continue;
            if(proof(b,d)==null) {
                firm.evidence=new Evidence(d.id(),b.day,cause);
                b.entry(firm.key(),notice(b,d));
                b.entry(d.writer(),notice(b,d));
            }
            break;
        }
    }
    static Evidence proof(Exchange b,Deal d) {
        if(d.kind()!=Kind.POLICY || !d.live()) return null;
        var e=b.firms.get(Integer.parseInt(d.holder().substring(1))).evidence;
        return e!=null && e.policy==d.id() && e.day>=d.opened() && e.day<d.end() && e.day<=b.day?e:null;
    }
    /** Old books recorded only a day. Grandfather unknown causes without inventing a witness. */
    static void migrate(Exchange b) {
        for(Deal d:b.deals.values()) if(d.kind()==Kind.POLICY && d.live()) {
            Firm f=b.firms.get(Integer.parseInt(d.holder().substring(1)));
            if(f.evidence==null && f.lastLoss>d.opened() && f.lastLoss<d.end() && f.lastLoss<=b.day)
                f.evidence=new Evidence(d.id(),f.lastLoss,Cause.LEGACY);
        }
    }
    /** Insure only the net bounty at risk. The smaller award already
     * reduces the crew's wage. Nothing becomes public before filing. */
    static boolean shortfall(Exchange b,Firm company,int policy,long witnessed,long bounty,long award,Expeditions.Outcome result) {
        Deal d=b.deals.get(policy);
        if(d==null || d.kind()!=Kind.POLICY || !company.key().equals(d.holder()) ||
                d.opened()>witnessed || b.day>=d.end() || proof(b,d)!=null) return false;
        long loss=(bounty-bounty/4)-(award-award/4);
        if(loss<=0) return false;
        Cause cause=switch(result) {
            case PEST -> Cause.PEST;
            case RIVAL -> Cause.RIVAL;
            case CLEAR -> Cause.EMPTY;
            default -> throw new IllegalArgumentException("No shortfall on this writ");
        };
        company.evidence=new Evidence(d.id(),witnessed,cause,loss);
        b.entry(company.key(),notice(b,d));
        b.entry(d.writer(),notice(b,d));
        return true;
    }
    private static long benefit(Deal d,Evidence e) {
        return e.loss>0?min(d.face(),e.loss):d.face();
    }
    private static boolean excluded(Deal d,Evidence e) {
        return e.cause==Cause.PEST || (e.cause==Cause.LEVY || e.cause==Cause.EMPTY || e.cause==Cause.RIVAL) && d.fee()*4<d.face();
    }
    static String notice(Exchange b,Deal d) {
        Evidence e=proof(b,d);
        if(e==null) return "";
        String reason=switch(e.cause) {
            case EMPTY -> "Empty tomb · net loss "+DeskMoney.amount(e.loss);
            case PEST -> "Act below IV · nuisance schedule";
            case RIVAL -> "Final blow uncredited · net loss "+DeskMoney.amount(e.loss);
            case LEVY -> "Armed tax collector";
            case WILDS -> "Wilderness loss";
            case BEAST -> "Beast raid";
            case LEGACY -> "Old register";
        };
        String exclusion=e.cause==Cause.PEST?" · never covered, pays "+DeskMoney.amount(0):
            e.cause==Cause.RIVAL?" · no rival rider, pays "+DeskMoney.amount(0):e.cause==Cause.EMPTY?" · no prize rider, pays "+DeskMoney.amount(0):" · toll exclusion, pays "+DeskMoney.amount(0);
        return reason+" · day "+e.day+(excluded(d,e)?exclusion:" · pays "+DeskMoney.amount(benefit(d,e)));
    }
    static BranchRecord.Result adjudicate(Exchange b,Deal d) {
        Evidence e=proof(b,d);
        if(e==null) return LAPSED;
        boolean disputed=excluded(d,e);
        long paid=benefit(d,e);
        if(!disputed) {
            b.pay(lock(d.id()),d.holder(),paid);
            income(b,d.holder(),paid);
            expense(b,d.writer(),paid);
        }
        b.writs.settled(b,d,disputed?0:paid);
        String denial=e.cause==Cause.PEST?"Denied · A monster below Act IV is a pest. Your receipt for its teeth is admissible as a dental expense.":
                e.cause==Cause.RIVAL?"Denied · A successful bystander is an act of competition, excluded under the basic policy.":
                e.cause==Cause.EMPTY?"Denied · absence of treasure is not a species of monster":
                "Toll exclusion upheld · the bite marks carry a seal";
        String receipt=disputed?denial:"Claim paid "+paid;
        b.entry(d.holder(),receipt);
        b.entry(d.writer(),receipt);
        var firm=b.firms.get(Integer.parseInt(d.holder().substring(1)));
        if(!firm.failed) firm.report(disputed?News.DISPUTE:News.RECOVERY,b.day);
        return disputed?DENIED:CLAIM;
    }
}
