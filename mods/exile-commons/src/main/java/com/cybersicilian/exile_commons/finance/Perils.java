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
        FLOOD, WILDFIRE, TORNADO, SACK, PLAGUE, WAR, CONTEST, REVOLT, PARTITION, BEAST, LEAN, MILL, CROP, GRAIN, FREIGHT, BASKET, WRECK, LABOUR, GRANT, STRIKE;
        boolean covered() { return this==FLOOD || this==WILDFIRE || this==TORNADO; }
    }
    record Entry(Cause cause,long day,long lost,long paid,Harvests.Comparison harvest) {}
    private boolean lean,mill;
    private long landed=-7;
    static final String CARGO="cargo";
    void manifest(Exchange b,boolean imports,boolean wreck,long cash) {
        if(imports) landed=b.day;
        if(wreck) record(b,Cause.WRECK,b.day,cash);
    }
    // One of each at the local counter. Missing prices are not free food.
    private Map<Long,Long> basket=new TreeMap<>();
    void prices(Exchange b,Map<String,Long> prices) {
        long day=b.day;
        basket.keySet().removeIf(d->d<day-7);
        if(basket.containsKey(day)) return;
        long cost=0;
        for(String food:List.of("grain","produce","meals")) {
            long price=prices.getOrDefault(food,0L);
            if(price<=0 || price>1_000_000) return;
            cost+=price;
        }
        Long previous=basket.get(day-7);
        basket.put(day,cost);
        if(previous!=null && cost*4>=previous*5 && !pressure(day)) record(b,Cause.BASKET,day,0);
    }
    boolean pressure(long day) {
        long observed=seen.getOrDefault(Cause.BASKET,-10L);
        return observed<=day && day-observed<3;
    }
    private Map<String,Long> late=new TreeMap<>();
    private Map<Cause,Long> seen=new TreeMap<>();
    private final List<Entry> log=new ArrayList<>();

    void restore() { basket=new TreeMap<>(basket); seen=new TreeMap<>(seen); late=new TreeMap<>(late); }
    List<Entry> filings(long day) {
        return log.stream().filter(e->e.day<=day).toList();
    }
    boolean active(long day,Cause cause) {
        long observed=seen.getOrDefault(cause,-10L);
        return observed<=day && day-observed<7;
    }
    boolean assay(long day) {
        return active(day,Cause.GRANT) && Objects.equals(seen.get(Cause.GRANT),seen.get(Cause.STRIKE));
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
    void measure(Exchange b,Map<String,Double> harvest,Map<String,Double> shortfalls) {
        b.harvests.close(b,harvest);
        late.values().removeIf(day->day+3<=b.day);
        long total=0;
        for(var entry:shortfalls.entrySet()) {
            long missing=(long)floor(entry.getValue()+1e-8);
            if(missing<=0) continue;
            total=min(1_000_000_000_000L,addExact(total,missing));
            if(Set.of("ore","timber","grain","produce").contains(entry.getKey())) late.put(entry.getKey(),b.day);
        }
        if(total>0) record(b,Cause.FREIGHT,b.day,total);
    }
    boolean atRisk(long day,String good) {
        long missed=late.getOrDefault(good,-4L);
        return missed<=day && day-missed<3 || good.equals("produce") && active(day,Cause.CROP)
                || good.equals("grain") && active(day,Cause.GRAIN);
    }
    static void harvest(Exchange b,String crop,Harvests.Comparison receipt) {
        record(b,crop.equals("grain")?Cause.GRAIN:Cause.CROP,b.day,0,receipt);
    }

    public static boolean record(Exchange b,Cause cause,long day,long lost) {
        return record(b,cause,day,lost,null);
    }
    private static boolean record(Exchange b,Cause cause,long day,long lost,Harvests.Comparison harvest) {
        Perils r=b.perils;
        if((cause==Cause.LABOUR?lost<1 || lost>63:cause==Cause.FREIGHT?lost<1:!cause.covered() && cause!=Cause.SACK && cause!=Cause.WRECK && lost!=0) || day<0 || lost<0 || day< b.day || r.seen.getOrDefault(cause,-1L)>=day) return false;
        long before=b.census(),paid=0;
        if((cause.covered() || cause==Cause.WRECK) && lost>0) for(Deal d:List.copyOf(b.deals.values())) {
            if(d.kind()!=Kind.CALAMITY || !d.asset().equals(cause==Cause.WRECK?CARGO:CASH) ||
               cause==Cause.WRECK && d.opened()>=day || !TOWN.equals(d.holder()) || d.opened()>day || d.end()<=day) continue;
            paid=min(lost,d.face());
            b.pay(lock(d.id()),TOWN,paid);
            BranchRecord.record(b,d,BranchRecord.Result.CLAIM);
            b.entry(d.writer(),cause+" claim paid "+paid);
            expense(b,d.writer(),paid);
            finish(b,d);
            break;
        }
        r.seen.put(cause,day);
        // A concession on a neighbouring tract is private. Only what this
        // town actually borrows, receives or spends can appear in a filing.
        if(cause!=Cause.GRANT && cause!=Cause.STRIKE) {
            r.log.add(new Entry(cause,day,lost,paid,harvest));
            if(r.log.size()>4) r.log.removeFirst();
        }
        b.revision=incrementExact(b.revision);
        b.audit();
        require(b.census()==before,"Unbalanced indemnity");
        return true;
    }

    /** No speculative insurance on someone else's stores. A town buys only if it
     * can still meet debt and keep a cash floor. Compare cap per bead of premium. */
    void insure(Exchange b,int people) {
        if(landed<=b.day && b.day-landed<7) insure(b,people,CARGO);
        insure(b,people,CASH);
    }
    private void insure(Exchange b,int people,String property) {
        if(people==0 || b.deals.size()>230 || b.cash(TOWN)<=due(b,TOWN)+max(10,people*2L)) return;
        if(b.deals.values().stream().anyMatch(d->d.kind()==Kind.CALAMITY && property.equals(d.asset()) && d.live() && d.end()>b.day)) return;
        for(Firm f:b.firms.values()) {
            if(f.failed || f.missed>0 || !(f.kind==Trade.HOARD || f.kind==Trade.INSURER && CorporateControl.resident(b,f))) continue;
            long cap=min(24,Banking.liquid(b,f)/2);
            if(cap<6 || b.deals.size()>=240 || b.deals.values().stream().anyMatch(d->d.kind()==Kind.CALAMITY && property.equals(d.asset()) && f.key().equals(d.writer()))) continue;
            long premium=min(cap/4,ceilDiv(cap,f.kind==Trade.INSURER?8L:6L));
            if(property.equals(CARGO) && active(b.day,Cause.WRECK)) premium=cap/4;
            offer(b,f.key(),Kind.CALAMITY,property,1,cap,premium,7);
        }
        Deal best=null;
        long budget=(b.cash(TOWN)-due(b,TOWN)-max(10,people*2L))/4;
        for(Deal d:b.deals.values()) {
            if(d.kind()!=Kind.CALAMITY || !property.equals(d.asset()) || d.live() || d.end()-b.day<5 || d.fee()>budget ||
                    d.face()<4*d.fee() || d.writer().equals(TOWN)) continue;
            if(best==null || d.face()*best.fee()>best.face()*d.fee()) best=d;
        }
        if(best!=null) take(b,TOWN,best);
    }
}
