package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** The caller lends this draft whole units of actual stores and treasury for one day.
 * Return all unused assets, including fractional stock left at the market, on commit. */
public final class MarketDay {
    public record Resident(String id,long purse,long wage,int mood,boolean fed,String trade,int regard) {}
    public record Conditions(long day,long safety,boolean storm,boolean shut,int roads,long salt) {}
    public final Map<String,Long> stock=new TreeMap<>(), prices=new TreeMap<>(), purses=new TreeMap<>();
    public final Map<String,Long> needed=new TreeMap<>();
    public final Map<String,String> counters=new TreeMap<>();
    public final List<Resident> people=new ArrayList<>();
    public final Households households=new Households();
    public final Set<String> onDuty=new HashSet<>();
    final Map<String,Recruitment.Notice> applicants=new TreeMap<>();
    final Set<String> ambiguous=new HashSet<>();
    public boolean shortage,leanCrop,mill,shrine,crownSeat;
    public Map<String,Double> harvest=Map.of();
    private final Map<String,Double> shortfalls=new TreeMap<>();
    /** Observe receipts after transport has booked the loss. Never debit stores twice. */
    public void freight(String commodity,int sent,double received) {
        if(sent>0 && received>=0 && received<sent)
            shortfalls.merge(commodity,sent-received,Double::sum);
    }
    private boolean imports,wreck;
    private long destroyed;
    /** Only cash already spent qualifies. Credit remains payable to the seller. */
    public void invoice(long price,long onTab,boolean lost) {
        if(price<=0 || onTab<0 || onTab>price) return;
        imports|=price>onTab;
        if(lost) {
            wreck=true;
            destroyed=min(1_000_000_000_000L,addExact(destroyed,min(price-onTab,1_000_000_000_000L)));
        }
    }
    public long treasury;
    public int workshops;
    public MarketGround.Site square;
    public boolean local;
    private final Exchange b;
    public final LocalLots lots;
    public MarketDay(Exchange draft) { b=draft; lots=new LocalLots(draft); }

