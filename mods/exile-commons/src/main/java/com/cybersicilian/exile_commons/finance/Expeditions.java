package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** The patron deposits a bounty. The officer takes the writ into a real delve.
 * Only a completed quest supplies evidence. Public notice waits for local filing. */
public final class Expeditions {
    public enum Outcome { REST, CLEAR, PRIZE, KIN, HEARING, LAPSED, ASSAY, LOST }
    private record Mission(String officer,String company,long end,long witnessed,Outcome proof,boolean testimony,int policy) {}
    record Return(Outcome result,long day,long award,long wages,long restitution,long fee) {}
    private Map<Integer,Mission> away=new TreeMap<>();
    private Map<String,Return> returns=new TreeMap<>();

    void restore() {
        away=new TreeMap<>(away);
        returns=new TreeMap<>(returns);
    }
    void audit(Exchange b) {
        Set<String> actors=new HashSet<>(),firms=new HashSet<>();
        for(var entry:away.entrySet()) {
            var m=entry.getValue();
            var d=b.deals.get(entry.getKey());
            require(actors.add(m.officer) && firms.add(m.company) && d!=null && d.kind()==Kind.WRIT &&
                    d.holder().equals(m.company) && d.end()==m.end && m.proof!=Outcome.LAPSED &&
                    m.proof!=Outcome.HEARING && (!m.testimony || m.proof==Outcome.KIN),"Invalid expedition writ");
        }
        require(returns.size()<=b.firms.size(),"Unexpected voyage register");
    }
    boolean busy(String firm) { return away.values().stream().anyMatch(m->m.company.equals(firm)); }
    List<Integer> held(String who) {
        return away.entrySet().stream().filter(e->e.getValue().officer.equals(who)).map(Map.Entry::getKey).toList();
    }
    public boolean carries(String who) { return away.values().stream().anyMatch(m->m.officer.equals(who)); }
    void record(String firm,Return result) { returns.put(firm,result); }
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
        away.put(d.id(),new Mission(officer,who,d.end(),-1,null,false,policy));
    }
    /** No chat-facing argument can select a location, outcome or prize. */
    public boolean witness(Exchange b,String actor,long day,boolean rest,boolean prize,boolean kin) {
        return witness(b,actor,day,rest,prize,kin,false);
    }
    public boolean witness(Exchange b,String actor,long day,boolean rest,boolean prize,boolean kin,boolean testimony) {
        for(var e:away.entrySet()) {
            Mission m=e.getValue();
            if(!m.officer.equals(actor) || m.proof!=null || day>=m.end || day<b.deals.get(e.getKey()).opened()) continue;
            Outcome proof=rest?Outcome.REST:!prize?Outcome.CLEAR:kin?Outcome.KIN:Outcome.PRIZE;
            e.setValue(new Mission(actor,m.company,m.end,day,proof,proof==Outcome.KIN && testimony,m.policy));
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
                "Bring proof from the restless dead before the writ expires");
        Deal d=b.deals.get(serial);
        String escrow=lock(serial);
        long award=m.proof==Outcome.CLEAR?d.face()/2:d.face();
        require(!petition || hearing(b,actor),"The returning director needs both room accounts and a family claim");
        long wage=award/4,prior=petition?award/6:m.proof==Outcome.KIN?award/3:0;
        b.pay(escrow,m.company,award);
        income(b,m.company,award);
        expense(b,d.writer(),award);
        b.pay(m.company,actor,wage);
        b.pay(m.company,TOWN,prior);
        Firm f=b.firms.get(Integer.parseInt(m.company.substring(1)));
        if(m.proof==Outcome.CLEAR) Underwriting.shortfall(b,f,m.policy,m.witnessed,d.face(),award);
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
        returns.put(m.company,new Return(petition?Outcome.HEARING:m.proof,b.day,award,wage,prior,d.fee()));
        away.remove(serial);
        BranchRecord.record(b,d,BranchRecord.Result.DELIVERED);
        finish(b,d);
    }
    void expire(Exchange b,Deal d) {
        if(Salvage.ore(d) && d.live()) {
            returns.put(d.holder(),new Return(Outcome.LAPSED,b.day,0,0,0,d.fee()));
            return;
        }
        var m=away.remove(d.id());
        if(m==null) return;
        Firm f=b.firms.get(Integer.parseInt(m.company.substring(1)));
        if(!f.failed) f.report(News.LAPSED,b.day);
        returns.put(m.company,new Return(Outcome.LAPSED,b.day,0,0,0,d.fee()));
    }
    void describe(String who,List<String> out) {
        away.forEach((id,m)->{
            if(m.officer.equals(who)) out.add("Writ "+id+" · "+(m.proof==null?"Resolve a restless dead quest":
                    "Proof held · "+m.proof+" · /finance file "+id)+" before day "+m.end);
        });
        returns.forEach((company,r)->out.add(company+" · "+r.result+" · award "+r.award+" less "+
                r.wages+" wages, "+r.restitution+" restitution and "+r.fee+" fee"+(r.result==Outcome.HEARING?" plus one court bead":"")));
    }
    /** A frightened community may commission a job out of a real surplus. */
    void commission(Exchange b,int population) {
        if(population==0 || b.deals.size()>220 || b.danger<40 || b.firms.values().stream().noneMatch(f->!f.failed&&f.kind==Trade.VENTURE)
                || b.deals.values().stream().anyMatch(d->d.kind()==Kind.WRIT && d.writer().equals(TOWN))) return;
        long budget=(b.cash(TOWN)-due(b,TOWN)-2L*population)/5;
        if(budget>=8) offer(b,TOWN,Kind.WRIT,CASH,1,min(40,budget),1,14);
    }
}
