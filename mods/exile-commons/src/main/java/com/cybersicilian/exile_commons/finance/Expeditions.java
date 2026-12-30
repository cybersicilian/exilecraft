package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** The patron deposits a bounty. The officer takes the writ into a real delve.
 * Only a completed quest supplies evidence. Public notice waits for local filing. */
public final class Expeditions {
    public enum Outcome { REST, CLEAR, PRIZE, KIN, HEARING, LAPSED, ASSAY, LOST, QUARRY, PEST, RIVAL }
    static final String HUNT="hunt";
    private record Mission(String officer,String company,long end,long witnessed,Outcome proof,boolean testimony,
                           int policy,int act,long taken) {
        Mission evidence(long day,Outcome result,boolean read) {
            return new Mission(officer,company,end,day,result,read,policy,act,taken);
        }
    }
    static boolean hunt(Deal d) { return d.kind()==Kind.WRIT && HUNT.equals(d.asset()); }
    static String huntTerms(Deal d) {
        long full=d.face(),half=full/2;
        return "Patron locks "+amount(full)+" until day "+d.end()+". Venture pays "+amount(d.fee())+" to sign. Your first new Great Hunt here binds this writ. "+
            "Named hunter lands the last blow at Act IV or higher · "+amount(full)+" less "+amount(full/4)+" wages. "+
            "Lesser quarry or another killer · "+amount(half)+" less "+amount(half/4)+" wages. File here in time or lose the fee. The reeve pays separately.";
    }
    private static boolean hunted(Outcome out) {
        return out==Outcome.QUARRY || out==Outcome.PEST || out==Outcome.RIVAL;
    }
    static boolean partial(Outcome out) { return out==Outcome.PEST || out==Outcome.RIVAL || out==Outcome.CLEAR; }
    /** A public receipt carries amounts only. Only adjudication fills it.
     * The private link is void as soon as another return replaces this one. */
    record Cover(long bounty,long limit,long premium,long paid,long day) {}
    record Return(Outcome result,long day,long award,long wages,long restitution,long fee,Cover cover) {
        Return(Outcome result,long day,long award,long wages,long restitution,long fee) {
            this(result,day,award,wages,restitution,fee,null);
        }
    }
    private record Pending(int policy,long bounty) {}
    private Map<String,Pending> pending=new TreeMap<>();
    private Map<Integer,Mission> away=new TreeMap<>();
    private Map<String,Return> returns=new TreeMap<>();

    void restore() {
        away=new TreeMap<>(away);
        returns=new TreeMap<>(returns);
        pending=new TreeMap<>(pending);
    }
    void audit(Exchange b) {
        Set<String> actors=new HashSet<>(),firms=new HashSet<>();
        for(var entry:away.entrySet()) {
            var m=entry.getValue();
            var d=b.deals.get(entry.getKey());
            require(actors.add(m.officer) && firms.add(m.company) && d!=null && d.kind()==Kind.WRIT &&
                    d.holder().equals(m.company) && d.end()==m.end && m.proof!=Outcome.LAPSED &&
                    m.proof!=Outcome.HEARING && m.proof!=Outcome.ASSAY && m.proof!=Outcome.LOST &&
                    (!m.testimony || m.proof==Outcome.KIN) && m.act>=0 && (hunt(d) || m.act==0) &&
                    (m.act==0 ? m.taken==0 : m.taken>=d.opened() && m.taken<m.end) &&
                    (m.proof==null ? m.witnessed<0 : hunted(m.proof)==hunt(d) && m.witnessed>=d.opened() &&
                        m.witnessed<m.end && (!hunt(d) || m.act>0 && m.witnessed>=m.taken &&
                            (m.proof==Outcome.PEST)==(m.act<4))),"Invalid expedition writ");
        }
        require(returns.size()<=b.firms.size(),"Unexpected voyage register");
        pending.forEach((firm,claim)->{
            var policy=b.deals.get(claim.policy);
            Return report=returns.get(firm);
            require(report!=null && partial(report.result) && report.cover==null && claim.bounty/2==report.award &&
                policy!=null && policy.kind()==Kind.POLICY && policy.holder().equals(firm) &&
                Underwriting.proof(b,policy)!=null,"Invalid expedition policy link");
        });
        for(Return report:returns.values()) if(report.cover!=null) {
            Cover c=report.cover;
            long net=c.bounty-c.bounty/4-(report.award-report.wages);
            boolean included=report.result!=Outcome.PEST && c.premium*4>=c.limit;
            require(partial(report.result) && c.day>=report.day && c.day<=b.day &&
                c.limit>0 && c.limit<=1_000_000_000_000L && c.premium>0 && c.premium<=1_000_000 &&
                c.bounty>=8 && c.bounty<=1_000_000 && c.bounty/2==report.award &&
                c.paid==(included?min(net,c.limit):0),"Invalid expedition settlement");
        }
    }
    boolean busy(String firm) { return away.values().stream().anyMatch(m->m.company.equals(firm)); }
    List<Integer> held(String who) {
        return away.entrySet().stream().filter(e->e.getValue().officer.equals(who)).map(Map.Entry::getKey).toList();
    }
    public boolean carries(String who) { return away.values().stream().anyMatch(m->m.officer.equals(who)); }
    void record(String firm,Return result) {
        pending.remove(firm);
        returns.put(firm,result);
    }
    void closePolicy(Deal policy) {
        var claim=pending.get(policy.holder());
        if(claim!=null && claim.policy==policy.id()) pending.remove(policy.holder());
    }
    void settled(Exchange b,Deal policy,long paid) {
        var claim=pending.get(policy.holder());
        if(claim==null || claim.policy!=policy.id()) return;
        var r=last(policy.holder());
        var cover=new Cover(claim.bounty,policy.face(),policy.fee(),paid,b.day);
        record(policy.holder(),new Return(r.result,r.day,r.award,r.wages,r.restitution,r.fee,cover));
    }
    Return last(String firm) { return returns.get(firm); }

