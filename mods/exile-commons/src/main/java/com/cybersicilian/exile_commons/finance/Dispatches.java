package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** A branch can forward an observation already made, never a query of tomorrow's market.
 * Delivery persists with the book. No remote IDs, prices or rumours enter the website. */
public final class Dispatches {
    record Letter(String origin,long observed,long arrives,long ore,boolean loss,boolean rumour,boolean spirit,Map<String,Long> offers,List<Correspondents.Circular> credit,Recruitment.Notice job) {}
    private final List<Letter> letters=new ArrayList<>();
    final Newspaper paper=new Newspaper();
    private int audits;
    boolean publish(Exchange b,Firm desk,long wage,int roads) {
        return paper.print(b,desk,wage,roads,letters);
    }
    public void carry(String source,Exchange from,long today,int distance,int speed,boolean shipment) {
        carry("",source,from,today,distance,speed,shipment);
    }
    public void carry(String destination,String source,Exchange from,long today,int distance,int speed,boolean shipment) {
        if(from.day<0 || from.day>=today || distance<0 || speed<=0 || destination.equals(source)) return;
        if(letters.stream().anyMatch(l->l.origin.equals(source)&&l.observed==from.day)) return;
        long price=from.quotes.getOrDefault("ore",0L);
        Map<String,Long> offers=new TreeMap<>();
        for(String id:List.of("grain","produce","meals","fish","meat","tools","ingots","stone","timber","create_parts"))
            if(from.quotes.containsKey(id)) offers.put(id,from.quotes.get(id));
        boolean loss=from.firms.values().stream().anyMatch(f->f.lastLoss==from.day);
        long travel=shipment?1:Math.max(1,(distance+speed-1L)/speed);
        if(!destination.isEmpty()) paper.receive(destination,from.dispatches.paper,from.day,travel);
        var credit=Correspondents.observe(from);
        letters.add(new Letter(source,from.day,from.day+travel,price,loss,false,false,offers,credit,Recruitment.observe(from)));
        if(from.cash(HOARD)>from.firms.get(1).reserve)
            letters.add(new Letter(source,from.day,from.day+1,price,loss,false,true,offers,credit,null));
        while(letters.size()>256) letters.removeFirst();
    }
    record Copy(Letter secret,long publicDay) {}
    Copy leak(long day) {
        for(Letter s:letters.reversed()) {
            if(!s.spirit || s.rumour || s.ore<=0 || s.ore>1_000_000 || s.arrives>day || day-s.observed>=10) continue;
            if(paper.publicDay(s.origin,s.observed,day)<=day) continue;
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
        letters.add(new Letter(author,b.day,b.day+1,claim,claim!=b.quotes.get("ore"),true,false,null,null,null));
    }
    void dawn(Exchange b) {
        paper.expire(b.day);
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
    /** Repeated dispatches from one source are updates, not independent votes.
     * Spirits can also read ordinary mail. Only a direct letter grants trading
     * access, regardless of how often a quotation circulates. */
    private Map<String,Newspaper.Report> reports(long day,boolean banker) {
        var out=new TreeMap<String,Newspaper.Report>();
        for(var l:letters) {
            if(l.ore<=0 || l.ore>1_000_000 || l.arrives>day || l.spirit&&!banker || l.rumour || day-l.observed>10) continue;
            Newspaper.accept(out,l.origin,new Newspaper.Report(l.observed,-1,l.arrives,l.ore,l.loss));
        }
        paper.read(day,out);
        return out;
    }
    long estimate(long day,long local,boolean banker,boolean credulous) {
        long sum=local*3,count=3;
        for(var r:reports(day,banker).values()) { sum+=r.estimate(); count++; }
        if(credulous) for(var l:letters) if(l.rumour && l.arrives==day) { sum+=l.ore; count++; }
        return sum/count;
    }
    List<Recruitment.Letter> jobs(long day) {
        var result=new ArrayList<Recruitment.Letter>();
        var seen=new HashSet<String>();
        for(var l:letters.reversed()) {
            if(l.rumour || l.spirit || l.arrives>day || !seen.add(l.origin)) continue;
            if(l.job!=null && l.job.posted()<=l.observed && day-l.job.posted()<=7)
                result.add(new Recruitment.Letter(l.origin,l.job,day));
        }
        return result;
    }
    void read(long day,List<String> out) {
        jobs(day).stream().limit(3).forEach(l->out.add("Hiring letter · "+l.terms().trade()+
            " · +"+l.terms().bonus()+" per lot if hired · posted day "+l.terms().posted()+". The job may already be filled."));
        for(var l:letters.reversed()) if(l.rumour && l.arrives==day) {
            out.add("Unverified circular · ore "+l.ore);
            break;
        }
        reports(day,false).values().stream().sorted(Comparator.comparingLong(Newspaper.Report::observed)
            .thenComparingLong(Newspaper.Report::arrived).reversed()).limit(3).map(Newspaper.Report::line).forEach(out::add);
        if(audits>0) out.add("Vellum: We have audited "+audits+" exaggerations. Your optimism is now taxable.");
    }
}
