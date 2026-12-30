package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/**
 * Only a missed, affordable shift can advertise. Applications belong to the
 * sending village. A worker must actually move, get housed and be present
 * on the receiving roll before the employer can pay a recruitment premium.
 */
public final class Recruitment {
    public record Terms(long day,int desk,long bonus) {
        public String label() { return "Vacancy · +"+amount(bonus)+" per lot"; }
        public String review() {
            return "Pay desk #"+desk+" "+amount(1)+" now to advertise through day "+(day+7)+
                ". The first outside hire earns "+amount(bonus)+" extra per lot. The fee stands even if nobody arrives.";
        }
    }
    record Receipt(long posted,long bonus,long hired,long wages) {
        boolean open(long now) { return wages==0 && now>=posted && now-posted<=7; }
        String news(int id) {
            return "Day "+(wages==0?posted:hired)+" · #"+id+(wages==0?
                " placed a hiring notice · +"+bonus+" per lot. Arrival and work required.":
                " hired from another town · "+wages+" in wages. The desk bills for the journey of the letter.");
        }
    }
    record Notice(int firm,Trade trade,long posted,long bonus) {}
    record Letter(String destination,Notice terms,long heard) {}
    private Map<String,Letter> seekers=new TreeMap<>();

    void restore() { seekers=new TreeMap<>(seekers); }
    private static boolean productive(Trade k) { return !Founders.output(k).isEmpty(); }