    public void run(Conditions c) {
        if(c.day<=b.day) return;
        long before=addExact(b.census(),treasury);
        b.day=c.day; b.revision=incrementExact(b.revision);
        b.quotes=new TreeMap<>(prices);
        if(local) {
            b.ground.survey(b,c.shut?null:square);
            b.perils.prices(b,prices);
            b.perils.observe(b,leanCrop,mill);
            b.perils.measure(b,harvest,shortfalls);
            b.perils.manifest(b,imports,wreck,destroyed);
        }
        var hazards=Underwriting.hazards(b,85-c.safety+(c.storm?16:0)+(c.shut?45:0)-min(10,c.roads));
        b.danger=hazards.danger();
        b.dispatches.dawn(b);
        b.intelligence.dawn(b);
        b.remittances.expire(c.day);
        // Relief already in the local chest is paid to the town only when its balance is authoritative.
        b.change(TOWN,CASH,treasury);
        stock.forEach((k,v)->b.change(TOWN,k,v));
        people.sort(Comparator.comparing(Resident::id));
        for(var p:people) {
            before=addExact(before,p.purse);
            purses.put(p.id,p.purse);
        }
        if(local) {
            // Return carried balances before means testing. Only funds above household
            // needs can enter a fresh risk budget. This includes a migrant's remittance.
            for(var resident:people) {
                long back=Remittances.free(b,resident.id);
                if(back>0) {
                    b.change(resident.id,CASH,-back);
                    purses.merge(resident.id,back,Math::addExact);
                }
            }
            households.priceFood(this);
            Map<String,Long> needs=new HashMap<>();
            for(var p:people) {
                needs.put(p.id,households.reserve(p));
                b.trustees.protect(b,this,p,needs.get(p.id));
            }
            // A frightened or hungry depositor can demand principal, never a
            // guaranteed payout. Later requests face the remaining reserves.
            for(var d:List.copyOf(b.deals.values())) {
                if(!d.live() || d.kind()!=Kind.SAVINGS || d.end()<=b.day || !purses.containsKey(d.holder())) continue;
                var bank=b.firms.get(Integer.parseInt(d.writer().substring(1)));
                boolean alarm=bank.news==News.RUN || bank.missed>0 || b.perils.unrest(b.day) && b.cash(d.writer())<due(b,d.writer());
                if(!alarm && purses.get(d.holder())>=needs.get(d.holder())) continue;
                if(b.cash(d.writer())>=d.face()) {
                    command(b,d.holder(),new String[]{"redeem",""+d.id()});
                    b.change(d.holder(),CASH,-d.face());
                    purses.merge(d.holder(),d.face(),Math::addExact);
                } else bank.report(News.RUN,b.day);
            }
        }
        households.support(this);
        for(Order o:List.copyOf(b.orders.values())) if(c.day-o.day()>=7 && !o.who().startsWith("f"))
            b.cancel(o.who(),o.id());
        if(local && !shortage && b.projects.barredUntil<=b.day && treasury<5 && b.deals.size()<220 && b.deals.values().stream().noneMatch(d->d.writer().equals(TOWN)))
            offer(b,TOWN,Kind.SOVEREIGN,CASH,1,10,1,6);
        if(local) b.shops.staff(b,c.shut?Map.of():counters);
        var investors=new ArrayList<Resident>();
        int active=0;
        int start=people.size()>24?floorMod(c.day,people.size()):0;
        if(local) for(int i=0;i<people.size() && active<24;i++) {
            Resident p=people.get((start+i)%people.size());
            if(p.fed && purses.get(p.id)>=households.reserve(p)) {
                active++;
                investors.add(p);
            } else if(purses.get(p.id)<households.reserve(p) && b.hasEstate(p.id)) {
                active++;
                households.recover(b,p);
                b.ground.distress(b,p.id);
            }
        }
        var subscribers=local && !c.shut?Associations.organize(b,this,investors):Set.<String>of();
        EstateMarket.list(b);
        for(var p:investors) if(!subscribers.contains(p.id)) invest(p,c);
        if(local && !c.shut && !shortage) EstateMarket.invest(b);
        if(local && !c.shut) Ballot.institutions(b);
        if(local && !c.shut && !shortage) CorporateControl.invest(b);
        if(local) new InstitutionalOrders(b,c,leanCrop,lots).trade();
        var candidates=new ArrayList<>(people.stream().filter(p->p.fed&&!onDuty.contains(p.id)).toList());
        boolean construction=local && !c.shut && !shortage;
        for(Firm firm:b.firms.values()) {
            RoomHire.expire(b,firm);
            DeskStaff.expire(b,firm);
            Improvements.prepare(b,firm,construction);
            if(construction) Improvements.build(b,firm,candidates,lots);
        }
        var employers=new ArrayList<Firm>();
        for(Firm f:List.copyOf(b.firms.values())) {
            if(f.failed) continue;
            switch(f.kind) {
                case HOARD,BANK,COOP,INSURER,BROKER,EXCHANGE,FUND,INDEX -> institution(f);
                case CORPORATION -> { } // The holding company has no production line of its own.
                default -> { if(!b.writs.busy(f.key())) employers.add(f); }
            }
        }
        // Every desk can fund this shift, even one chartered after its customer.
        if(local && !c.shut) {
            for(Firm bank:b.firms.values()) Refinancing.review(b,bank,true);
            Banking.lend(b);
            Associations.charter(b,this,candidates);
            DeskStaff.hire(b,this,c,candidates);
            employers.sort(Comparator.comparingLong((Firm f)->f.lastRun).thenComparingInt(f->f.id));
            List<Firm> pending=new ArrayList<>(employers);
            // A paid notice gives an actual arrival the first interview.
            // The employer, worker and supplies still have to be available.
            if(!applicants.isEmpty()) for(var employer:employers) {
                var offer=Recruitment.match(b,this,c,employer,candidates);
                if(offer==null) continue;
                long wages=employer.wages;
                pending.remove(employer);
                operate(employer,offer.worker(),c,hazards,offer.premium());
                if(employer.lastRun==b.day) {
                    candidates.remove(offer.worker());
                    Recruitment.paid(b,employer,employer.wages-wages);
                }
            }
            while(!pending.isEmpty() && !candidates.isEmpty()) {
                var offer=LabourMarket.next(b,this,c,pending,candidates);
                pending.remove(offer.firm());
                operate(offer.firm(),offer.worker(),c,hazards,offer.premium());
                if(offer.firm().lastRun==b.day) candidates.remove(offer.worker());
            }
            LabourMarket.vacancies(b,this,c,pending);
            if(!shortage) RoomHire.close(b,this,employers,candidates);
        }
        if(local) b.recruitment.apply(b,this,c,candidates);
        if(local && !c.shut) b.estates.liquidateGoods(b,needed,lots);
        settle(b);
        for(Firm bank:b.firms.values()) Refinancing.review(b,bank,false);
        b.ground.expire(b);
        if(local && !c.shut) b.ground.manage(b);
        if(local && !shortage && !c.shut) {
            b.perils.insure(b,people.size());
            b.writs.commission(b,people.size());
        }
        // Return wages and sale proceeds even when the worker is hungry or no longer investing.
        if(local) for(var p:people) {
            b.projects.mandates.remove(p.id);
            long retained=0;
            if(shortage && p.fed && purses.get(p.id)>=households.reserve(p) && p.mood>45 && p.regard>=0 && b.projects.eligible(b)
                    && b.projects.mandates.size()<128 && b.cash(p.id)>1) {
                retained=min(12,b.cash(p.id)/2);
                b.projects.authorize(b,p.id,retained);
            }
            long back=b.cash(p.id)-retained;
            if(back>0) {
                b.change(p.id,CASH,-back);
                purses.merge(p.id,back,Math::addExact);
            }
        }
        for(Firm f:b.firms.values()) if(!f.failed && !f.retain && b.day%5==0) b.dividend(f);
        treasury=local?b.cash(TOWN):0;
        b.change(TOWN,CASH,-treasury);
        stock.replaceAll((k,v)->{
            long n=b.get(TOWN,k);
            b.change(TOWN,k,-n);
            return n;
        });
        long after=addExact(b.census(),treasury);
        for(long purse:purses.values()) after=addExact(after,purse);
        require(before==after,"Money census mismatch");
        b.audit();
    }

