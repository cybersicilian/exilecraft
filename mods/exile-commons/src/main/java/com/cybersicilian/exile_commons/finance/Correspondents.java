package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** The borrowing branch alone owns the deed. A lender's register is a claim,
 * never a second balance. A closed route strands actual collections in custody. */
public final class Correspondents {
    record Circular(int serial,Kind kind,long amount,long interest,long end,boolean inGoodStanding,boolean bridge) {}
    private record Advance(int lender,int serial,Kind kind,long principal,long promised,long end,long returned,boolean impaired) {}
    public record Pair(Exchange source,Exchange destination,long principal,long recovered) {}
    private Map<String,Advance> advances=new TreeMap<>();
    private Map<Integer,Long> mandates=new TreeMap<>();
    private long sent=-1;
    // A branch can have one uncollected advance. Only report what its
    // teller has actually received. No address, route or remote ledger state.
    record Exposure(long principal,long promised,long collected,long due,boolean impaired) {}
    Exposure report(int id) {
        for(var loan:advances.values()) if(loan.lender==id)
            return new Exposure(loan.principal,loan.promised,loan.returned,loan.end,loan.impaired);
        return null;
    }
    void restore() { advances=new TreeMap<>(advances); mandates=new TreeMap<>(mandates); }
    void audit(Exchange b) {
        require(advances.size()<=64 && mandates.size()<=64,"Branch register full");
        Set<Integer> lenders=new HashSet<>();
        for(var loan:advances.values())
            require(lenders.add(loan.lender) && b.firms.containsKey(loan.lender) && loan.serial>0 && loan.principal>0 && loan.promised>loan.principal
                    && loan.returned>=0 && loan.returned<=loan.promised,"Invalid correspondent claim");
    }
    boolean owed(int id) { return advances.values().stream().anyMatch(a->a.lender==id); }
    void revoke(int id) { mandates.remove(id); }
    void mandate(Exchange b,Firm bank,long cap) {
        require(isBank(b,bank.key()) && bank.id!=1,"A bank or cooperative is required");
        if(cap==0) mandates.remove(bank.id);
        else {
            require(cap<=Banking.liquid(b,bank)/2,"Keep at least half the available capital");
            mandates.put(bank.id,cap);
        }
    }
    List<String> statement(int id) {
        List<String> lines=new ArrayList<>();
        if(mandates.containsKey(id)) lines.add("Branch credit limit "+mandates.get(id)+" · one loan");
        for(var a:advances.values()) if(a.lender==id) lines.add("Branch "+a.kind+" · day "+a.end+
            " · "+a.principal+" sent · "+a.returned+" of "+a.promised+" received"+(a.impaired?" · in recovery":""));
        return lines;
    }
    /** Observations travel with the same letter as ore quotes. No world lookup
     * is possible from an envelope. Maturity, serial and price are rechecked. */
    static List<Circular> observe(Exchange b) {
        var rows=new ArrayList<Circular>();
        for(var d:b.deals.values()) {
            if(d.live() || d.end()<=b.day || d.kind()!=Kind.BOND && d.kind()!=Kind.SOVEREIGN) continue;
            var requesting=Refinancing.issuer(b,d);
            boolean good;
            if(requesting!=null) good=Refinancing.current(b,requesting);
            else if(d.kind()==Kind.SOVEREIGN) good=b.projects.barredUntil<=b.day && !b.perils.unrest(b.day);
            else {
                var issuer=b.firms.get(Integer.parseInt(d.writer().substring(1)));
                good=issuer!=null && !issuer.failed && issuer.missed==0 && issuer.lastRun>=0 &&
                    issuer.earnings()+b.cash(issuer.key())>=due(b,issuer.key())+d.face()+d.fee();
            }
            rows.add(new Circular(d.id(),d.kind(),d.face(),d.fee(),d.end(),good,requesting!=null));
            if(rows.size()>=4) break;
        }
        return rows;
    }
    private static String key(UUID destination,int id) { return destination+"/"+id; }
    private static String account(UUID source,int id) { return "r"+source+"/"+id; }

