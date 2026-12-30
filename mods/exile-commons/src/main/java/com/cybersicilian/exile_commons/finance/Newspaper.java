package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Dispatches.Letter;

/**
 * The assay column carries a quotation, never the source's offers, credit
 * invitations or names. A paid local edition travels one further road. A
 * subscriber cannot print another edition from a clipping.
 */
final class Newspaper {
    private record Issue(String origin,long observed,long ore,boolean loss,long printed,int desk) {}
    private record Copy(Issue issue,long arrives) {}
    private Issue edition;
    private final List<Copy> copies=new ArrayList<>();

    private static boolean exposed(Exchange b,Firm desk) {
        String who=desk.key();
        if(b.get(who,"ore")>0) return true;
        for(Firm f:b.firms.values()) if(!f.failed && f.kind==Trade.VENTURE &&
                (b.get(who,"c"+f.id)>0 || b.get(who,"p"+f.id)>0)) return true;
        for(var d:b.deals.values()) if(d.live() && d.asset().equals("ore") &&
                (who.equals(d.writer()) || who.equals(d.holder()))) return true;
        return false;
    }

    /** One bead to the town for the licence. The desk pays the editor's
     * actual wage after a successful match, through the usual hiring round. */
    boolean print(Exchange b,Firm desk,long wage,int roads,List<Letter> mail) {
        long local=b.quotes.getOrDefault("ore",0L);
        if(roads<2 || local<=0 || edition!=null && edition.printed>=b.day) return false;
        if(desk.staff==null && !exposed(b,desk)) return false;
        Map<String,Letter> newest=new TreeMap<>();
        for(var l:mail) {
            if(l.rumour() || l.spirit() || l.arrives()>b.day || b.day-l.observed()>5 ||
                    l.ore()<=0 || l.ore()>1_000_000) continue;
            newest.merge(l.origin(),l,(x,y)->x.observed()>y.observed()?x:y);
        }
        Letter lead=null;
        long best=-1;
        for(var l:newest.values()) {
            // A run closes the whole inbox. Otherwise two old stories can
            // alternate on successive days, paying for the same news twice.
            if(edition!=null && l.arrives()<=edition.printed) continue;
            long gap=abs(l.ore()-local);
            if(desk.staff==null && !l.loss() && gap<=wage+1) continue;
            long score=(l.loss()?1_000_001:0)+gap;
            if(score>best) { lead=l; best=score; }
        }
        if(lead==null) return false;
        b.pay(desk.key(),TOWN,1);
        Contracts.expense(b,desk.key(),1);
        edition=new Issue(lead.origin(),lead.observed(),lead.ore(),lead.loss(),b.day,desk.id);
        b.entry(desk.key(),"The Daily Assay · licence 1 · observation from day "+lead.observed()+
            ". Circulation depends on the roads. So, regrettably, does the readership.");
        return true;
    }

    void receive(String destination,Newspaper paper,long close,long travel) {
        Issue s=paper.edition;
        if(s==null || s.printed!=close || s.origin.equals(destination) || travel>10-(close-s.observed)) return;
        long arrives=addExact(close,travel);
        // Several independent presses can carry the same observation. Keep
        // the first available copy even when a slower route was visited first.
        for(var it=copies.iterator();it.hasNext();) {
            Copy other=it.next();
            if(!other.issue.origin.equals(s.origin) || other.issue.observed!=s.observed) continue;
            if(other.arrives<arrives || other.arrives==arrives && other.issue.printed<=s.printed) return;
            it.remove();
        }
        copies.add(new Copy(s,arrives));
        if(copies.size()>64) copies.removeFirst();
    }
    long publicDay(String origin,long observed,long day) {
        long earliest=Long.MAX_VALUE;
        for(Copy c:copies) if(c.arrives<=day && c.issue.origin.equals(origin) && c.issue.observed==observed)
            earliest=min(earliest,c.arrives);
        return earliest;
    }
    record Report(long observed,long printed,long arrived,long ore,boolean loss) {
        long estimate() { return loss?ore/2:ore; }
        String line() {
            String source=printed<0?"Courier":"The Daily Assay · printed day "+printed;
            return source+" · observed day "+observed+" · arrived day "+arrived+
                " · ore "+ore+(loss?" · expedition lost":"");
        }
    }
    static void accept(Map<String,Report> reports,String key,Report quote) {
        reports.merge(key,quote,(x,y)->x.observed>y.observed ||
            x.observed==y.observed && x.arrived<=y.arrived?x:y);
    }
    void read(long day,Map<String,Report> reports) {
        for(Copy c:copies) if(c.arrives<=day && day-c.issue.observed<=10) {
            var s=c.issue;
            accept(reports,s.origin,new Report(s.observed,s.printed,c.arrives,s.ore,s.loss));
        }
    }
    void expire(long day) {
        copies.removeIf(c->day-c.issue.observed>10);
        if(edition!=null && day-edition.observed>10) edition=null;
    }
    private static void validate(Issue s) {
        require(s!=null && s.origin!=null && !s.origin.isBlank() && s.origin.length()<=80 &&
            s.observed>=0 && s.printed>s.observed && s.printed-s.observed<=5 &&
            s.ore>0 && s.ore<=1_000_000 && s.desk>0,"Invalid newspaper edition");
    }
    void audit(Exchange b) {
        if(edition!=null) {
            validate(edition);
            var f=b.firms.get(edition.desk);
            require(edition.printed<=b.day && f!=null && f.fees>=1 && f.wages>0 && f.shift!=null &&
                (f.shift.day()>edition.printed || f.shift.day()==edition.printed && f.shift.role()==DeskStaff.Role.EDITOR),
                "Missing press");
        }
        require(copies!=null && copies.size()<=64,"Invalid newspaper archive");
        for(var c:copies) {
            require(c!=null,"Missing issue");
            validate(c.issue);
            require(c.arrives>c.issue.printed && c.arrives-c.issue.observed<=10,"Invalid newspaper arrival");
        }
    }
}