    private int risk(Resident p) {
        int value=households.risk(p);
        return b.perils.unrest(b.day)?max(5,value/2):value;
    }
    long budget(Resident p) {
        return local?min(1000,max(0,purses.get(p.id)-households.reserve(p)))*risk(p)/100:0;
    }
    private void invest(Resident p,Conditions c) {
        long purse=purses.get(p.id);
        int risk=risk(p);
        long budget=budget(p);
        if(budget>0) {
            purses.put(p.id,purse-budget);
            b.change(p.id,CASH,budget);
        }
        long funds=b.cash(p.id);
        if(funds>=5 && b.orders.size()<480 && b.firms.size()<min(32,2+people.size()/3)
                && b.firms.values().stream().noneMatch(f->p.id.equals(f.director))) {
            Founders.consider(b,this,p,c,risk);
        }
        if(!c.shut && !shortage) b.ground.consider(b,p,risk);
        if(b.orders.size()<=490) place(p,c,risk);
        if(!c.shut) b.trustees.consider(this,b,p,risk);

    }

    private void place(Resident p,Conditions c,int risk) {
        for(var entry:List.copyOf(b.resale.entrySet())) {
            Deal bond=b.deals.get(entry.getKey());
            long price=entry.getValue();
            if(c.shut || bond.end()<=b.day || price>b.cash(p.id)/2 || p.id.equals(bond.holder()) ||
                    p.id.equals(Banking.control(b,bond.writer())) ||
                    price>=bond.face()+bond.fee() || p.mood<50) continue;
            boolean solvent=bond.writer().equals(TOWN)?b.cash(TOWN)>=due(b,TOWN):
                    b.cash(bond.writer())>=due(b,bond.writer());
            if(solvent || risk>32 && price<=bond.face()/2) { purchase(b,p.id,bond); return; }
        }
        if(p.mood>60 && risk<20 && b.cash(p.id)>=8) {
            Deal savings=Banking.savings(b,b.cash(p.id));
            if(savings!=null) take(b,p.id,savings);
        }
        for(Firm f:households.choices(b,p.id)) {
            if(f.failed || f.id==1) continue;
            String a="c"+f.id;
            long held=b.get(p.id,a);
            if(b.orders.values().stream().anyMatch(o->o.asset().equals(a) && o.who().equals(p.id))) continue;
            if(held>0 && risk<24 && f.earnings()>f.paid && b.get(p.id,"p"+f.id)==0) {
                Order preferred=b.best("p"+f.id,false,p.id);
                if(preferred!=null && preferred.price()<=b.cash(p.id)/2 && preferred.price()<=f.earnings()-f.paid &&
                        b.best("p"+f.id,false,"")==preferred) {
                    b.order(p.id,"p"+f.id,true,1,preferred.price());
                    return;
                }
            }
            if(held>0) {
                if(!c.shut) f.ballot.resident(b,f,p,households,risk);
                if((p.mood<45 || b.danger>risk+40 || c.day%5==0) && !p.id.equals(f.director)) {
                    b.order(p.id,a,false,1,max(1,b.cash(f.key())/10+1)); break;
                }
            }
            // An observer prices only local recoverable ore, net of the expedition's prior charges.
            long ore=b.quotes.getOrDefault("ore",0L);
            long recovery=b.dispatches.estimate(b.day,ore,false,risk>25)*5;
            long residue=max(0,recovery-4-b.quotes.getOrDefault("grain",0L)-due(b,f.key()));
            long ceiling=f.kind==Trade.VENTURE?residue*clamp(100-b.danger+risk/2,0,100)/1000:
                max(0,b.cash(f.key())+f.earnings())/10+max(0,p.mood-45)/15;
            Order ask=b.best(a,false,p.id);
            if(held<3 && ask!=null && ask.price()<=min(b.cash(p.id),ceiling)) {
                b.order(p.id,a,true,1,ask.price()); break;
            }
            if(held<2 && ceiling>=2 && b.cash(p.id)>=ceiling && (ask==null || ask.price()>ceiling) &&
                    (p.id.equals(f.clerk) || f.earnings()>f.paid) && ceiling<=1_000_000) {
                b.order(p.id,a,true,1,ceiling);
                break;
            }
        }
    }

