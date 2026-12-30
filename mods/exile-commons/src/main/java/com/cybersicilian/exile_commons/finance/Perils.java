package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** Filed by the authority that actually measured the loss. A fire policy is
 * single-use and pays a bead per whole unit destroyed, up to its funded cap.
 * Siege, disease and disputed titles are evidence for credit, never fire claims. */
public final class Perils {
    public enum Cause {
        FLOOD, WILDFIRE, TORNADO, SACK, PLAGUE, WAR, CONTEST, REVOLT, PARTITION, BEAST, LEAN, MILL;
        boolean covered() { return this==FLOOD || this==WILDFIRE || this==TORNADO; }
    }
    record Entry(Cause cause,long day,long lost,long paid) {}
    private boolean lean,mill;
    private Map<Cause,Long> seen=new TreeMap<>();
    private final List<Entry> log=new ArrayList<>();

    void restore() { seen=new TreeMap<>(seen); }
    List<Entry> filings(long day) {
        return log.stream().filter(e->e.day<=day).toList();
    }
    boolean active(long day,Cause cause) {
        long observed=seen.getOrDefault(cause,-10L);
        return observed<=day && day-observed<7;
    }
    boolean unrest(long day) {
        return active(day,Cause.CONTEST) || active(day,Cause.WAR) || active(day,Cause.SACK)
                || active(day,Cause.REVOLT) || active(day,Cause.PARTITION);
    }

    // Only observed changes enter the bulletin. Daily decisions use current conditions.
    void observe(Exchange b,boolean leanCrop,boolean millRunning) {
        if(!lean && leanCrop) record(b,Cause.LEAN,b.day,0);
        if(!mill && millRunning) record(b,Cause.MILL,b.day,0);
        lean=leanCrop;
        mill=millRunning;
    }
    public static boolean record(Exchange b,Cause cause,long day,long lost) {
        Perils r=b.perils;
        if((!cause.covered() && cause!=Cause.SACK && lost!=0) || day<0 || lost<0 || day< b.day || r.seen.getOrDefault(cause,-1L)>=day) return false;
        long before=b.census(),paid=0;
        if(cause.covered() && lost>0) for(Deal d:List.copyOf(b.deals.values())) {
            if(d.kind()!=Kind.CALAMITY || !TOWN.equals(d.holder()) || d.opened()>day || d.end()<=day) continue;
            paid=min(lost,d.face());
            b.pay(lock(d.id()),TOWN,paid);
            BranchRecord.record(b,d,BranchRecord.Result.CLAIM);
            b.entry(d.writer(),cause+" claim paid "+paid);
            expense(b,d.writer(),paid);
            finish(b,d);
            break;
        }
        r.seen.put(cause,day);
        r.log.add(new Entry(cause,day,lost,paid));
        if(r.log.size()>4) r.log.removeFirst();
        b.revision=incrementExact(b.revision);
        b.audit();
        require(b.census()==before,"Unbalanced indemnity");
        return true;
    }

    /** No speculative insurance on someone else's stores. A town buys only if it
     * can still meet debt and keep a cash floor. Compare cap per bead of premium. */
    void insure(Exchange b,int people) {
        if(people==0 || b.deals.size()>230 || b.cash(TOWN)<=due(b,TOWN)+max(10,people*2L)) return;
        if(b.deals.values().stream().anyMatch(d->d.kind()==Kind.CALAMITY && d.live() && d.end()>b.day)) return;
        for(Firm f:b.firms.values()) {
            if(f.failed || f.missed>0 || !(f.kind==Trade.HOARD || f.kind==Trade.INSURER && f.director.startsWith("n"))) continue;
            long cap=min(24,Banking.liquid(b,f)/2);
            if(cap<6 || b.deals.size()>=240 || b.deals.values().stream().anyMatch(d->d.kind()==Kind.CALAMITY && f.key().equals(d.writer()))) continue;
            long premium=min(cap/4,ceilDiv(cap,f.kind==Trade.INSURER?8L:6L));
            offer(b,f.key(),Kind.CALAMITY,CASH,1,cap,premium,7);
        }
        Deal best=null;
        long budget=(b.cash(TOWN)-due(b,TOWN)-max(10,people*2L))/4;
        for(Deal d:b.deals.values()) {
            if(d.kind()!=Kind.CALAMITY || d.live() || d.end()-b.day<5 || d.fee()>budget ||
                    d.face()<4*d.fee() || d.writer().equals(TOWN)) continue;
            if(best==null || d.face()*best.fee()>best.face()*d.fee()) best=d;
        }
        if(best!=null) take(b,TOWN,best);
    }
}
