package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.Resident;
import static java.lang.Math.*;

/** One revocable work order per producer. The capital remains in the same
 * money census until paid to the town and the actual off-shift worker. */
final class Improvements {
    private Improvements() {}
    record Order(int serial,long ceiling,long end) {
        String account() { return lock(serial); }
        long budget() { return addExact(ceiling,5); }
    }
    static String material(Trade kind) {
        return switch(kind) {
            case SHOP,WORKSHOP -> "timber";
            case FACTORY -> "ingots";
            case VENTURE,TRADER -> "tools";
            default -> "";
        };
    }
    static void request(Exchange b,Firm f) {
        String good=material(f.kind);
        require(!good.isEmpty(),"Choose a trading or producing business");
        require(f.work==null && f.scale<10,"Check pending work and capacity");
        long price=b.quotes.getOrDefault(good,0L);
        require(price>0,"No local fixing for "+good);
        var order=new Order(b.serial(),price,addExact(b.day,7));
        require(b.free(f)>=order.budget(),"Keep reserves and debt service clear of the building fund");
        f.work=order;
        b.pay(f.key(),order.account(),order.budget());
        b.entry(f.key(),"Building fund · held "+order.budget()+" until day "+order.end);
    }
    static void cancel(Exchange b,Firm f) {
        var order=f.work;
        if(order==null) return;
        b.release(order.account(),f.key());
        f.work=null;
        b.entry(f.key(),"Work order closed · returned "+order.budget());
    }
    static void audit(Exchange b,Firm f) {
        if(f.work==null) return;
        var o=f.work;
        require(!f.failed && !material(f.kind).isEmpty() && o.ceiling>0 && o.ceiling<=1_000_000 &&
                o.serial>1 && o.serial<b.next && !b.deals.containsKey(o.serial) && !b.orders.containsKey(o.serial) &&
                b.cash(o.account())==o.budget(),"Invalid building fund");
    }
    static void prepare(Exchange b,Firm f,boolean local) {
        if(f.work!=null && f.work.end<=b.day) cancel(b,f);
        if(!local || f.failed || f.work!=null || f.scale>=10 || !CorporateControl.resident(b,f) ||
                f.lastRun!=b.day-1 || b.perils.unrest(b.day) || f.missed!=0) return;
        String material=material(f.kind),input=InstitutionalOrders.input(f.kind),output=Founders.output(f.kind);
        long cost=b.quotes.getOrDefault(material,0L),raw=b.quotes.getOrDefault(input,0L),sale=b.quotes.getOrDefault(output,0L);
        if(f.kind==Trade.VENTURE) sale=sale*4*(100-b.danger)/100;
        if(cost==0 || raw==0 || b.get(TOWN,material)==0 || b.get(TOWN,input)<=f.scale ||
                b.get(f.key(),output)>0 || sale<=raw+5 || b.cash(TOWN)<sale*(f.scale+1L) ||
                f.earnings()-f.paid<cost+5 || b.free(f)<cost+5+(raw+5)*(f.scale+1L)) return;
        request(b,f);
    }
    static void build(Exchange b,Firm f,List<Resident> crew,LocalLots lots) {
        var order=f.work;
        if(order==null) return;
        String good=material(f.kind);
        long price=lots.ask(good);
        if(price<=0 || price>order.ceiling || b.get(TOWN,good)<1) return;
        var worker=crew.stream().filter(p->p.wage()<=4).findFirst().orElse(null);
        if(worker==null) return;
        crew.remove(worker);
        b.change(TOWN,good,-1);
        b.pay(order.account(),TOWN,price+1);
        b.payShift(order.account(),worker.id(),4);
        b.release(order.account(),f.key());
        f.inputs=addExact(f.inputs,price);
        f.fees=incrementExact(f.fees);
        f.wages=addExact(f.wages,4);
        f.scale++;
        f.work=null;
        f.report(News.EXPANSION,b.day);
        b.entry(f.key(),"Capacity "+f.scale+" · "+good+" "+price+" · wages 4 · permit 1");
    }
    static String terms(Firm f) {
        var o=f.work;
        return o==null?"":"Hold "+amount(o.budget())+" for one "+material(f.kind)+" at most "+amount(o.ceiling)+
                ", four for labour and one for a permit. Needs a free worker. Unspent funds return by day "+o.end+".";
    }
}