    private void institution(Firm f) {
        String who=f.key();
        if(f.kind==Trade.HOARD) BranchRecord.council(b,f);
        if(isBank(b,who) && Banking.liquid(b,f)<3) {
            for(Deal held:b.deals.values()) if(held.holder().equals(who) && held.end()>b.day &&
                    (held.kind()==Kind.BOND || held.kind()==Kind.SOVEREIGN) && !b.resale.containsKey(held.id())) {
                b.resale.put(held.id(),min(1_000_000L,max(1,held.face()*9/10)));
                break;
            }
        }
        if(b.estates.due(f.id)>0 || Banking.liquid(b,f)<1 || b.deals.size()>=230 || b.orders.size()>=490) return;
        if(f.kind==Trade.INSURER || f.kind==Trade.HOARD) {
            long cap=b.perils.active(b.day,Perils.Cause.BEAST)?6:4;
            if(Banking.liquid(b,f)>=cap && b.deals.values().stream().noneMatch(d->d.writer().equals(who)&&d.kind()==Kind.POLICY))
                offer(b,who,Kind.POLICY,CASH,1,cap,cap==6?2:1,4);
        }
        if(isBank(b,who)) {
            if(b.deals.values().stream().noneMatch(d->d.writer().equals(who)&&!d.live()&&d.kind()==Kind.SAVINGS) && due(b,who)<=b.cash(who))
                offer(b,who,Kind.SAVINGS,CASH,1,8,f.kind==Trade.COOP?2:1,7);
        }
        if(b.intelligence.research(b,f)) return;
        if(f.kind==Trade.INDEX || f.kind==Trade.FUND || f.kind==Trade.BROKER || "Tithe".equals(f.director)) {
            for(Firm target:b.firms.values()) {
                if(target.failed || target==f || target.id==1 || target.kind==Trade.INDEX || target.kind==Trade.FUND) continue;
                String a="c"+target.id;
                Order ask=b.best(a,false,who);
                if(ask==null || ask.price()>Banking.liquid(b,f) || b.get(who,a)>0) continue;
                if(f.kind==Trade.FUND && target.earnings()<=0) continue;
                if(f.kind==Trade.HOARD && target.kind==Trade.VENTURE &&
                        b.dispatches.estimate(b.day,b.quotes.getOrDefault("ore",0L),true,false)<ask.price()*2) continue;
                if(b.orders.values().stream().anyMatch(o->o.asset().equals(a) && o.who().equals(who) && !o.bid())) continue;
                b.order(who,a,true,1,ask.price());
                if(f.kind!=Trade.INDEX) break;
            }
        }
    }

