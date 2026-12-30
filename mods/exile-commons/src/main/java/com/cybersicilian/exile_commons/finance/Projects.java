package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** Public works use one town's book. The caller commits the detached draft and
 * the matching physical shipment together on the simulation thread. */
public final class Projects {
    public enum Need {
        FOOD, REPAIR, ROAD, TOOLS, QUARANTINE, OUTFIT;
        boolean rations() { return this==FOOD || this==QUARANTINE; }
    }
    record Trial(long day,int ore) {
        String result() {
            return "Day "+day+" · one tool used. "+(ore==0?"No ore returned. The bond survives the pick.":
                "Two extra ore. One to the crew and one to the town.");
        }
    }
    enum Status { FUNDED, REPAID, DEFAULT }
    record Notice(Need need,String good,int units,int received,long day,long principal,long interest,
                  long end,int lender,Status status,long repaid,Trial trial) {
        Notice tested(Trial result) {
            return new Notice(need,good,units,received,day,principal,interest,end,lender,status,repaid,result);
        }
    }
    public record Quote(Need need,String good,int available,double wanted,long ask,long tollMilli,
                        double loss,String origin) {}
    public record Delivery(int sent,double arrived,long gross,long toll) {}
    Notice last;
    int debt;
    long barredUntil;
    Map<String,Long> mandates=new TreeMap<>();

    void authorize(Exchange b,String who,long cap) {
        require(mandates.size()<1024 || mandates.containsKey(who) || cap==0,"Too many standing instructions");
        if(cap==0) mandates.remove(who);
        else {
            require(cap<=b.cash(who),"Fund the vault first");
            mandates.put(who,cap);
        }
    }
    private record Bid(String who,int firm,long limit,int rate) {}
    private List<Bid> bids(Exchange b,Need need) {
        List<Bid> out=new ArrayList<>();
        for(var e:mandates.entrySet())
            out.add(new Bid(e.getKey(),0,min(e.getValue(),b.cash(e.getKey())),5));
        for(Firm f:b.firms.values()) {
            if(f.failed || f.missed>0 || !CorporateControl.resident(b,f) && f.kind!=Trade.HOARD) continue;
            int rate=switch(f.kind) {
                case COOP -> need.rations()?4:8;
                case HOARD -> "Tithe".equals(f.director)?12:9;
                case BANK -> 10;
                case TRADER -> need==Need.ROAD?6:14;
                case FUND -> 11;
                default -> 0;
            };
            if(rate==0 || f.kind==Trade.HOARD && "Vellum".equals(f.director) && b.danger>65) continue;
            long funds=min(100,Banking.liquid(b,f)/(f.kind==Trade.COOP && need.rations()?2:3));
            if(b.perils.unrest(b.day) && f.kind!=Trade.COOP) {
                if(!need.rations()) continue;
                funds/=2;
            }
            if(funds>0) out.add(new Bid(f.key(),f.id,funds,rate));
        }
        out.sort(Comparator.comparingInt(Bid::rate).thenComparing(Comparator.comparingLong(Bid::limit).reversed())
                .thenComparing(Bid::who));
        return out;
    }
    public static boolean quarantine(Exchange b) {
        return b.perils.active(b.day,Perils.Cause.PLAGUE);
    }
    public static boolean outfitting(Exchange b) {
        return b.perils.active(b.day,Perils.Cause.GRANT);
    }

    /** At most one funded trial before maturity. The pick must still be
     * physically available above local reserves. Risk is the same draw as
     * the regular expedition. One extra unit apiece only on a return. */
    void trial(Exchange b,Firm crew,boolean returned) {
        if(last==null || last.trial!=null || last.need!=Need.OUTFIT || last.status!=Status.FUNDED ||
                last.received<1000 || last.day>=b.day || b.day>=last.end ||
                !b.perils.assay(last.day) || !b.perils.assay(b.day) || crew.kind!=Trade.VENTURE ||
                crew.lastRun!=b.day || b.get(TOWN,"tools")<1) return;
        b.change(TOWN,"tools",-1);
        if(returned) {
            b.change(TOWN,"ore",1);
            b.change(crew.key(),"ore",1);
        }
        last=last.tested(new Trial(b.day,returned?2:0));
        b.entry(crew.key(),last.trial.result());
    }