    void depart(Exchange b,Deal d,String who) {
        require(who.startsWith("f"),"A venture director must accept this writ");
        Firm f=b.firm(Integer.parseInt(who.substring(1)));
        require(Salvage.signed(b,who)==null,"One expedition at a time");
        if(Salvage.ore(d)) {
            require(f.kind==Trade.VENTURE && !busy(who) && Salvage.independent(b,f,d.writer()) &&
                b.free(f)>=d.fee(),"Choose a free, independent venture with cash after debt");
            return;
        }
        String officer=CorporateControl.officer(b,f);
        require(f.kind==Trade.VENTURE && officer.startsWith("p") && !officer.equals(Banking.control(b,d.writer())) &&
            !busy(who) && !carries(officer),"Choose an independent venture with an available character director");
        require(b.free(f)>=d.fee(),"Wages and creditors have first claim on the fee");
        int policy=b.deals.values().stream()
            .filter(p->p.kind()==Kind.POLICY && who.equals(p.holder()) && p.end()>b.day)
            .mapToInt(Deal::id).findFirst().orElse(0);
        away.put(d.id(),new Mission(officer,who,d.end(),-1,null,false,policy,0,0));
    }
    /** Only a card actually taken after signature at this branch can be attached.
     * The reeve stores the issuing serial with that standing hunt, never on the client. */
    public record HuntCard(int serial,int act,long award,long end) {
        public String stamp() { return "~"+serial+"."+act+"."+award+"."+end; }
        public String quote() {
            return "Writ #"+serial+" · "+(act<4?"Lesser quarry. Half pay "+award/2+".":
                "Final blow "+award+", otherwise "+award/2+".")+" File before day "+end+".";
        }
    }
    public HuntCard card(Exchange b,String officer,long day,int act) {
        if(act<1) return null;
        for(var e:away.entrySet()) {
            Mission m=e.getValue();
            var d=b.deals.get(e.getKey());
            if(officer.equals(m.officer) && m.act==0 && m.proof==null && hunt(d) && day>=d.opened() && day<m.end)
                return new HuntCard(d.id(),act,d.face(),d.end());
        }
        return null;
    }
    public int attachHunt(Exchange b,String officer,long day,int act) {
        HuntCard card=card(b,officer,day,act);
        if(card==null) return 0;
        var m=away.get(card.serial);
        away.put(card.serial,new Mission(officer,m.company,m.end,-1,null,false,m.policy,act,day));
        b.revision=incrementExact(b.revision);
        b.entry(officer,card.quote());
        return card.serial;
    }
    public boolean hunted(Exchange b,String officer,int serial,long taken,long day,boolean lastBlow) {
        Mission m=away.get(serial);
        if(m==null || !m.officer.equals(officer) || m.act==0 || m.taken!=taken || m.proof!=null ||
                day<taken || day>=m.end || !hunt(b.deals.get(serial))) return false;
        Outcome result=m.act<4?Outcome.PEST:lastBlow?Outcome.QUARRY:Outcome.RIVAL;
        away.put(serial,m.evidence(day,result,false));
        b.revision=incrementExact(b.revision);
        return true;
    }
    /** No chat-facing argument can select a location, outcome or prize. */
    public boolean witness(Exchange b,String actor,long day,boolean rest,boolean prize,boolean kin) {
        return witness(b,actor,day,rest,prize,kin,false);
    }
    public boolean witness(Exchange b,String actor,long day,boolean rest,boolean prize,boolean kin,boolean testimony) {
        for(var e:away.entrySet()) {
            Mission m=e.getValue();
            if(!m.officer.equals(actor) || m.proof!=null || hunt(b.deals.get(e.getKey())) || day>=m.end || day<b.deals.get(e.getKey()).opened()) continue;
            Outcome proof=rest?Outcome.REST:!prize?Outcome.CLEAR:kin?Outcome.KIN:Outcome.PRIZE;
            e.setValue(m.evidence(day,proof,proof==Outcome.KIN && testimony));
            b.revision=incrementExact(b.revision);
            return true;
        }
        return false;
    }
    boolean hearing(Exchange b,String actor) {
        return away.values().stream().anyMatch(m->m.officer.equals(actor) && m.testimony &&
            m.witnessed<=b.day && b.day<m.end && b.manages(actor,Integer.parseInt(m.company.substring(1))));
    }
    void file(Exchange b,String actor,int serial,boolean petition) {
        Mission m=away.get(serial);
        require(m!=null && m.officer.equals(actor) && b.day<m.end && m.proof!=null && b.day>=m.witnessed,
                "Complete the expedition and return to its issuing branch before expiry");
        Deal d=b.deals.get(serial);
        String escrow=lock(serial);
        long award=partial(m.proof)?d.face()/2:d.face();
        require(!petition || hearing(b,actor),"The returning director needs both room accounts and a family claim");
        long wage=award/4,prior=petition?award/6:m.proof==Outcome.KIN?award/3:0;
        b.pay(escrow,m.company,award);
        income(b,m.company,award);
        expense(b,d.writer(),award);
        b.pay(m.company,actor,wage);
        b.pay(m.company,TOWN,prior);
        Firm f=b.firms.get(Integer.parseInt(m.company.substring(1)));
        boolean insured=partial(m.proof) && Underwriting.shortfall(b,f,m.policy,m.witnessed,d.face(),award,m.proof);
        if(hunt(d)) {
            String receipt="Hunt writ #"+serial+" · "+m.proof+" · paid "+award+" · wages "+wage+" · returned "+(d.face()-award);
            b.entry(m.company,receipt);
            b.entry(d.writer(),receipt);
            b.entry(actor,receipt);
        }
        if(petition) {
            Firm registrar=Banking.counter(b,m.company);
            b.pay(m.company,registrar.key(),1);
            income(b,registrar.key(),1);
            expense(b,m.company,1);
            b.entry(m.company,"Salvage hearing · one bead to desk #"+registrar.id+" · family charge reduced to "+prior);
            b.entry(registrar.key(),"Court fee +1 · The clerk has found the testimony legible.");
        }
        f.wages=addExact(f.wages,wage);
        expense(b,f.key(),prior);
        if(!f.failed) f.report(News.WRIT,b.day);
        record(m.company,new Return(petition?Outcome.HEARING:m.proof,b.day,award,wage,prior,d.fee()));
        if(insured) pending.put(m.company,new Pending(m.policy,d.face()));
        away.remove(serial);
        BranchRecord.record(b,d,BranchRecord.Result.DELIVERED);
        finish(b,d);
    }
    void expire(Exchange b,Deal d) {
        if(Salvage.ore(d) && d.live()) {
            record(d.holder(),new Return(Outcome.LAPSED,b.day,0,0,0,d.fee()));
            return;
        }
        var m=away.remove(d.id());
        if(m==null) return;
        Firm f=b.firms.get(Integer.parseInt(m.company.substring(1)));
        if(!f.failed) f.report(News.LAPSED,b.day);
        record(m.company,new Return(Outcome.LAPSED,b.day,0,0,0,d.fee()));
    }
    public record Filing(int id,String title,String detail,boolean ready) {}
    Filing filing(Exchange b,String who) {
        for(var id:held(who)) {
            var mission=away.get(id);
            boolean ready=mission.proof!=null && b.day>=mission.witnessed && b.day<mission.end;
            return new Filing(id,(hunt(b.deals.get(id))?"Great Hunt":"Restless Dead")+" #"+id,
                progress(b,who,id),ready);
        }
        return null;
    }
    String progress(Exchange b,String who,int id) {
        var m=away.get(id);
        if(m==null || !m.officer.equals(who)) return "";
        if(m.proof!=null) return "Proof held · "+m.proof+" · file here before day "+m.end;
        if(!hunt(b.deals.get(id))) return "Resolve a restless dead quest before day "+m.end;
        return (m.act==0?"Take a new Great Hunt at this town's board":"Hunt attached · Act "+m.act+
            (m.act<4?" · half bounty":" · land the final blow"))+" · return before day "+m.end;
    }
    void describe(Exchange b,String who,List<String> out) {
        away.forEach((id,m)->{
            if(m.officer.equals(who)) out.add("Writ "+id+" · "+progress(b,who,id));
        });
        returns.forEach((company,r)->out.add(company+" · "+r.result+" · award "+r.award+" less "+
                r.wages+" wages, "+r.restitution+" restitution and "+r.fee+" fee"+(r.result==Outcome.HEARING?" plus one court bead":"")+
                (r.cover==null?"":" · cover "+r.cover.paid+" less "+r.cover.premium+" premium, day "+r.cover.day)));
    }
    /** A frightened community may commission a job out of a real surplus. */
    void commission(Exchange b,int population) {
        if(population==0 || b.deals.size()>220 || b.danger<40 || b.firms.values().stream().noneMatch(f->!f.failed&&f.kind==Trade.VENTURE)
                || b.deals.values().stream().anyMatch(d->d.kind()==Kind.WRIT && d.writer().equals(TOWN))) return;
        long budget=(b.cash(TOWN)-due(b,TOWN)-2L*population)/5;
        if(budget>=8) {
            boolean raid=b.perils.active(b.day,Perils.Cause.BEAST);
            offer(b,TOWN,Kind.WRIT,raid?HUNT:CASH,1,min(40,budget),1,14);
        }
    }
}
