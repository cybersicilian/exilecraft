package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** Written terms are immutable. An offer locks the writer's leg before it is advertised. */
final class Contracts {
    enum Kind { CALL, PUT, FORWARD, FUTURE, BOND, SOVEREIGN, CONVERTIBLE, MORTGAGE, LOAN, SHORT, POLICY, SWAP, CREDIT, SAVINGS }
    record Deal(int id,Kind kind,String writer,String holder,String asset,long units,long price,long fee,long end,long opened) {
        boolean live() { return !holder.isEmpty(); }
        long face() { return multiplyExact(units,price); }
        Deal sign(String who,long day) { return new Deal(id,kind,writer,who,asset,units,price,fee,end,day); }
        Deal inherit(String from,String into) {
            return new Deal(id,kind,writer.equals(from)?into:writer,holder.equals(from)?into:holder,asset,units,price,fee,end,opened);
        }
        boolean debt() { return switch(kind) {
            case BOND,SOVEREIGN,CONVERTIBLE,MORTGAGE,LOAN,SAVINGS -> true;
            default -> false;
        }; }
    }
    static long due(Exchange b,String who) {
        long sum=0;
        for(Deal d:b.deals.values()) if(d.live() && d.debt() && d.writer.equals(who))
            sum=addExact(sum,d.face()+d.fee);
        return sum;
    }
    static void command(Exchange b,String who,String[] a) {
        if(a[0].equals("offer")) {
            require(a.length==7,"offer kind asset units strike fee days");
            offer(b,who,Kind.valueOf(a[1].toUpperCase(Locale.ROOT)),a[2],number(a[3]),number(a[4]),number(a[5]),number(a[6]));
            return;
        }
        Deal d=b.deals.get((int)number(a[1]));
        require(d!=null && b.day<d.end,"Expired or absent deed");
        String escrow=lock(d.id);
        switch(a[0]) {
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
                        finish(b,d); return;
                    }
                    default -> throw new IllegalArgumentException("Settles at maturity");
                }
                b.release(escrow,who); b.deals.remove(d.id);
            }
            case "return" -> {
                require(d.holder.equals(who)&&d.kind==Kind.SHORT,"Borrower only");
                b.send(who,d.writer,d.asset,d.units); b.release(escrow,who); b.deals.remove(d.id);
            }
            case "margin" -> {
                require(d.holder.equals(who)&&d.kind==Kind.SHORT && a.length==3,"margin deed beads");
                b.pay(who,escrow,number(a[2]));
            }
            case "assign" -> {
                require(d.holder.equals(who)&&d.debt() && a.length==3,"Only lenders can assign a debt to a charter");
                String to=b.firm((int)number(a[2])).key();
                require(!to.equals(d.writer),"Cannot assign to borrower");
                b.deals.put(d.id,d.sign(to,d.opened));
            }
            default -> throw new IllegalArgumentException("Unknown instruction");
        }
    }
    static void offer(Exchange b,String who,Kind kind,String asset,long units,long price,long fee,long days) {
        require(days<=120 && b.deals.size()<256,"Maximum term is 120 days or register full");
        int id=b.serial();
        Deal d=new Deal(id,kind,who,"",asset,units,price,fee,addExact(b.day,days),b.day);
        long face=d.face();
        String escrow=lock(id);
        boolean goods=kind==Kind.FUTURE||kind==Kind.FORWARD||kind==Kind.SWAP;
        if(goods) require(b.quotes.containsKey(asset) && !asset.equals(CASH),"No local commodity fixing");
        else if(kind==Kind.SOVEREIGN||kind==Kind.SAVINGS||kind==Kind.CREDIT||kind==Kind.POLICY||kind==Kind.BOND)
            require(asset.equals(CASH),"Use beads");
        else b.security(asset);
        switch(kind) {
            case SOVEREIGN -> require(who.equals(TOWN),"Town only");
            case BOND -> require(who.startsWith("f"),"Corporate issuer only");
            case SAVINGS -> require(isBank(b,who),"Bank deposits only");
            case CONVERTIBLE -> require(who.equals("f"+asset.substring(1)),"Pledge your own treasury stock");
            case MORTGAGE -> require(b.security(asset).kind==Trade.SHOP || b.security(asset).kind==Trade.FACTORY,
                    "Mortgage a shop or factory stake");
            default -> { }
        }
        switch(kind) {
            case CALL,SHORT,CONVERTIBLE,MORTGAGE,LOAN,FUTURE,FORWARD -> b.send(who,escrow,asset,units);
            case PUT,SWAP,POLICY,CREDIT -> b.pay(who,escrow,face);
            default -> { }
        }
        b.deals.put(id,d);
    }
    static boolean isBank(Exchange b,String key) {
        return key.startsWith("f") && Set.of(Trade.HOARD,Trade.BANK,Trade.COOP).contains(b.firm(Integer.parseInt(key.substring(1))).kind);
    }
    static void take(Exchange b,String who,Deal d) {
        require(!d.live()&&!who.equals(d.writer)&&d.end>b.day,"Unavailable deed");
        String escrow=lock(d.id);
        if(d.debt()) b.pay(who,d.writer,d.face());
        else {
            if(d.kind==Kind.POLICY) require(who.startsWith("f")&&b.firm(Integer.parseInt(who.substring(1))).kind==Trade.VENTURE,"Expedition cover only");
            switch(d.kind) {
                case FORWARD,FUTURE,SWAP,CREDIT -> b.pay(who,escrow,d.face());
                case SHORT -> {
                    b.pay(who,escrow,d.face());
                    b.send(escrow,who,d.asset,d.units);
                }
                default -> { }
            }
            b.pay(who,d.writer,d.fee);
            income(b,d.writer,d.fee);
            expense(b,who,d.fee);
        }
        b.deals.put(d.id,d.sign(who,b.day));
    }
    static void income(Exchange b,String who,long n) {
        if(who.startsWith("f")) b.firms.get(Integer.parseInt(who.substring(1))).income+=n;
    }
    static void expense(Exchange b,String who,long n) {
        if(who.startsWith("f")) b.firms.get(Integer.parseInt(who.substring(1))).fees+=n;
    }
    static void finish(Exchange b,Deal d) {
        b.release(lock(d.id),d.writer);
        b.deals.remove(d.id);
    }
    static long margin(Exchange b,Deal d) {
        long last=b.tape.reversed().stream().filter(t->t.asset().equals(d.asset)).findFirst().map(Print::price).orElse(d.price);
        return max(0,multiplyExact(last,d.units)-b.cash(lock(d.id)));
    }
    static void settle(Exchange b) {
        List<Deal> due=new ArrayList<>(b.deals.values());
        // Secured claims and depositors precede general bondholders, then equity.
        due.sort(Comparator.comparingInt(d->switch(d.kind) {
            case MORTGAGE,LOAN,CONVERTIBLE -> 0;
            case SAVINGS -> 1;
            case BOND,SOVEREIGN -> 3;
            default -> 2;
        }));
        for(Deal d:due) {
            if(!b.deals.containsKey(d.id)) continue;
            String w=d.writer,h=d.holder,e=lock(d.id);
            if(d.end>b.day) {
                if(d.kind==Kind.SHORT && d.live() && margin(b,d)>0 && h.startsWith("f"))
                    b.firms.get(Integer.parseInt(h.substring(1))).report(News.MARGIN,b.day);
                continue;
            }
            if(!d.live()||w.equals(h)) { finish(b,d); continue; }
            if(d.debt()) {
                long owed=d.face()+d.fee;
                long paid=min(owed,b.cash(w));
                b.pay(w,h,paid);
                long interest=max(0,paid-d.face());
                income(b,h,interest); expense(b,w,interest);
                if(paid<owed) {
                    b.release(e,h);
                    expense(b,h,max(0,d.face()-paid));
                    if(w.startsWith("f")) liquidate(b,b.firms.get(Integer.parseInt(w.substring(1))),h,owed-paid);
                }
            } else switch(d.kind) {
                case FORWARD,FUTURE -> {
                    b.send(e,h,d.asset,d.units);
                    income(b,w,d.face()); expense(b,h,d.face());
                }
                case POLICY -> {
                    Firm venture=b.firms.get(Integer.parseInt(h.substring(1)));
                    if(venture.lastLoss>d.opened) {
                        // Toll collectors are civil servants unless the higher rider was paid.
                        boolean disputed=venture.lastLoss%3==0 && d.fee*4<d.face();
                        if(!disputed) { b.pay(e,h,d.face()); income(b,h,d.face()); expense(b,w,d.face()); }
                        venture.report(disputed?News.DISPUTE:News.RECOVERY,b.day);
                    }
                }
                case SHORT -> {
                    if(b.get(h,d.asset)>=d.units) {
                        b.send(h,w,d.asset,d.units); b.release(e,h);
                    } else if(h.startsWith("f")) b.firms.get(Integer.parseInt(h.substring(1))).report(News.DEFAULT,b.day);
                }
                case SWAP -> {
                    long fixing=b.quotes.getOrDefault(d.asset,d.price);
                    long net=clamp(multiplyExact(fixing-d.price,d.units),-d.face(),d.face());
                    b.pay(e,h,d.face()+net);
                    income(b,net>=0?h:w,abs(net)); expense(b,net>=0?w:h,abs(net));
                }
                case CREDIT -> b.pay(e,h,d.face());
                default -> { }
            }
            finish(b,d);
        }
    }
    static void liquidate(Exchange b,Firm f,String creditor,long deficiency) {
        f.report(f.id==1?News.RUN:News.LIQUIDATED,b.day);
        for(Order o:List.copyOf(b.orders.values()))
            if(o.who().equals(f.key()) || f.id!=1 && o.asset().substring(1).equals(""+f.id)) b.cancel(o.who(),o.id());
        f.failed=f.id!=1;
        for(Deal pending:List.copyOf(b.deals.values())) if(!pending.live() && pending.writer.equals(f.key())) finish(b,pending);
        // Released bid cash pays only the unpaid balance. Remaining cash stays for junior creditors.
        long recovery=min(b.cash(f.key()),deficiency);
        b.pay(f.key(),creditor,recovery);
        if(recovery==deficiency) return;
        for(String asset:List.copyOf(b.holdings.getOrDefault(f.key(),Map.of()).keySet())) {
            if(asset.equals(CASH)||asset.equals("c"+f.id)||asset.equals("p"+f.id)) continue;
            b.send(f.key(),creditor,asset,b.get(f.key(),asset));
        }
    }
    static void merge(Exchange b,Firm parent,Firm sub) {
        require(parent!=sub && sub.id!=1 && parent.kind==Trade.CORPORATION,"Choose a corporate parent and another firm");
        for(String asset:List.of("c"+sub.id,"p"+sub.id)) require(b.get(parent.key(),asset)==b.issued(asset),"All outside shares required");
        require(b.deals.values().stream().noneMatch(d->d.writer.equals(sub.key())||d.holder.equals(sub.key())||
                d.asset.equals("c"+sub.id)||d.asset.equals("p"+sub.id)),"Settle outstanding deeds first");
        for(Order o:List.copyOf(b.orders.values())) if(o.who().equals(sub.key()) || o.asset().substring(1).equals(""+sub.id))
            b.cancel(o.who(),o.id());
        b.release(sub.key(),parent.key());
        sub.failed=true; parent.scale+=sub.scale;
        parent.report(News.MERGER,b.day); sub.report(News.MERGER,b.day);
    }
}
