package com.cybersicilian.exile_commons.finance;

import java.math.BigInteger;
import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** Outstanding unsecured balances survive the surrender of the original deed.
 * A secured lender takes the pledged lot in final satisfaction instead. */
final class Estates {
    record Claim(int priority,String creditor,long amount) {}
    private Map<Integer,List<Claim>> estates=new TreeMap<>();
    void restore() { estates=new TreeMap<>(estates); }
    long due(int id) {
        long n=0;
        for(Claim c:estates.getOrDefault(id,List.of())) n=addExact(n,c.amount);
        return n;
    }
    boolean owed(String who) {
        return estates.values().stream().flatMap(List::stream).anyMatch(c->c.creditor.equals(who));
    }
    List<String> statement(String who) {
        List<String> claims=new ArrayList<>();
        estates.forEach((id,rows)->{
            for(Claim c:rows) if(who.equals(c.creditor))
                claims.add("Estate #"+id+" · "+(c.priority==1?"deposit":"bond")+" · "+c.amount+" unpaid");
        });
        return claims;
    }
    void audit(Exchange b) {
        for(var entry:estates.entrySet()) {
            var f=b.firms.get(entry.getKey());
            require(f!=null && f.missed>0 && (f.failed || f.id==1) && !entry.getValue().isEmpty(),"Unknown estate");
            Set<String> seen=new HashSet<>();
            for(Claim c:entry.getValue()) require(c.amount>0 && (c.priority==1 || c.priority==2) &&
                !c.creditor.isEmpty() && !c.creditor.equals(f.key()) && seen.add(c.priority+"/"+c.creditor),"Bad recovery register");
            due(f.id);
        }
    }
    void leave(int id,int rank,String who,long amount) {
        var rows=estates.computeIfAbsent(id,k->new ArrayList<>());
        for(int i=0;i<rows.size();i++) {
            Claim c=rows.get(i);
            if(c.priority==rank && who.equals(c.creditor)) {
                rows.set(i,new Claim(rank,who,addExact(c.amount,amount)));
                return;
            }
        }
        rows.add(new Claim(rank,who,amount));
    }
    void inherit(String from,String to) {
        for(var e:estates.entrySet()) {
            var rows=e.getValue();
            for(Claim c:List.copyOf(rows)) if(c.creditor.equals(from)) {
                rows.remove(c);
                leave(e.getKey(),c.priority,to,c.amount);
            }
        }
    }
    /** One sweep per close. Later incoming payments wait for the next close if
     * their recipients have already cleared. Never recurse around a credit cycle. */
    void recover(Exchange b) {
        for(int id:List.copyOf(estates.keySet())) {
            Firm f=b.firms.get(id);
            long needed=due(id);
            Receivers.sell(b,f,needed);
            for(int rank=1;rank<=2 && b.cash(f.key())>0;rank++) pay(b,f,rank);
            if(estates.get(id).isEmpty()) estates.remove(id);
        }
    }
    private void pay(Exchange b,Firm f,int rank) {
        var claims=estates.get(f.id);
        long outstanding=0;
        for(Claim c:claims) if(c.priority==rank) outstanding=addExact(outstanding,c.amount);
        if(outstanding==0) return;
        long funds=min(outstanding,b.cash(f.key())), sum=0,distributed=0;
        var iterator=claims.listIterator();
        while(iterator.hasNext()) {
            Claim c=iterator.next();
            if(c.priority!=rank) continue;
            sum=addExact(sum,c.amount);
            long target=BigInteger.valueOf(funds).multiply(BigInteger.valueOf(sum))
                .divide(BigInteger.valueOf(outstanding)).longValueExact();
            long received=target-distributed;
            distributed=target;
            if(received==0) continue;
            b.pay(f.key(),c.creditor,received);
            Contracts.income(b,c.creditor,received);
            b.entry(c.creditor,"Estate #"+f.id+" · recovered "+received);
            if(received==c.amount) iterator.remove();
            else iterator.set(new Claim(rank,c.creditor,c.amount-received));
        }
    }
    /** Only surplus lots backed by a live local bid. Towns do not rescue
     * borrowers by purchasing at a model valuation. */
    void liquidateGoods(Exchange b,Map<String,Long> needed) {
        for(int id:estates.keySet()) {
            Firm f=b.firms.get(id);
            if(!f.failed) continue;
            for(var e:new TreeMap<>(needed).entrySet()) {
                long price=b.quotes.getOrDefault(e.getKey(),0L);
                if(price<=0 || e.getValue()<=0 || b.cash(TOWN)<price) continue;
                long n=min(min(e.getValue(),b.cash(TOWN)/price),b.get(f.key(),e.getKey()));
                n=min(n,ceilDiv(max(0,due(id)-b.cash(f.key())),price));
                if(n<=0) continue;
                long cost=multiplyExact(n,price);
                b.send(f.key(),TOWN,e.getKey(),n);
                b.pay(TOWN,f.key(),cost);
                Contracts.income(b,f.key(),cost);
                needed.put(e.getKey(),e.getValue()-n);
            }
        }
    }
}
