package com.cybersicilian.exile_commons.finance;

import java.math.BigInteger;
import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Resolve one debtor at a time, after delivery escrow clears. Equal rank shares a
 * pool by claim size. Only executed bids turn estate securities into cash. */
final class Receivers {
    private Receivers() {}
    private static int rank(Deal d) {
        return switch(d.kind()) {
            case MORTGAGE,LOAN,CONVERTIBLE -> 0;
            case SAVINGS -> 1;
            default -> 2;
        };
    }
    static void clear(Exchange b) {
        Map<String,List<Deal>> debts=new TreeMap<>();
        for(Deal d:b.deals.values()) if(d.live() && d.debt())
            debts.computeIfAbsent(d.writer(),k->new ArrayList<>()).add(d);
        for(var group:debts.entrySet()) {
            String borrower=group.getKey();
            List<Deal> all=group.getValue();
            List<Deal> today=all.stream().filter(d->d.dueOn(b.day)>0).toList();
            if(today.isEmpty()) continue;
            long minimum=0;
            for(Deal d:today) minimum=addExact(minimum,d.dueOn(b.day));
            boolean receiver=false;
            if(borrower.startsWith("f") && b.cash(borrower)<minimum) {
                Firm f=b.firms.get(Integer.parseInt(borrower.substring(1)));
                Improvements.cancel(b,f);
                for(Order o:List.copyOf(b.orders.values()))
                    if(o.who().equals(borrower)) b.cancel(borrower,o.id());
                for(Deal d:List.copyOf(b.deals.values())) {
                    if(borrower.equals(b.invited.get(d.id()))) refund(b,d);
                    if(!d.live() && d.writer().equals(borrower)) finish(b,d);
                }
                if(b.cash(borrower)<minimum) {
                    sell(b,f,minimum);
                    if(b.cash(borrower)<minimum) {
                        sell(b,f,balance(all));
                        receiver=true;
                        b.resale.keySet().removeIf(i->b.deals.get(i).holder().equals(borrower));
                        f.missed=incrementExact(f.missed);
                        f.failed=f.id!=1;
                        if(f.failed) {
                            CorporateControl.revoke(b,f);
                            Venues.close(b,f);
                        }
                        f.report(f.failed?News.LIQUIDATED:News.RUN,b.day);
                        for(Order o:List.copyOf(b.orders.values()))
                            if(o.asset().substring(1).equals(""+f.id)) b.cancel(o.who(),o.id());
                    }
                }
            }
            // A shortfall accelerates the affected claims together. Do not pay the first
            // deed in full while equally ranked creditors compete for the same cash.
            if(!receiver && b.cash(borrower)>=minimum) {
                for(Deal d:today) if(d.end()>b.day) instalment(b,d,d.dueOn(b.day));
                today=today.stream().filter(d->d.end()<=b.day).toList();
            }
            List<Deal> claims=receiver?all:today;
            for(int tier=0;tier<3;tier++) {
                int priority=tier;
                payRank(b,borrower,claims.stream().filter(d->rank(d)==priority)
                    .sorted(Comparator.comparingInt(Deal::id)).toList());
            }
        }
    }
    private static long balance(List<Deal> claims) {
        long total=0;
        for(Deal d:claims) total=addExact(total,d.balance());
        return total;
    }
    static void repay(Exchange b,Deal d) {
        payRank(b,d.writer(),List.of(d));
    }
    private static void payRank(Exchange b,String borrower,List<Deal> claims) {
        long total=balance(claims);
        long pool=min(total,b.cash(borrower));
        long cumulative=0, allocated=0;
        for(Deal d:claims) {
            long owed=d.balance();
            cumulative=addExact(cumulative,owed);
            // Exact cumulative division assigns indivisible beads once, in stable deed order.
            long target=BigInteger.valueOf(pool).multiply(BigInteger.valueOf(cumulative))
                    .divide(BigInteger.valueOf(total)).longValueExact();
            long paid=target-allocated;
            allocated=target;
            b.pay(borrower,d.holder(),paid);
            String receipt=d.kind()+" #"+d.id()+" · "+(paid<owed?"default":"repaid")+" "+DeskMoney.amount(paid)+" of "+DeskMoney.amount(owed)+
                (paid<owed && b.get(lock(d.id()),d.asset())>0?" · seized "+d.units()+" "+d.asset():"");
            b.entry(borrower,receipt);
            b.entry(d.holder(),receipt);
            BranchRecord.record(b,d,paid==owed?BranchRecord.Result.REPAID:BranchRecord.Result.DEFAULT);
            b.projects.clear(b,d,paid);
            long interest=max(0,paid-d.principal());
            long gain=paid-b.basis.getOrDefault(d.id(),d.principal());
            if(gain>0) income(b,d.holder(),gain);
            if(gain<0) expense(b,d.holder(),-gain);
            expense(b,borrower,interest);
            if(paid<owed) {
                if(rank(d)>0 && borrower.startsWith("f"))
                    b.estates.leave(Integer.parseInt(borrower.substring(1)),rank(d),d.holder(),owed-paid);
                b.release(lock(d.id()),d.holder());
                if(d.holder().startsWith("f")) b.firms.get(Integer.parseInt(d.holder().substring(1))).report(News.DEFAULT,b.day);
            }
            finish(b,d);
        }
    }
    static void sell(Exchange b,Firm f,long needed) {
        String who=f.key();
        for(String asset:List.copyOf(b.holdings.getOrDefault(who,Map.of()).keySet())) {
            if(!asset.matches("[cp][1-9][0-9]{0,8}") || asset.substring(1).equals(""+f.id)) continue;
            while(b.cash(who)<needed && b.get(who,asset)>0) {
                Order bid=b.best(asset,true,who);
                if(bid==null || b.orders.size()>=512) break;
                long n=min(min(bid.units(),b.get(who,asset)),ceilDiv(needed-b.cash(who),bid.price()));
                b.order(who,asset,false,n,bid.price());
            }
        }
    }
}
