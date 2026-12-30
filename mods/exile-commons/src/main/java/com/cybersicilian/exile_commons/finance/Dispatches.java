package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** A branch can forward an observation already made, never a query of tomorrow's market.
 * Delivery persists with the book. No remote IDs, prices or rumours enter the website. */
public final class Dispatches {
    record Letter(String origin,long observed,long arrives,long ore,boolean loss,boolean rumour,boolean spirit,Map<String,Long> offers,List<Correspondents.Circular> credit) {}
    private final List<Letter> letters=new ArrayList<>();
    private int audits;
    public void carry(String source,Exchange from,long today,int distance,int speed,boolean shipment) {
        if(from.day<0 || from.day>=today) return;
        if(letters.stream().anyMatch(l->l.origin.equals(source)&&l.observed==from.day)) return;
        long price=from.quotes.getOrDefault("ore",0L);
        Map<String,Long> offers=new TreeMap<>();
        for(String id:List.of("grain","produce","meals","fish","meat","tools","ingots","stone","timber","create_parts"))
            if(from.quotes.containsKey(id)) offers.put(id,from.quotes.get(id));
        boolean loss=from.firms.values().stream().anyMatch(f->f.lastLoss==from.day);
        long travel=shipment?1:Math.max(1,(distance+speed-1L)/speed);
        var credit=Correspondents.observe(from);
        letters.add(new Letter(source,from.day,from.day+travel,price,loss,false,false,offers,credit));
        if(from.cash(HOARD)>from.firms.get(1).reserve)
            letters.add(new Letter(source,from.day,from.day+1,price,loss,false,true,offers,credit));
        while(letters.size()>256) letters.removeFirst();
    }
    record Copy(Letter secret,long publicDay) {}
    Copy leak(long day) {
        for(Letter s:letters.reversed()) {
            if(!s.spirit || s.rumour || s.ore<=0 || s.ore>1_000_000 || s.arrives>day || day-s.observed>=10) continue;
            if(letters.stream().anyMatch(l->!l.spirit && !l.rumour && l.origin.equals(s.origin) &&
                    l.observed>=s.observed && l.arrives<=day)) continue;
            for(Letter l:letters) if(!l.spirit && !l.rumour && l.origin.equals(s.origin) &&
                    l.observed==s.observed && l.arrives>day && l.arrives-l.observed<=10) return new Copy(s,l.arrives);
        }
        return null;
    }
    void rumour(Exchange b,String author,long claim) {
        require(!b.quotes.isEmpty()&&b.quotes.containsKey("ore")&&letters.size()<250,"No local ore board");
        require(letters.stream().noneMatch(l->l.rumour&&l.origin.equals(author)),"One outstanding circular per author");
        b.pay(author,HOARD,2); b.firms.get(1).income+=2;
        letters.add(new Letter(author,b.day,b.day+1,claim,claim!=b.quotes.get("ore"),true,false,null,null));
    }
    void dawn(Exchange b) {
        // Compare the claim with the price actually observed when it was posted.
        for(var l:letters) if(l.rumour && l.arrives<b.day && l.loss) {
            long fine=Math.min(6,b.cash(l.origin));
            b.pay(l.origin,HOARD,fine);
            b.firms.get(1).income+=fine;
            b.firms.get(1).report(News.AUDIT,b.day);
            audits++;
        }
        letters.removeIf(l->l.rumour?l.arrives<b.day:l.observed+10<b.day);
    }
    boolean hasCredit(String origin,long day) {
        return letters.stream().anyMatch(l->l.origin.equals(origin) && l.arrives<=day && l.observed+7>=day &&
            l.credit!=null && !l.credit.isEmpty());
    }
    List<Correspondents.Circular> offers(String origin,long day,boolean spirit) {
        for(var l:letters.reversed()) if(l.origin.equals(origin) && !l.rumour && l.arrives<=day && l.observed+7>=day &&
                (!l.spirit || spirit)) return l.credit==null?List.of():l.credit;
        return List.of();
    }
    long price(String origin,String good,long day,boolean banker) {
        for(var l:letters.reversed())
            if(l.origin.equals(origin) && !l.rumour && l.arrives<=day && l.observed+10>=day &&
                    (!l.spirit || banker) && l.offers!=null && l.offers.containsKey(good)) return l.offers.get(good);
        return 0;
    }
    long estimate(long day,long local,boolean banker,boolean credulous) {
        long sum=local*3,count=3;
        for(var l:letters) {
            if(l.ore==0 || l.arrives>day || l.spirit!=banker || l.rumour&&!credulous) continue;
            sum+=l.loss&&!l.rumour?l.ore/2:l.ore;
            count++;
        }
        return sum/count;
    }
    void read(long day,List<String> out) {
        var latest=letters.reversed().stream().filter(l->l.ore>0 && !l.spirit && l.arrives<=day).limit(3).toList();
        for(var l:latest) out.add((l.rumour?"Unverified circular":"Courier · observed day "+l.observed)+
                " · ore "+l.ore+(l.loss&&!l.rumour?" · expedition lost":""));
        if(audits>0) out.add("Vellum: We have audited "+audits+" exaggerations. Your optimism is now taxable.");
    }
}
