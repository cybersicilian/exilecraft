package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** Reserve requirements for operations. Distributions always use the full-debt test. */
final class Banking {
    private Banking() {}

    static int cushion(Firm f) {
        int base=switch(f.kind) {
            case COOP -> 60;
            case HOARD -> "Vellum".equals(f.director)?65:30;
            case BANK -> 40;
            case BROKER,EXCHANGE,INSURER,INDEX,FUND -> 50;
            default -> 20;
        };
        return min(100,base+min(4,f.missed)*10);
    }
    static long liquid(Exchange b,Firm f) {
        long keep=addExact(f.reserve,b.estates.due(f.id));
        for(Deal d:b.deals.values()) if(d.live()) {
            if(d.kind()==Kind.FUTURE && d.holder().equals(f.key()))
                keep=addExact(keep,d.face()-b.cash(lock(d.id())));
            if(!d.debt() || !d.writer().equals(f.key())) continue;
            long due=d.balance();
            // Today's and tomorrow's creditors have first call. More distant maturities
            // can fund wages and supplies but never dividends or director withdrawals.
            keep=addExact(keep,max(d.dueOn(b.day+1),ceilDiv(multiplyExact(due,cushion(f)),100)));
        }
        return max(0,b.cash(f.key())-max(keep,Refinancing.protect(b,f)));
    }
    static boolean registrar(Firm f) {
        return !f.failed && switch(f.kind) {
            case HOARD,EXCHANGE,BANK,COOP,BROKER -> true;
            default -> false;
        };
    }
    static Firm counter(Exchange b,String who) {
        // Familiar counters get repeat business. A default costs a bank its local custom.
        return b.firms.values().stream().filter(Banking::registrar)
            .filter(f->!f.key().equals(who) && !who.equals(f.director) && !control(b,who).equals(CorporateControl.officer(b,f)))
            .min(Comparator.comparingInt((Firm f)->f.missed)
                .thenComparingInt(f->new SplittableRandom(((long)who.hashCode()<<32)^f.id).nextInt()))
            .orElse(b.firms.get(1));
    }
    static List<Deal> requests(Exchange b) {
        return b.deals.values().stream()
            .filter(d->d.debt() && !d.live() && d.kind()!=Kind.SAVINGS && d.end()>b.day)
            .sorted(Comparator.comparingDouble((Deal d)->-(double)d.fee()/d.face()/(d.end()-b.day))
                .thenComparingInt(Deal::id)).toList();
    }
    static void fund(Exchange b,Firm lender,Deal request) {
        take(b,lender.key(),request);
        b.entry(request.writer(),"Funded by desk #"+lender.id+" · "+request.face()+" received · "+request.balance()+
            " due by day "+request.end()+". "+request.schedule(b.day));
        b.entry(lender.key(),"Deed #"+request.id()+" · lent "+request.face()+" · interest at risk "+request.fee());
    }
    /** Directors screen one application per dawn before the paid hiring round.
     * A second officer uses the same order, reserve test and settlement. */
    static void lend(Exchange b) {
        if(b.deals.size()>=230 || b.orders.size()>=490) return;
        var requests=requests(b);
        if(requests.isEmpty()) return;
        for(Firm lender:lenders(b)) for(Deal request:requests) {
            if(b.deals.get(request.id()).live() || !accepts(b,lender,request)) continue;
            fund(b,lender,request);
            break;
        }
    }
    /** Both local applicants and delivered circulars use the same queue.
     * The calling desk still has to know about the application. */
    static List<Firm> lenders(Exchange b) {
        return b.firms.values().stream().filter(f->!f.failed && isBank(b,f.key()))
            .filter(f->b.estates.due(f.id)==0 && liquid(b,f)>0)
            .sorted(Comparator.comparingInt((Firm f)->f.missed)
                .thenComparingLong(f->-liquid(b,f)).thenComparingInt(f->-Venues.divisor(f)).thenComparingInt(f->f.id))
            .toList();
    }
    static long headroom(Exchange b,Firm bank) {
        long available=liquid(b,bank);
        if(b.perils.pressure(b.day)) available-=ceilDiv(available,4L);
        return available;
    }
    static String control(Exchange b,String who) {
        return who.startsWith("f")?CorporateControl.officer(b,b.firms.get(Integer.parseInt(who.substring(1)))):who;
    }
    static boolean accepts(Exchange b,Firm bank,Deal d) {
        if(b.estates.due(bank.id)>0 || !d.debt() || d.live() || d.end()<=b.day || d.kind()==Kind.SAVINGS ||
           d.writer().equals(bank.key()) || d.writer().equals(bank.director)) return false;
        String owner=control(b,d.writer());
        String officer=CorporateControl.officer(b,bank);
        if(officer.equals(owner) || bank.key().equals(owner)) return false;
        if(bank.association!=null && (!Associations.mandate(bank.association,d.kind()) ||
            b.owners("c"+bank.id).containsKey(owner))) return false;
        long available=headroom(b,bank);
        if(b.perils.unrest(b.day)) {
            if(d.kind()==Kind.SOVEREIGN) return false;
            available/=2;
        }
        if(d.face()>available/2) return false;
        if(d.kind()==Kind.SOVEREIGN) return d.face()<=10;
        if(d.kind()==Kind.BOND) {
            Firm firm=b.firms.get(Integer.parseInt(d.writer().substring(1)));
            if(Refinancing.matches(firm,d)) return Refinancing.willing(b,bank) && Refinancing.current(b,firm);
            if(firm.failed || firm.missed>0 || firm.lastRun<0) return false;
            if(cushion(bank)>=40 && LabourMarket.unstaffed(b,firm)) return false;
            long capital=max(0,b.cash(firm.key())+firm.earnings()-due(b,firm.key()));
            if(firm.kind==Trade.TRADER && b.perils.active(b.day,Perils.Cause.FREIGHT)) capital/=2;
            return d.face()<=capital*(100-cushion(bank))/100;
        }
        if(MarketGround.asset(d.asset())) return b.ground.accepts(b,bank,d);
        // Pledged paper needs an actual outside exit. An issuer's own asking
        // price or an old speculative print cannot support a bank loan.
        Firm underlying=b.firms.get(Integer.parseInt(d.asset().substring(1)));
        if(underlying.failed || underlying.missed>0) return false;
        long gross=0,remaining=d.units();
        for(Order o:b.orders.values().stream().filter(o->o.bid() && o.asset().equals(d.asset()))
                .filter(o->!o.who().equals(d.writer())&&!o.who().equals(bank.key()))
                .filter(o->!control(b,o.who()).equals(owner) && !control(b,o.who()).equals(officer))
                .sorted(Comparator.comparingLong(Order::price).reversed()).toList()) {
            long n=min(remaining,o.units());
            gross=addExact(gross,multiplyExact(n,o.price()));
            remaining-=n;
            if(remaining==0) break;
        }
        long equity=max(0,b.cash(underlying.key())-due(b,underlying.key()));
        long book=multiplyExact(equity,d.units())/max(1,b.issued(d.asset()));
        return d.face()<=multiplyExact(min(book,gross),100-cushion(bank))/100;
    }
    static Deal savings(Exchange b,long cash) {
        Deal best=null;
        long high=Long.MIN_VALUE;
        for(Deal d:b.deals.values()) {
            if(d.kind()!=Kind.SAVINGS || d.live() || d.end()<=b.day || d.face()>cash) continue;
            Firm bank=b.firms.get(Integer.parseInt(d.writer().substring(1)));
            if(bank.failed || bank.missed>0 || b.cash(d.writer())<bank.reserve+due(b,d.writer())+d.face()/2) continue;
            long score=min(25,d.fee()*100/d.face())+cushion(bank)-min(30,d.end()-b.day);
            if(score>high) { high=score; best=d; }
        }
        return best;
    }
}