    /** Pure preview on two saved snapshots. The server thread replaces both
     * references together. A second pass has no transferable beads or open deed. */
    public static Pair clear(UUID source,Exchange from,UUID destination,Exchange to,boolean open) {
        if(!open || source.equals(destination) || from==to || from.day!=to.day || from.day<0) return null;
        boolean outstanding=from.branches.advances.keySet().stream().anyMatch(k->k.startsWith(destination+"/"));
        if(!outstanding && !from.dispatches.hasCredit(destination.toString(),from.day)) return null;
        long before=addExact(from.census(),to.census());
        var a=from.draft();
        var b=to.draft();
        long returned=outstanding?a.branches.collect(a,b,source,destination):0;
        long sent=a.branches.lend(a,b,source,destination);
        if(returned<0 && sent==0) return null;
        if(!outstanding && sent==0) return null;
        a.revision=incrementExact(a.revision);
        b.revision=incrementExact(b.revision);
        a.audit(); b.audit();
        require(addExact(a.census(),b.census())==before,"Cross-branch imbalance");
        return new Pair(a,b,sent,max(0,returned));
    }
    private long lend(Exchange a,Exchange b,UUID source,UUID destination) {
        if(sent>=a.day || advances.size()>=64 || a.perils.unrest(a.day)) return 0;
        for(var bank:Banking.lenders(a)) {
            if(bank.missed>0 || owed(bank.id)) continue;
            boolean automatic=bank.id==1 || CorporateControl.resident(a,bank);
            long limit=min(Banking.headroom(a,bank)/2,automatic?10:mandates.getOrDefault(bank.id,0L));
            if(limit==0) continue;
            for(var quote:a.dispatches.offers(destination.toString(),a.day,bank.id==1)) {
                if(!Associations.mandate(bank.association,quote.kind)) continue;
                if(!quote.inGoodStanding || quote.amount>limit || quote.interest>quote.amount/2 ||
                    quote.end<=a.day+1 || quote.end>a.day+14 || quote.amount<2) continue;
                var d=b.deals.get(quote.serial);
                if(d==null || d.live() || d.kind()!=quote.kind || d.end()!=quote.end ||
                    d.face()!=quote.amount || d.fee()!=quote.interest) continue;
                // The lender acts on the delivered circular. The accepting
                // counter checks that the exact offer is still open for draw.
                if(quote.bridge && !Refinancing.willing(a,bank)) continue;
                var requesting=Refinancing.issuer(b,d);
                if(quote.bridge!=(requesting!=null) || requesting!=null && !Refinancing.current(b,requesting)) continue;
                var proxy=account(source,d.id());
                require(b.cash(proxy)==0,"Unsettled remittance");
                a.change(bank.key(),CASH,-d.face());
                b.change(proxy,CASH,d.face());
                take(b,proxy,d);
                advances.put(key(destination,d.id()),new Advance(bank.id,d.id(),d.kind(),d.face(),d.face()+d.fee(),d.end(),0,false));
                bank.events.addFirst(new BranchRecord.Entry(a.day,d.kind(),false,BranchRecord.Result.SIGNED));
                if(bank.events.size()>5) bank.events.removeLast();
                mandates.remove(bank.id);
                sent=a.day;
                a.entry(bank.key(),"Branch advance "+d.face()+" · due day "+d.end());
                return d.face();
            }
        }
        return 0;
    }
    private long collect(Exchange a,Exchange b,UUID source,UUID destination) {
        long total=-1;
        for(var e:new TreeMap<>(advances).entrySet()) {
            Advance loan=e.getValue();
            if(!e.getKey().equals(key(destination,loan.serial)) || b.deals.containsKey(loan.serial)) continue;
            String proxy=account(source,loan.serial);
            long paid=b.cash(proxy);
            boolean remains=b.estates.owed(proxy);
            if(remains && paid==0 && loan.impaired) continue;
            var bank=a.firms.get(loan.lender);
            b.change(proxy,CASH,-paid);
            a.change(bank.key(),CASH,paid);
            total=addExact(max(0,total),paid);
            long received=addExact(loan.returned,paid);
            require(received<=loan.promised,"Overpaid remittance");
            // Recognise the shortfall once. Later recoveries reverse that
            // write-down as cash arrives, never on the strength of a claim.
            if(loan.impaired) income(a,bank.key(),paid);
            else {
                income(a,bank.key(),max(0,received-loan.principal));
                expense(a,bank.key(),max(0,loan.principal-received));
            }
            if(remains) advances.put(e.getKey(),new Advance(bank.id,loan.serial,loan.kind,loan.principal,loan.promised,loan.end,received,true));
            else advances.remove(e.getKey());
            if(!loan.impaired || !remains) {
                bank.events.addFirst(new BranchRecord.Entry(a.day,loan.kind,false,
                    received<loan.promised?BranchRecord.Result.DEFAULT:BranchRecord.Result.REPAID));
                if(bank.events.size()>5) bank.events.removeLast();
            }
            if(received<loan.promised) bank.report(News.DEFAULT,a.day);
            a.entry(bank.key(),"Branch collection "+received+" of "+loan.promised);
        }
        return total;
    }
}
