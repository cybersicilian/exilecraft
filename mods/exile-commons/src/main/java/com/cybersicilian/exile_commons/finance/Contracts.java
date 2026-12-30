package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.BranchRecord.Result.*;

/** Written terms are immutable. An offer locks the writer's leg before it is advertised. */
final class Contracts {
    enum Kind { CALL, PUT, FORWARD, FUTURE, BOND, SOVEREIGN, CONVERTIBLE, MORTGAGE, LOAN, SHORT, POLICY, SWAP, CREDIT, SAVINGS, CALAMITY, WRIT;
        boolean debt() {
            return switch(this) {
                case BOND,SOVEREIGN,CONVERTIBLE,MORTGAGE,LOAN,SAVINGS -> true;
                default -> false;
            };
        }
    }
    record Deal(int id,Kind kind,String writer,String holder,String asset,long units,long price,long fee,long end,long opened,long prepaid,boolean daily) {
        Deal(int id,Kind kind,String writer,String holder,String asset,long units,long price,long fee,long end,long opened) {
            this(id,kind,writer,holder,asset,units,price,fee,end,opened,0,false);
        }
        boolean secured() { return kind==Kind.LOAN || kind==Kind.MORTGAGE; }
        long principal() { return subtractExact(face(),prepaid); }
        long balance() { return addExact(principal(),fee); }
        Deal payDown(long amount) {
            return new Deal(id,kind,writer,holder,asset,units,price,fee,end,opened,addExact(prepaid,amount),daily);
        }
        // Integer cumulative targets avoid rounding drift and double collection on catch-up.
        long dueOn(long day) {
            if(day>=end) return balance();
            if(!daily || day<=opened) return 0;
            return max(0,multiplyExact(face(),day-opened)/(end-opened)-prepaid);
        }
        String schedule(long today) {
            if(!daily) return "";
            Deal signed=live()?this:sign("",today);
            for(long next=today+1;next<=end;next++) {
                long amount=signed.dueOn(next);
                if(amount>0) return "Daily principal · next "+DeskMoney.amount(amount)+" on day "+next+
                    " · interest at maturity. A missed payment makes the full balance due.";
            }
            return "";
        }
        boolean live() { return !holder.isEmpty(); }
        long face() { return multiplyExact(units,price); }
        Deal sign(String who,long day) { return new Deal(id,kind,writer,who,asset,units,price,fee,end,day,prepaid,daily); }
        Deal inherit(String from,String into) {
            return new Deal(id,kind,writer.equals(from)?into:writer,holder.equals(from)?into:holder,asset,units,price,fee,end,opened,prepaid,daily);
        }
        boolean debt() { return kind.debt(); }
    }
    record Counter(long price,long fee) {
        long cost(Deal d) { return addExact(multiplyExact(d.units,price),fee); }
    }
    static void refund(Exchange b,Deal d) {
        Counter c=b.counters.remove(d.id);
        if(c!=null) b.pay(lock(d.id),b.invited.get(d.id),c.cost(d));
    }
    static void dueNotice(Exchange b,Deal d,String note) {
        String text="Forward #"+d.id+" · "+note;
        b.entry(d.writer,text);
        b.entry(b.invited.get(d.id),text);
    }
    static long due(Exchange b,String who) {
        long sum=who.startsWith("f")?b.estates.due(Integer.parseInt(who.substring(1))):0;
        for(Deal d:b.deals.values()) if(d.live() && d.kind==Kind.FUTURE && d.holder.equals(who))
            sum=addExact(sum,d.face()-b.cash(lock(d.id)));
        else if(d.live() && d.debt() && d.writer.equals(who))
            sum=addExact(sum,d.balance());
        return sum;
    }
    static void command(Exchange b,String who,String[] a) {
        if(a[0].equals("forward")) {
            require(a.length==7,"forward buyer-charter good units price fee days");
            String buyer=b.firm((int)number(a[1])).key();
            require(!buyer.equals(who),"Choose a different charter");
            offer(b,who,Kind.FORWARD,a[2],number(a[3]),number(a[4]),number(a[5]),number(a[6]));
            b.invited.put(b.next-1,buyer);
            return;
        }
        if(a[0].equals("offer")) {
            require(a.length==7 || a.length==8,"offer kind asset units strike fee days [daily|maturity]");
            Kind kind=Kind.valueOf(a[1].toUpperCase(Locale.ROOT));
            if(a.length==8) require((kind==Kind.MORTGAGE || kind==Kind.LOAN) &&
                Set.of("daily","maturity").contains(a[7]),"Choose Daily or Maturity for a secured loan");
            offer(b,who,kind,a[2],number(a[3]),number(a[4]),number(a[5]),number(a[6]),a.length==8 && a[7].equals("daily"));
            return;
        }
        require(a.length>=2,"Choose a deed");
        Deal d=b.deals.get((int)number(a[1]));
        require(d!=null && b.day<d.end,"Expired or absent deed");
        String escrow=lock(d.id);
        switch(a[0]) {
            case "counter" -> {
                require(a.length==4 && !d.live() && who.equals(b.invited.get(d.id)) && !b.counters.containsKey(d.id),
                    "Only the invited buyer can counter once. Withdraw to revise.");
                Counter proposal=new Counter(number(a[2]),number(a[3]));
                require(d.price!=proposal.price || d.fee!=proposal.fee,"Take the existing terms instead");
                b.pay(who,escrow,proposal.cost(d));
                b.counters.put(d.id,proposal);
                dueNotice(b,d,"countered at "+proposal.price+" plus "+proposal.fee+" fee");
            }
            case "agree","retract","decline" -> {
                Counter proposal=b.counters.get(d.id);
                String buyer=b.invited.get(d.id);
                require(proposal!=null && !d.live() && who.equals(a[0].equals("retract")?buyer:d.writer),
                    "No counteroffer for this account");
                refund(b,d);
                if(a[0].equals("agree")) {
                    if(buyer.startsWith("f")) b.firm(Integer.parseInt(buyer.substring(1)));
                    Deal amended=new Deal(d.id,d.kind,d.writer,"",d.asset,d.units,proposal.price,proposal.fee,d.end,d.opened);
                    take(b,buyer,amended);
                    dueNotice(b,d,"accepted at "+proposal.price);
                } else dueNotice(b,d,"refunded");
            }
            case "redeem" -> {
                require(d.live() && d.kind==Kind.SAVINGS && who.equals(d.holder),"Deposit holder only");
                require(b.cash(d.writer)>=d.face(),"Insufficient bank cash. Principal remains at risk.");
                b.pay(d.writer,who,d.face());
                b.entry(who,"Deposit #"+d.id+" withdrawn early · returned "+d.face()+" · interest forfeited "+d.fee);
                b.entry(d.writer,"Deposit #"+d.id+" withdrawn early · paid "+d.face());
                BranchRecord.record(b,d,RETURNED);
                finish(b,d);
                if(b.cash(d.writer)<due(b,d.writer)) {
                    Firm bank=b.firms.get(Integer.parseInt(d.writer.substring(1)));
                    bank.report(News.RUN,b.day);
                }
            }
            case "instalment" -> {
                require(a.length==3 && d.live() && d.writer.equals(who) && d.secured(),"Choose your own secured loan");
                long amount=number(a[2]);
                require(amount<d.principal(),"Use Repay for the last principal and interest");
                instalment(b,d,amount);
            }
            case "repay" -> {
                require(d.live() && d.writer.equals(who) && (d.kind==Kind.LOAN || d.kind==Kind.MORTGAGE),
                    "Only a secured borrower may repay early");
                require(b.cash(who)>=d.balance(),"Remaining principal and interest required");
                Receivers.repay(b,d);
            }
            case "claim" -> {
                require(d.kind==Kind.POLICY && d.holder.equals(who) && Underwriting.proof(b,d)!=null,
                        "Only the insured venture can file a recorded loss");
                BranchRecord.record(b,d,Underwriting.adjudicate(b,d));
                finish(b,d);
            }
            case "refuse" -> {
                require(!d.live() && who.equals(b.invited.get(d.id)),"Only the invited buyer can refuse");
                dueNotice(b,d,"refused · goods and any counter payment released");
                finish(b,d);
            }
            case "close" -> {
                require(!d.live() && d.writer.equals(who),"Only the writer can withdraw an unsigned offer");
                finish(b,d);
            }
            case "take" -> take(b,who,d);
            case "exercise" -> {
                require(who.equals(d.holder),"Holder only");
                require(a.length==(d.kind==Kind.CREDIT?3:2),"Check the exercise terms");
                switch(d.kind) {
                    case CALL -> b.pay(who,d.writer,d.face());
                    case PUT -> b.send(who,d.writer,d.asset,d.units);
                    case CONVERTIBLE -> { }
                    case CREDIT -> {
                        require(a.length==3,"exercise deed beneficiary-charter");
                        Firm payee=b.firm((int)number(a[2]));
                        require(!payee.key().equals(who),"Choose a separate beneficiary");
                        b.pay(escrow,payee.key(),d.face());
                        BranchRecord.record(b,d,EXERCISED);
                        finish(b,d); return;
                    }
                    default -> throw new IllegalArgumentException("Settles at maturity");
                }
                BranchRecord.record(b,d,EXERCISED);
                if(d.kind==Kind.CALL) TradingDesk.stock(b,d.asset,who,d.writer,d.units,d.face());
                if(d.kind==Kind.PUT) TradingDesk.stock(b,d.asset,d.writer,who,d.units,d.face());
                b.release(escrow,who); remove(b,d);
            }
            case "short" -> require(ShortCover.open(b,d,who),"Use an open share loan with a full independent bid and funded collateral.");
            case "cover" -> {
                require(d.holder.equals(who) && d.kind==Kind.SHORT,"Share borrower only");
                require(ShortCover.execute(b,d),"Need independent asks for every missing share and sufficient free cash. Return directly if already covered.");
            }
            case "return" -> {
                require(d.holder.equals(who)&&d.kind==Kind.SHORT,"Borrower only");
                BranchRecord.record(b,d,RETURNED);
                b.send(who,d.writer,d.asset,d.units); b.release(escrow,who); remove(b,d);
            }
            case "margin" -> {
                require(d.holder.equals(who)&&(d.kind==Kind.SHORT || d.kind==Kind.FUTURE) && a.length==3,"margin deed beads");
                long topUp=number(a[2]);
                require(d.kind!=Kind.FUTURE || topUp<=d.face()-b.cash(escrow),"Above purchase price");
                b.pay(who,escrow,topUp);
                if(margin(b,d)==0) b.calls.remove(d.id);
            }
            case "list","unlist" -> {
                require(who.equals(d.holder) && (d.kind==Kind.BOND || d.kind==Kind.SOVEREIGN || d.kind==Kind.CONVERTIBLE),
                        "Only the holder may list a corporate, convertible or treasury bond");
                if(a[0].equals("list")) {
                    require(a.length==3,"list deed total-price");
                    b.resale.put(d.id,number(a[2]));
                } else require(b.resale.remove(d.id)!=null,"Not listed");
            }
            case "purchase" -> purchase(b,who,d);
            case "assign" -> {
                require(d.holder.equals(who)&&d.debt() && a.length==3,"Only lenders can assign a debt to a charter");
                String to=b.firm((int)number(a[2])).key();
                require(!to.equals(d.writer),"Cannot assign to borrower");
                require(!to.equals(who),"Choose a different holder");
                b.resale.remove(d.id);
                b.deals.put(d.id,d.sign(to,d.opened));
            }
            default -> throw new IllegalArgumentException("Unknown instruction");
        }
    }
    static void instalment(Exchange b,Deal d,long amount) {
        require(d.live() && d.secured() && amount>0 && amount<d.principal(),"Invalid instalment");
        b.pay(d.writer,d.holder,amount);
        Deal revised=d.payDown(amount);
        b.deals.put(d.id,revised);
        String receipt=d.kind+" #"+d.id+" · principal paid "+amount+" · due "+revised.balance()+" by day "+d.end;
        b.entry(d.writer,receipt);
        b.entry(d.holder,receipt);
    }
    static void offer(Exchange b,String who,Kind kind,String asset,long units,long price,long fee,long days) {
        offer(b,who,kind,asset,units,price,fee,days,false);
    }
    static void offer(Exchange b,String who,Kind kind,String asset,long units,long price,long fee,long days,boolean daily) {
        require(days<=120 && b.deals.size()<256,"Maximum term is 120 days or register full");
        int id=b.serial();
        Deal d=new Deal(id,kind,who,"",asset,units,price,fee,addExact(b.day,days),b.day,0,daily);
        require(!daily || d.secured() && days>=2 && d.face()>=2,"Daily requires at least two days and two principal");
        long face=d.face();
        String escrow=lock(id);
        boolean goods=kind==Kind.FUTURE||kind==Kind.FORWARD||kind==Kind.SWAP || kind==Kind.WRIT && asset.equals("ore");
        if(kind==Kind.CALAMITY) require(asset.equals(CASH)||asset.equals(Perils.CARGO),"Choose stores or cargo");
        else if(goods) require(b.quotes.containsKey(asset) && !asset.equals(CASH),"No local commodity fixing");
        else if(kind==Kind.WRIT) require(asset.equals(CASH)||Expeditions.hunt(d),"Choose a delve, ore or Great Hunt");
        else if(kind==Kind.SOVEREIGN||kind==Kind.SAVINGS||kind==Kind.CREDIT||kind==Kind.POLICY||kind==Kind.BOND)
            require(asset.equals(CASH),"Use beads");
        else if(MarketGround.asset(asset)) b.ground.secure(b,d);
        else b.security(asset);
        Trade trade=who.startsWith("f")?b.firm(Integer.parseInt(who.substring(1))).kind:null;
        require(writer(kind,trade,who.equals(TOWN)),switch(kind) {
            case SOVEREIGN -> "Town only";
            case SAVINGS -> "Bank deposits only";
            case BOND -> "Corporate issuer only";
            default -> "Pledge your own treasury stock";
        });
        switch(kind) {
            case WRIT -> require(units==1 && days>=2 && price>=8 && fee*4<=price,"Writ needs a bounty of eight or more and a fee up to a quarter");
            case CALAMITY -> require(units==1 && days==7 && fee*4<=price,"Offer calamity beads 1 cap premium 7 with premium at most a quarter of cap");
            case CONVERTIBLE -> require(who.equals("f"+asset.substring(1)),"Pledge your own treasury stock");
            case MORTGAGE -> require(MarketGround.asset(asset) || property(b.security(asset).kind),
                    "Mortgage a market lease or a shop or factory stake");
            default -> { }
        }
        switch(kind) {
            case CALL,SHORT,CONVERTIBLE,MORTGAGE,LOAN,FUTURE,FORWARD -> b.send(who,escrow,asset,units);
            case PUT,SWAP,POLICY,CREDIT,CALAMITY,WRIT -> b.pay(who,escrow,face);
            default -> { }
        }
        b.deals.put(id,d);
    }
    static boolean writer(Kind kind,Trade trade,boolean town) {
        return switch(kind) {
            case SOVEREIGN -> town;
            case SAVINGS -> bank(trade);
            case BOND,CONVERTIBLE -> trade!=null;
            default -> true;
        };
    }
    static boolean bank(Trade trade) { return trade==Trade.HOARD || trade==Trade.BANK || trade==Trade.COOP; }
    static boolean property(Trade trade) { return trade==Trade.SHOP || trade==Trade.FACTORY; }
    static boolean isBank(Exchange b,String key) {
        return key.startsWith("f") && bank(b.firm(Integer.parseInt(key.substring(1))).kind);
    }
    static void take(Exchange b,String who,Deal d) {
        require(!d.live()&&!who.equals(d.writer)&&d.end>b.day && !b.counters.containsKey(d.id),"Unavailable deed");
        String escrow=lock(d.id);
        require(b.invited.getOrDefault(d.id,who).equals(who),"Private forward");
        if(MarketGround.asset(d.asset)) b.ground.secure(b,d);
        var borrower=Refinancing.issuer(b,d);
        require(borrower==null || Refinancing.current(b,borrower),"The deposit gap changed");
        if(d.debt()) {
            b.pay(who,d.writer,d.face());
            String terms=d.kind+" #"+d.id+" · "+DeskMoney.amount(d.face());
            String due=" · "+DeskMoney.amount(d.balance())+" due day "+d.end;
            b.entry(d.writer,terms+" received"+due);
            b.entry(who,terms+" advanced"+due);
        } else {
            if(d.kind==Kind.WRIT) b.writs.depart(b,d,who);
            if(d.kind==Kind.CALAMITY) require(who.equals(TOWN),"Only the town owns these stores");
            if(d.kind==Kind.POLICY) {
                require(who.startsWith("f") && b.firm(Integer.parseInt(who.substring(1))).kind==Trade.VENTURE,"Expedition cover only");
                require(b.deals.values().stream().noneMatch(p->p.kind==Kind.POLICY && who.equals(p.holder)),
                    "Only one policy per expedition company");
            }
            switch(d.kind) {
                case FUTURE -> b.pay(who,escrow,ceilDiv(d.face(),4L));
                case FORWARD,SWAP,CREDIT -> b.pay(who,escrow,d.face());
                case SHORT -> {
                    b.pay(who,escrow,d.face());
                    b.send(escrow,who,d.asset,d.units);
                }
                default -> { }
            }
            b.pay(who,d.writer,d.fee);
            b.entry(d.writer,d.kind+" #"+d.id+" signed · fee +"+d.fee);
            b.entry(who,d.kind+" #"+d.id+" signed · fee −"+d.fee);
            if(d.kind==Kind.CALL || d.kind==Kind.PUT) {
                if(!b.invited.containsKey(d.id)) b.history.option(d,b.day);
                TradingDesk.flow(b,who,0,0,0,-d.fee);
                TradingDesk.flow(b,d.writer,0,0,0,d.fee);
            }
            income(b,d.writer,d.fee);
            expense(b,who,d.fee);
        }
        b.deals.put(d.id,d.sign(who,b.day));
        BranchRecord.record(b,b.deals.get(d.id),SIGNED);
    }
    static void income(Exchange b,String who,long n) {
        if(who.startsWith("f")) { Firm f=b.firms.get(Integer.parseInt(who.substring(1))); f.income=addExact(f.income,n); }
    }
    static void expense(Exchange b,String who,long n) {
        if(who.startsWith("f")) { Firm f=b.firms.get(Integer.parseInt(who.substring(1))); f.fees=addExact(f.fees,n); }
    }
    static void purchase(Exchange b,String who,Deal d) {
        Long ask=b.resale.get(d.id);
        require(ask!=null && d.end>b.day && d.live() && !d.writer.equals(who) && !d.holder.equals(who),
                "Choose another holder’s live listing");
        EstateMarket.check(b,d,ask);
        b.pay(who,d.holder,ask);
        EstateMarket.record(b,d,ask,who);
        long gain=ask-b.basis.getOrDefault(d.id,d.face());
        if(gain>0) income(b,d.holder,gain);
        if(gain<0) expense(b,d.holder,-gain);
        b.basis.put(d.id,ask);
        b.lastSale.put(d.id,b.day);
        b.resale.remove(d.id);
        b.deals.put(d.id,d.sign(who,d.opened));
    }
    static void remove(Exchange b,Deal d) {
        if(d.live() && !d.debt()) {
            String event=d.kind+" #"+d.id+(d.end<=b.day?" matured":" closed");
            b.entry(d.holder,event);
            b.entry(d.writer,event);
        }
        if(d.kind==Kind.POLICY) b.writs.closePolicy(d);
        if(d.kind==Kind.WRIT && (!Salvage.ore(d) || d.end<=b.day)) b.writs.expire(b,d);
        var borrower=Refinancing.issuer(b,d);
        if(borrower!=null) borrower.bill=null;
        b.shortSales.remove(d.id);
        b.deals.remove(d.id); b.invited.remove(d.id); b.calls.remove(d.id);
        b.resale.remove(d.id); b.basis.remove(d.id); b.lastSale.remove(d.id);
        if(d.asset.matches("c[0-9]+")) {
            Firm f=b.firms.get(Integer.parseInt(d.asset.substring(1)));
            if(f!=null) f.ballot.reconcile(b,f);
        }
    }
    static void finish(Exchange b,Deal d) {
        refund(b,d);
        b.release(lock(d.id),d.writer);
        remove(b,d);
    }
    static long margin(Exchange b,Deal d) {
        if(d.kind==Kind.FUTURE) {
            long spot=b.quotes.getOrDefault(d.asset,d.price);
            long required=max(ceilDiv(d.face(),4L),multiplyExact(max(0,d.price-spot),d.units));
            return max(0,required-b.cash(lock(d.id)));
        }
        long last=b.history.mark(b,d.asset,d.price);
        return max(0,multiplyExact(last,d.units)-b.cash(lock(d.id)));
    }
    static void settle(Exchange b) {
        for(Deal d:List.copyOf(b.deals.values())) {
            String w=d.writer,h=d.holder,e=lock(d.id);
            if(d.live() && w.equals(h)) {
                b.projects.clear(b,d,0);
                finish(b,d);
                continue;
            }
            if(d.end>b.day) {
                if(!d.live() || d.kind!=Kind.SHORT && d.kind!=Kind.FUTURE) continue;
                if(margin(b,d)==0) { b.calls.remove(d.id); continue; }
                long first=b.calls.computeIfAbsent(d.id,k->b.day);
                if(h.startsWith("f")) b.firms.get(Integer.parseInt(h.substring(1))).report(News.MARGIN,b.day);
                if(first==b.day) continue;
                // One full dawn to cure. An uncured short is recalled, a future closes out.
            }
            if(!d.live()) { finish(b,d); continue; }
            if(d.debt()) continue;
            BranchRecord.Result outcome=LAPSED;
            switch(d.kind) {
                case FUTURE -> {
                    long outstanding=d.face()-b.cash(e);
                    if(d.end>b.day || b.cash(h)<outstanding) {
                        long loss=multiplyExact(max(0,d.price-b.quotes.getOrDefault(d.asset,d.price)),d.units);
                        outcome=DEFAULT;
                        long recovery=min(loss,b.cash(e));
                        b.pay(e,h,b.cash(e)-recovery);
                        income(b,w,recovery); expense(b,h,recovery);
                        if(h.startsWith("f")) b.firms.get(Integer.parseInt(h.substring(1))).report(News.DEFAULT,b.day);
                        break;
                    }
                    outcome=DELIVERED;
                    b.pay(h,e,outstanding);
                    b.send(e,h,d.asset,d.units);
                    income(b,w,d.face()); expense(b,h,d.face());
                }
                case FORWARD -> {
                    outcome=DELIVERED;
                    b.send(e,h,d.asset,d.units);
                    income(b,w,d.face()); expense(b,h,d.face());
                }
                case POLICY -> outcome=Underwriting.adjudicate(b,d);
                case SHORT -> {
                    outcome=b.get(h,d.asset)>=d.units?RETURNED:DEFAULT;
                    if(outcome==DEFAULT) ShortCover.realize(b,d,b.cash(e));
                    if(b.get(h,d.asset)>=d.units) {
                        b.send(h,w,d.asset,d.units); b.release(e,h);
                    } else if(h.startsWith("f")) b.firms.get(Integer.parseInt(h.substring(1))).report(News.DEFAULT,b.day);
                }
                case SWAP -> {
                    outcome=FIXED;
                    long fixing=b.quotes.getOrDefault(d.asset,d.price);
                    long net=clamp(multiplyExact(fixing-d.price,d.units),-d.face(),d.face());
                    b.pay(e,h,d.face()+net);
                    income(b,net>=0?h:w,abs(net)); expense(b,net>=0?w:h,abs(net));
                }
                case CREDIT -> b.pay(e,h,d.face());
                default -> { }
            }
            BranchRecord.record(b,d,outcome);
            finish(b,d);
        }
        b.estates.recover(b);
        Receivers.clear(b);
        EstateMarket.list(b);
    }
    static void merge(Exchange b,Firm parent,Firm sub) {
        require(parent!=sub && sub.id!=1 && parent.kind==Trade.CORPORATION,"Choose a corporate parent and another firm");
        for(String asset:List.of("c"+sub.id,"p"+sub.id)) require(b.get(parent.key(),asset)==b.issued(asset),"All outside shares required");
        require(!b.branches.owed(sub.id),"Await outstanding branch collections");
        require(!b.estates.owed(sub.key()),"Wait for the receiver to clear outstanding claims");
        require(!b.invited.containsValue(sub.key()) && b.deals.values().stream().noneMatch(d->d.writer.equals(sub.key())||d.holder.equals(sub.key())||
                d.asset.equals("c"+sub.id)||d.asset.equals("p"+sub.id)),"Settle outstanding deeds first");
        for(Order o:List.copyOf(b.orders.values())) if(o.who().equals(sub.key()) || o.asset().substring(1).equals(""+sub.id))
            b.cancel(o.who(),o.id());
        Improvements.cancel(b,sub);
        Venues.close(b,sub);
        b.release(sub.key(),parent.key());
        sub.failed=true; parent.scale+=sub.scale;
        parent.report(News.MERGER,b.day); sub.report(News.MERGER,b.day);
    }
}