    static Terms pending(Exchange b,Firm firm) {
        if(firm==null || firm.failed || firm.missed!=0 || firm.vacant==null || firm.vacant.day()!=b.day ||
                !LabourMarket.unstaffed(b,firm) || b.free(firm)<2) return null;
        var desk=b.firms.get(firm.vacant.desk);
        return desk!=null && Banking.registrar(desk) && desk.missed==0 && b.estates.due(desk.id)==0 &&
            b.cash(desk.key())>=desk.reserve && desk!=firm &&
            !CorporateControl.officer(b,desk).equals(CorporateControl.officer(b,firm))?firm.vacant:null;
    }
    static void advertise(Exchange b,Firm firm) {
        var terms=pending(b,firm);
        require(terms!=null,"No funded missed shift with an independent posting desk");
        var desk=b.firm(terms.desk);
        b.pay(firm.key(),desk.key(),1);
        firm.fees=incrementExact(firm.fees);
        income(b,desk.key(),1);
        firm.recruitment=new Receipt(b.day,terms.bonus,0,0);
        firm.vacant=null;
        b.entry(firm.key(),"Notice posted through day "+(b.day+7)+" · one bead paid · +"+terms.bonus+" per lot.");
        b.entry(desk.key(),"Hiring notice · one bead received");
    }
    static void missed(Exchange b,MarketDay day,Conditions c,LabourMarket.Match bid) {
        var f=bid.firm();
        if(bid.premium()<1 || day.shortage || c.roads()==0 || f.lastRun<0 || b.perils.unrest(b.day) ||
                f.recruitment!=null && b.day-f.recruitment.posted<=7 || b.free(f)<2) return;
        var desk=Banking.counter(b,f.key());
        f.vacant=new Terms(b.day,desk.id,bid.premium());
        if(CorporateControl.resident(b,f) && pending(b,f)!=null) advertise(b,f);
    }
    static Notice observe(Exchange b) {
        for(var f:b.firms.values()) {
            var r=f.recruitment;
            if(!f.failed && f.missed==0 && r!=null && r.open(b.day) && f.lastRun<r.posted && Banking.liquid(b,f)>r.bonus)
                return new Notice(f.id,f.kind,r.posted,r.bonus);
        }
        return null;
    }
    private static boolean free(MarketDay m,Resident p) {
        return p.fed() && !m.onDuty.contains(p.id()) && m.households.mobile(p.id()) &&
            m.purses.get(p.id())>=m.households.reserve(p);
    }
    /** Only the most recent ordinary mail per origin. A faster spirit
     * dispatch, an unattributed rumour and an indirect copy carry no job. */
    void apply(Exchange b,MarketDay m,Conditions c,List<Resident> hands) {
        seekers.values().removeIf(l->l.terms.posted+7<b.day);
        for(var p:m.people) seekers.remove(p.id());
        if(c.shut() || c.roads()==0 || m.shortage || hands.isEmpty()) return;
        var ads=b.dispatches.jobs(b.day);
        if(ads.isEmpty()) return;
        for(var p:hands) {
            if(seekers.size()>=32) return;
            if(!free(m,p) || p.mood()>60 || p.regard()>=10 || due(b,p.id())>0) continue;
            int best=0;
            for(var l:ads) {
                var ad=l.terms;
                int interest=Founders.skill(ad.trade,p.trade())+(int)ad.bonus*3+
                        m.households.risk(p)/10-(int)clamp(p.wage(),1,10);
                if(interest>best) {
                    best=interest;
                    seekers.put(p.id(),l);
                }
            }
        }
    }
    /** A preference among already eligible destinations, never a permit. */
    public int preference(UUID resident,UUID destination,long day) {
        var l=seekers.get("n"+resident);
        return l!=null && l.destination.equals(destination.toString()) && l.heard<=day && day<=l.terms.posted+7?
            (int)l.terms.bonus*3:0;
    }
    /** One open road and one genuine arrival. Reject stale, duplicate and
     * ambiguous records before giving an applicant a place in the queue. */
    public void arrivals(MarketDay market,UUID destination,Set<String> present,long day) {
        for(var e:seekers.entrySet()) {
            var a=e.getValue();
            String person=e.getKey();
            if(!a.destination.equals(destination.toString()) || day<=a.heard || day>a.terms.posted+7 ||
                    !present.contains(person)) continue;
            if(market.applicants.putIfAbsent(person,a.terms)!=null) market.ambiguous.add(person);
        }
    }
    static LabourMarket.Match match(Exchange b,MarketDay m,Conditions c,Firm f,List<Resident> hands) {
        var r=f.recruitment;
        if(r==null || !r.open(b.day) || f.lastRun>=r.posted || m.shortage || b.perils.unrest(b.day)) return null;
        var ad=new Notice(f.id,f.kind,r.posted,r.bonus);
        var arrivals=hands.stream().filter(p->free(m,p) && ad.equals(m.applicants.get(p.id())) &&
            !m.ambiguous.contains(p.id()) && !p.id().equals(CorporateControl.officer(b,f))).toList();
        var bid=LabourMarket.bid(b,m,c,f,arrivals);
        return bid==null || bid.premium()<r.bonus?null:new LabourMarket.Match(f,bid.worker(),r.bonus);
    }
    static void paid(Exchange b,Firm f,long wages) {
        f.recruitment=new Receipt(f.recruitment.posted,f.recruitment.bonus,b.day,wages);
        b.entry(f.key(),f.recruitment.news(f.id));
    }
    void audit(Exchange b) {
        require(seekers.size()<=32,"Too many hiring applications");
        for(var e:seekers.entrySet()) {
            var l=e.getValue();
            var n=l.terms;
            require(e.getKey().startsWith("n") && !l.destination.isEmpty() && l.destination.length()<=64 &&
                    l.heard<=b.day && n.posted>=0 && n.posted<l.heard && l.heard-n.posted<=7 && n.firm>1 &&
                    n.bonus>0 && n.bonus<=2 && productive(n.trade),"Invalid hiring letter");
        }
        for(Firm f:b.firms.values()) {
            var v=f.vacant;
            if(v!=null) require(v.day>=0 && v.day<=b.day && v.bonus>=1 && v.bonus<=2 &&
                b.firms.containsKey(v.desk) && productive(f.kind),"Invalid vacancy");
            var r=f.recruitment;
            if(r==null) continue;
            require(productive(f.kind) && f.fees>0 && r.posted>=0 && r.posted<=b.day && r.bonus>=1 && r.bonus<=2 &&
                (r.wages==0 && r.hired==0 || r.wages>r.bonus && r.wages<=f.wages && r.hired<=b.day &&
                r.posted<r.hired && r.hired-r.posted<=7),"Invalid outside hire");
        }
    }
}