    static Resident worker(Firm f,List<Resident> candidates) {
        return candidates.stream().max(Comparator.comparingInt((Resident p)->
            LabourMarket.skill(f,p))
            .thenComparingLong(p->-clamp(p.wage(),1,10))).orElseThrow();
    }
    long wage(Firm f,Resident worker) {
        boolean hazard=b.perils.active(b.day,Perils.Cause.PLAGUE) || f.kind==Trade.VENTURE && b.perils.unrest(b.day);
        return clamp(worker.wage,1,10)+(hazard?2:0);
    }
    private void operate(Firm f,Resident worker,Conditions c,Underwriting.Hazards hazards,long premium) {
        String who=f.key();
        if(c.shut || !worker.fed || shortage && f.kind==Trade.VENTURE) return;
        String input=InstitutionalOrders.input(f.kind);
        String output=Founders.output(f.kind);
        if(!b.quotes.containsKey(output)||!b.quotes.containsKey(input)) return;
        long cost=lots.ask(input),wage=wage(f,worker)+premium;
        long toll=f.kind==Trade.VENTURE?2:1;
        if(f.kind==Trade.VENTURE && CorporateControl.resident(b,f) && b.danger>35 &&
                b.deals.values().stream().noneMatch(d->d.kind()==Kind.POLICY && d.holder().equals(who))) {
            for(Deal d:b.deals.values()) if(d.kind()==Kind.POLICY && !d.live() && d.end()>b.day &&
                    !d.writer().equals(who) && (!b.perils.unrest(b.day) || d.fee()*4>=d.face()) && d.fee()+wage+toll+cost<=Banking.liquid(b,f) && d.fee()<=d.face()/3) {
                take(b,who,d); break;
            }
        }
        if(local) ReceiverSales.supply(b,f,input,output,wage+toll,lots);
        // Delivered forward, futures and documentary credit stock belongs to the
        // firm. Its purchase was booked at settlement. Never charge for it twice.
        long cash=Banking.liquid(b,f);
        // A mill adds one processing slot. It consumes a real extra lot, wage and toll.
        long capacity=f.scale+(mill && f.kind==Trade.SHOP?1L:0L);
        long held=min(min(capacity,b.get(who,input)),cash/(wage+toll));
        var purchase=lots.purchase(input,capacity-held,cash-held*(wage+toll),wage+toll);
        long buy=purchase.units();
        long count=held+buy;
        if(f.kind==Trade.TRADER && c.roads==0) count=0;
        long opening=b.cash(who);
        int counter=0;
        if(local && count>0) {
            b.send(TOWN,who,input,buy);
            b.change(who,input,-count);
            b.pay(who,TOWN,purchase.value());
            b.pay(who,worker.id,wage*count);
            Firm desk=Banking.counter(b,who);
            counter=desk.id;
            b.pay(who,desk.key(),toll*count);
            income(b,desk.key(),toll*count);
            if(!ShiftReceipt.covered(f.kind)) b.entry(who,"Shift · "+wage*count+" wages"+(premium==0?"":" including "+premium*count+" hiring premium")+
                " · "+purchase.value()+" supplies · "+toll*count+
                " clearing at desk #"+desk.id);
            f.wages+=wage*count; f.inputs+=purchase.value(); f.fees+=toll*count;
            f.clerk=worker.id; f.lastRun=b.day;
            var writ=f.kind==Trade.VENTURE?Salvage.choose(b,f,lots,wage+toll+cost):null;
            var cause=f.kind==Trade.VENTURE?
                hazards.draw(new Random(c.salt^((long)f.id<<32)^c.day*7919).nextInt(100)):null;
            if(f.kind==Trade.VENTURE) b.projects.trial(b,f,cause==null);
            if(cause!=null) {
                Underwriting.loss(b,f,cause);
                Salvage.close(b,writ,f,worker.id,0);
            } else {
                long units=f.kind==Trade.VENTURE?count*5:count;
                if(f.kind==Trade.VENTURE && c.day%4==0) {
                    // The miners' guild recognises its own pick marks and takes prior salvage.
                    b.change(TOWN,output,count); units-=count; f.report(News.SALVAGE,b.day);
                } else f.report(News.RETURN,b.day);
                b.change(who,output,units);
                Salvage.close(b,writ,f,worker.id,units);
            }
        }
        if(local) {
            long income=f.income,fees=f.fees;
            long sold=lots.sell(f,output,100,Long.MAX_VALUE);
            if(count>0 && ShiftReceipt.covered(f.kind))
                ShiftReceipt.file(b,f,opening,count,purchase,wage*count,sold,f.income-income,f.fees-fees,counter,premium*count);
            needed.computeIfPresent(output,(key,n)->max(0,n-sold));
        }
        if(local && CorporateControl.resident(b,f) && Banking.liquid(b,f)<cost+wage+toll && b.deals.size()<220 &&
                b.deals.values().stream().noneMatch(d->d.writer().equals(who)))
            offer(b,who,Kind.BOND,CASH,1,8,1,6);
    }
}