    void audit(Exchange b) {
        if(last==null || last.trial==null) return;
        require(last.need==Need.OUTFIT && "tools".equals(last.good) && last.received>=1000 &&
            last.trial.day>last.day && last.trial.day<last.end && last.trial.day<=b.day &&
            (last.trial.ore==2 || last.trial.ore==0),"Invalid public assay");
    }
    public boolean eligible(Exchange b) {
        return debt==0 && (last==null || last.day<b.day) && b.day>=barredUntil && b.deals.size()<240 &&
            b.deals.values().stream().noneMatch(d->d.writer().equals(TOWN)&&d.live()&&d.debt());
    }
    /** Buy goods the seller already owns. Annal retains its separate caravan schedule. */
    public int procure(Exchange b,Need need,String good,double missing) {
        if(!eligible(b) || missing<=0) return 0;
        long ask=b.quotes.getOrDefault(good,0L);
        if(ask<=0) return 0;
        for(Firm seller:b.firms.values()) {
            long stock=b.get(seller.key(),good);
            if(seller.failed || stock==0 || !CorporateControl.resident(b,seller)) continue;
            long before=b.census();
            var fill=fund(b,new Quote(need,good,(int)min(12,stock),missing,ask,0,0,""),seller.key());
            if(fill==null) continue;
            b.change(seller.key(),good,-fill.sent());
            b.change(seller.key(),CASH,fill.gross());
            income(b,seller.key(),fill.gross());
            require(b.census()==before,"Local payment mismatch");
            b.audit();
            return fill.sent();
        }
        return 0;
    }
    public Delivery fund(Exchange b,Quote q) {
        require(!q.origin.isEmpty(),"An outside shipment needs an observed source");
        return fund(b,q,"");
    }
    private Delivery fund(Exchange b,Quote q,String seller) {
        if(!eligible(b) || q.available<=0 || !(q.wanted>0) || q.ask<=0 || q.ask>1_000_000 ||
                q.tollMilli<0 || q.tollMilli>1_000_000_000L || !(q.loss>=0 && q.loss<1)) return null;
        if(q.need==Need.QUARANTINE && (!quarantine(b) || !List.of("grain","produce","meals","fish","meat").contains(q.good)) ||
                q.need==Need.OUTFIT && (!outfitting(b) || !"tools".equals(q.good))) return null;
        int limit=(int)min(q.available,min(12,ceil(q.wanted/(1-q.loss))));
        for(Bid bid:bids(b,q.need)) {
            if(bid.who.equals(seller)) continue;
            long known=q.origin.isEmpty()?q.ask:b.dispatches.price(q.origin,q.good,b.day,bid.firm==1);
            if(known==0 || q.ask>known+max(1,known/5)) continue;
            for(int n=limit;n>0;n--) {
                long toll=ceilDiv(multiplyExact(q.tollMilli,n),1000L);
                long gross=addExact(multiplyExact(q.ask,n),toll);
                if(gross>min(bid.limit,1_000_000L)) continue;
                long interest=ceilDiv(gross*bid.rate,100L);
                long before=b.census();
                for(Deal d:List.copyOf(b.deals.values()))
                    if(d.writer().equals(TOWN)&&!d.live()&&d.kind()==Kind.SOVEREIGN) finish(b,d);
                offer(b,TOWN,Kind.SOVEREIGN,CASH,1,gross,interest,7);
                debt=b.next-1;
                take(b,bid.who,b.deals.get(debt));
                if(bid.firm==0) mandates.remove(bid.who);
                // The outgoing payment is split between the seller and actual toll keeper by the adapter.
                b.change(TOWN,CASH,-gross);
                double arrived=n*(1-q.loss);
                last=new Notice(q.need,q.good,n,(int)round(arrived*1000),b.day,gross,interest,b.day+7,
                        bid.firm,Status.FUNDED,0,null);
                b.revision=incrementExact(b.revision);
                b.audit();
                require(addExact(b.census(),gross)==before,"Unbalanced shipment");
                return new Delivery(n,arrived,gross,toll);
            }
        }
        return null;
    }
    void clear(Exchange b,Deal d,long paid) {
        if(d.id()!=debt) return;
        boolean failed=paid<last.principal+last.interest;
        last=new Notice(last.need,last.good,last.units,last.received,last.day,last.principal,last.interest,
                last.end,last.lender,failed?Status.DEFAULT:Status.REPAID,paid,last.trial);
        debt=0;
        if(failed) barredUntil=b.day+14;
    }
    String text() {
        if(last==null) return "";
        String purpose=switch(last.need) {
            case QUARANTINE -> "Quarantine provisions";
            case OUTFIT -> "Outfitting commission";
            default -> last.need.toString();
        };
        return "Day "+last.day+" · "+purpose+" · "+(last.received/1000.0)+" of "+last.units+" "+last.good+
            " delivered · borrowed "+last.principal+" + "+last.interest+" by day "+last.end+
            " · "+last.status+" · paid "+last.repaid+
            (last.trial==null?"":" · "+last.trial.result())+
            (last.status==Status.DEFAULT?" · Tithe: We have repossessed the mayor’s excellent intentions.":"");
    }
    void restore() { mandates=new TreeMap<>(mandates); }
}
