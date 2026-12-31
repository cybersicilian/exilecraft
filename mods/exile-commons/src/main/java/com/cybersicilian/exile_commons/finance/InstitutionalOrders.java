package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** Local commercial mandates. Directors see only the local book, delivered dispatches
 * and public fixings. No direct access to a resident's purse or a remote market. */
final class InstitutionalOrders {
    private final Exchange b;
    private final MarketDay.Conditions conditions;
    private final List<Firm> actors;
    private final boolean leanCrop;
    private final LocalLots lots;
    InstitutionalOrders(Exchange b,MarketDay.Conditions conditions) {
        this(b,conditions,false);
    }
    InstitutionalOrders(Exchange b,MarketDay.Conditions conditions,boolean leanCrop) {
        this(b,conditions,leanCrop,new LocalLots(b));
    }
    InstitutionalOrders(Exchange b,MarketDay.Conditions conditions,boolean leanCrop,LocalLots lots) {
        this.lots=lots;
        this.leanCrop=leanCrop;
        this.b=b;
        this.conditions=conditions;
        actors=b.firms.values().stream().filter(f->!f.failed && (CorporateControl.resident(b,f) || f.id==1)).toList();
    }
    static String input(Trade trade) {
        return switch(trade) {
            case VENTURE -> "grain";
            case WORKSHOP -> "timber";
            case FACTORY -> "ore";
            case SHOP,TRADER -> "produce";
            default -> "";
        };
    }
    private boolean independent(Firm f,String key) {
        if(f.key().equals(key) || CorporateControl.officer(b,f).equals(Banking.control(b,key))) return false;
        if(!key.startsWith("f")) return true;
        var other=b.firms.get(Integer.parseInt(key.substring(1)));
        return other!=null && !other.failed;
    }
    private boolean has(Firm f,Kind kind) {
        for(var d:b.deals.values()) if(d.kind()==kind && (f.key().equals(d.writer()) || f.key().equals(d.holder()))) return true;
        return false;
    }
    private long limit(Firm f) { return Banking.liquid(b,f); }
    private long spot(String good) { return b.quotes.getOrDefault(good,0L); }
    void trade() {
        if(conditions.shut()) return;
        for(var f:actors) service(f);
        // Rotate access to the first executable quote. One new mandate and one take per desk.
        int count=actors.size();
        if(count==0) return;
        int first=floorMod(b.day,count);
        for(int i=0;i<count && b.deals.size()<220;i++) originate(actors.get((i+first)%count));
        for(int i=0;i<count;i++) respond(actors.get((i+first)%count));
    }
    private void originate(Firm f) {
        String who=f.key();
        long cash=limit(f);
        if(f.missed>0 || Salvage.commission(b,f,lots)) return;
        b.ground.consider(b,f);
        cash=limit(f);
        if(isBank(b,who) && !b.perils.unrest(b.day) && cash>=20 && !has(f,Kind.CREDIT)) {
            for(Firm trader:b.firms.values()) if(trader.kind==Trade.TRADER && independent(f,trader.key()) &&
                    conditions.roads()>0 && b.cash(trader.key())>6) {
                if(spot("produce")==0 || spot("produce")>cash/4) continue;
                offer(b,who,Kind.CREDIT,CASH,1,spot("produce"),1,4);
                return;
            }
        }
        if(f.kind==Trade.TRADER && conditions.roads()>0) {
            long crop=lots.ask("produce");
            var lot=lots.purchase("produce",3,cash/2,0);
            if(crop>0 && b.get(TOWN,"produce")>8 && b.get(who,"produce")==0 && cash>crop*6 &&
                    lot.units()==3 && lots.bid("meals")>crop+3 && !conditions.storm()) {
                b.pay(who,TOWN,lot.value());
                b.send(TOWN,who,"produce",3);
                f.inputs+=lot.value();
                return;
            }
            for(var target:b.firms.values()) {
                String good=input(target.kind);
                long price=lots.ask(good);
                if(good.isEmpty() || target.kind==Trade.TRADER || !independent(f,target.key()) ||
                    price<1 || price>=1_000_000 || b.get(target.key(),good)>0) continue;
                // Carry only tradable surplus. Never raid the town's reserved ration.
                Kind k=b.get(TOWN,good)==0?Kind.FORWARD:Kind.FUTURE;
                if(has(f,k)) continue;
                if(b.get(who,good)==0) {
                    if(b.get(TOWN,good)<=max(2,target.scale) || cash<price*3) continue;
                    b.pay(who,TOWN,price);
                    b.send(TOWN,who,good,1);
                    f.inputs+=price;
                }
                offer(b,who,k,good,1,price,1,3);
                if(k==Kind.FORWARD) b.invited.put(b.next-1,target.key());
                return;
            }
        }
        if(f.kind==Trade.VENTURE && b.get(who,"ore")>0 && spot("ore")>1 && !has(f,Kind.SWAP) &&
                cash>spot("ore")*3 && b.dispatches.estimate(b.day,spot("ore"),false,false)<spot("ore")) {
            offer(b,who,Kind.SWAP,"ore",1,spot("ore"),1,4);
            return;
        }
        if(f.kind==Trade.BROKER || f.kind==Trade.FUND || f.kind==Trade.INDEX || isBank(b,who)) {
            for(var target:b.firms.values()) {
                if(!independent(f,target.key()) || target.id==1) continue;
                String a="c"+target.id;
                long units=b.get(who,a);
                Order bid=b.best(a,true,who),ask=b.best(a,false,who);
                if(units>0 && bid!=null && bid.price()>=2 && !has(f,Kind.SHORT) && f.kind==Trade.INDEX) {
                    offer(b,who,Kind.SHORT,a,1,bid.price(),1,4);
                    return;
                }
                if(units>0 && ask!=null && ask.price()<1_000_000 && !has(f,Kind.CALL) &&
                        (target.earnings()<=0 || b.danger>40) && f.kind!=Trade.INDEX) {
                    offer(b,who,Kind.CALL,a,1,ask.price()+1,1,4);
                    return;
                }
                if(bid!=null && bid.price()>2 && target.earnings()>0 && cash>bid.price()*4 &&
                        b.danger<30 && !has(f,Kind.PUT) && f.kind!=Trade.INDEX) {
                    offer(b,who,Kind.PUT,a,1,bid.price()-1,1,4);
                    return;
                }
            }
        }
        if(input(f.kind).isEmpty() || f.lastRun<0 || cash>=spot(input(f.kind))+4 || due(b,who)>0 ||
            b.deals.values().stream().anyMatch(d->d.writer().equals(who)&&d.debt())) return;
        if(b.ground.borrow(b,f)) return;
        for(var other:b.firms.values()) {
            String a="c"+other.id;
            if(other.failed || !independent(f,other.key()) || b.get(who,a)==0) continue;
            Order bid=b.best(a,true,who);
            if(bid==null || bid.price()<6) continue;
            Kind k=other.kind==Trade.SHOP || other.kind==Trade.FACTORY?Kind.MORTGAGE:Kind.LOAN;
            // Borrow against predictable receipts only when a missed daily payment is affordable.
            long amount=min(10,bid.price()/3);
            boolean daily=f.earnings()-f.paid>=amount && f.missed==0 && f.lastRun>=b.day-1;
            offer(b,who,k,a,1,amount,1,6,daily);
            return;
        }
        String own="c"+f.id;
        if(f.earnings()>0 && !has(f,Kind.CONVERTIBLE)) {
            if(b.get(who,own)==0) {
                var unplaced=b.best(own,false,"");
                if(unplaced==null || !who.equals(unplaced.who())) return;
                b.cancel(who,unplaced.id());
                if(unplaced.units()>1) b.order(who,own,false,unplaced.units()-1,unplaced.price());
            }
            offer(b,who,Kind.CONVERTIBLE,own,1,4,1,7);
        }
    }
    private void respond(Firm f) {
        String who=f.key();
        for(Deal d:List.copyOf(b.deals.values())) {
            if(d.live() || b.counters.containsKey(d.id()) || d.end()<=b.day || !independent(f,d.writer()) ||
                    !b.invited.getOrDefault(d.id(),who).equals(who) || (d.units()!=1 && d.kind()!=Kind.SHORT) ||
                    b.deals.values().stream().anyMatch(l->l.kind()==d.kind() && who.equals(l.holder()))) continue;
            long funds=limit(f), value=d.face(), cost=addExact(value,d.fee());
            if(d.kind()==Kind.FORWARD && who.equals(b.invited.get(d.id())) && needsInput(f,d.asset()) &&
                    spot(d.asset())>0 && cost>spot(d.asset())+1 && funds>=spot(d.asset())+4 &&
                    b.cash(who)>=f.reserve+due(b,who)+spot(d.asset())+1) {
                command(b,who,new String[]{"counter",""+d.id(),""+spot(d.asset()),"1"});
                return;
            }
            if(funds<cost || d.fee()>max(1,value/4)) continue;
            String a=d.asset();
            switch(d.kind()) {
                case FUTURE,FORWARD -> {
                    if(!input(f.kind).equals(a) || b.get(who,a)>0 || spot(a)==0 || funds<cost+3 ||
                        b.get(TOWN,a)>f.scale && !conditions.storm() && !(leanCrop && a.equals("produce")) && !b.perils.atRisk(b.day,a) ||
                        cost>spot(a)+1) continue;
                }
                case SWAP -> {
                    if(!a.equals(input(f.kind)) || spot(a)==0 || funds<cost*2 ||
                        value>spot(a) || b.get(TOWN,a)>f.scale) continue;
                }
                case CREDIT -> {
                    if(f.kind!=Trade.TRADER || conditions.roads()==0 || funds<cost*2 || b.get(TOWN,"produce")>0 ||
                            spot("meals")<=cost+3 ||
                            !isSupplier(f,value) || b.perils.unrest(b.day)) continue;
                }
                case CALL,PUT,SHORT -> {
                    if(f.kind!=Trade.FUND && f.kind!=Trade.BROKER) continue;
                    Firm issuer=b.firms.get(Integer.parseInt(a.substring(1)));
                    if(issuer==null || issuer.failed || !independent(f,issuer.key())) continue;
                    Order bid=b.best(a,true,who);
                    if(d.kind()==Kind.CALL && (bid==null || bid.price()<=cost || issuer.earnings()<=0)) continue;
                    if(d.kind()==Kind.PUT && (b.get(who,a)==0 || b.danger<45 || bid!=null && bid.price()+d.fee()>=value)) continue;
                    if(d.kind()==Kind.SHORT) {
                        if(f.kind!=Trade.BROKER || bid==null || bid.units()<d.units() || bid.price()<d.price() || issuer.earnings()>=0 ||
                           funds<cost*3 || b.orders.size()>=490 || b.best(a,true,"")!=bid) continue;
                        if(ShortCover.open(b,d,who)) return;
                        continue;
                    }
                }
                case CONVERTIBLE -> {
                    if(f.kind!=Trade.FUND || funds<cost*3 || !d.writer().startsWith("f")) continue;
                    var issuer=b.firms.get(Integer.parseInt(d.writer().substring(1)));
                    if(issuer.missed>0 || issuer.earnings()<=0 || b.cash(d.writer())+issuer.earnings()<cost) continue;
                }
                default -> { continue; }
            }
            take(b,who,d);
            return;
        }
    }
    private Firm supplier(Firm trader,long face) {
        if(spot("produce")!=face || b.get(trader.key(),"produce")>0) return null;
        // A spontaneous counter sale requires a willing merchant. A player's
        // store has to make its own offer. Leave the seller a full shift.
        for(var seller:b.firms.values()) if(seller.kind==Trade.TRADER && CorporateControl.resident(b,seller) &&
                independent(trader,seller.key()) && seller.missed==0 &&
                b.get(seller.key(),"produce")>seller.scale) return seller;
        return null;
    }
    private boolean isSupplier(Firm f,long value) { return supplier(f,value)!=null; }
    private boolean needsInput(Firm f,String good) {
        return input(f.kind).equals(good) && b.get(f.key(),good)==0 && b.get(TOWN,good)<f.scale;
    }
    private void service(Firm f) {
        String who=f.key();
        for(Deal d:List.copyOf(b.deals.values())) {
            if(d.writer().equals(who) && d.end()>b.day && b.counters.containsKey(d.id())) {
                var counter=b.counters.get(d.id());
                if(counter.price()>=spot(d.asset()) && spot(d.asset())>0 && independent(f,b.invited.get(d.id())))
                    command(b,who,new String[]{"agree",""+d.id()});
                continue;
            }
            if(d.secured() && !d.daily() && d.live() && d.writer().equals(who) && d.end()>b.day) {
                String id=""+d.id();
                // Only uncommitted earnings. A struggling workshop needs its working capital.
                long excess=min(b.free(f),max(0,f.earnings()-f.paid));
                if(d.opened()>=b.day || excess<=0 || f.missed>0) continue;
                if(excess>=d.balance() && d.end()-b.day<=2)
                    command(b,who,new String[]{"repay",id});
                else if(d.principal()>1) {
                    long amount=min(1_000_000L,min(excess,ceilDiv(d.principal(),d.end()-b.day+1)));
                    command(b,who,new String[]{"instalment",id,""+amount});
                }
                continue;
            }
            if(!d.holder().equals(who) || d.end()<=b.day || !independent(f,d.writer())) continue;
            String a=d.asset(),id=""+d.id();
            if(d.kind()==Kind.SHORT) {
                if(b.get(who,a)>=d.units()) {
                    command(b,who,new String[]{"return",id});
                    continue;
                }
                if((b.calls.containsKey(d.id()) || d.end()==b.day+1) && ShortCover.execute(b,d)) continue;
            }
            if(d.kind()==Kind.SHORT || d.kind()==Kind.FUTURE) {
                long need=margin(b,d);
                if(need>0 && need<=min(1_000_000L,limit(f))) command(b,who,new String[]{"margin",id,""+need});
            }
            switch(d.kind()) {
                case POLICY -> {
                    if(Underwriting.proof(b,d)!=null) command(b,who,new String[]{"claim",id});
                }
                case CALL,PUT,CONVERTIBLE -> {
                    var bid=b.best(a,true,who);
                    if(d.kind()==Kind.PUT) {
                        if(b.get(who,a)<d.units() || bid!=null && bid.price()>=d.price()) continue;
                    } else if(bid==null || bid.units()<d.units() || bid.price()*d.units()<=d.face()+d.fee() ||
                            d.kind()==Kind.CALL && limit(f)<d.face()) continue;
                    command(b,who,new String[]{"exercise",id});
                }
                case CREDIT -> {
                    if(f.kind!=Trade.TRADER || conditions.roads()==0) continue;
                    Firm seller=supplier(f,d.face());
                    if(seller==null) continue;
                    command(b,who,new String[]{"exercise",id,""+seller.id});
                    b.send(seller.key(),who,"produce",1);
                    income(b,seller.key(),d.face()); expense(b,who,d.face());
                }
                default -> { }
            }
        }
    }
}
