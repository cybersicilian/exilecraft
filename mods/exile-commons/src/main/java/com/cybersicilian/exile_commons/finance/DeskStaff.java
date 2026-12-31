package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

/** One paid assignment per institution per day. The private book keeps the
 * worker and signing officer. A filing describes only the work actually done. */
public final class DeskStaff {
    private DeskStaff() {}
    public enum Role {
        BANKER("Banker","Fund a further screened debt request. Interest must exceed wages. The borrower can default.",
            "A second application cleared. The first applicant has yet to clear the stairs."),
        UNDERWRITER("Underwriter","Buy new shares to fund a local shift. Sales may fail and the shares can become worthless.",
            "Subscribed to a shift. The prospectus guarantees a place in the queue for bad news."),
        BROKER("Broker","Buy one share and resell it to a higher bid at another desk. Both orders must cover wages and commission.",
            "Two desks disagreed. A third party has invoiced them for the difference."),
        ANALYST("Analyst","Buy one existing share below a conservative estimate from recent work and reported earnings. The stake can lose its entire value.",
            "One share acquired after scrutiny. Scrutiny confers no immunity to dragons."),
        EDITOR("Editor","Print a verified ore dispatch for the next road. One bead for the licence plus wages. Two roads required. No sales or returns promised.",
            "The Daily Assay went to press. The price of ink has been withheld for fear of a run.");
        final String title,terms,notice;
        Role(String title,String terms,String notice) { this.title=title; this.terms=terms; this.notice=notice; }
        String review(long cost,long through) {
            return title+" · up to "+amount(cost)+" including wages. One assignment through day "+through+
                ". No money held or paid until filled. "+terms;
        }
    }
    /** A conversation starts at the employing counter for one day. It cannot
     * reveal a customer, price, pending request or private portfolio. */
    public record Greeting(int office,String title,String words) {}
    public static Greeting greeting(Exchange b,UUID resident) {
        if(resident==null) return null;
        for(Firm f:b.firms.values()) if(!f.failed && f.shift!=null && f.shift.day==b.day && ("n"+resident).equals(f.clerk)) {
            Role role=f.shift.role;
            String line=switch(role) {
                case BANKER -> "Read the due date under My Deeds. Our ghosts count funerals as banking days.";
                case UNDERWRITER -> "I paid for a shift today. The prospectus promised me the first copy of the bad news.";
                case BROKER -> "Read both desks’ fees before you cross the square. The difference was my lunch.";
                case EDITOR -> "I print the assays. Vellum asked for tomorrow’s. I asked for tomorrow’s wages.";
                case ANALYST -> "A price is what someone paid. Turn to Returns before you call it a bargain.";
            };
            return new Greeting(f.id,role.title,line);
        }
        return null;
    }
    record Instruction(Role role,long limit,long through,String officer) {}
    /** Safe for a managing director's statement. */
    public record Pending(Role role,long limit,long through) {
        public String label() { return role.title+" · ≤ "+limit+" · to day "+through; }
        public String terms() { return role.review(limit,through); }
    }
    record Shift(Role role,long day) {
        String line(int charter) { return "Day "+day+" · "+role.title+" · #"+charter+" · "+role.notice; }
    }
    static List<Role> roles(Firm f) {
        if(f.association!=null) return List.of(Role.BANKER);
        return switch(f.kind) {
            case HOARD,BANK -> List.of(Role.BANKER,Role.UNDERWRITER,Role.BROKER,Role.ANALYST,Role.EDITOR);
            case COOP -> List.of(Role.BANKER);
            case BROKER -> List.of(Role.BROKER,Role.UNDERWRITER,Role.ANALYST,Role.EDITOR);
            case EXCHANGE -> List.of(Role.BROKER,Role.EDITOR);
            case FUND -> List.of(Role.ANALYST,Role.UNDERWRITER);
            default -> List.of();
        };
    }
    static void mandate(Exchange b,Firm f,Role role,long limit) {
        if(role==null) {
            require(f.staff!=null,"No assignment to withdraw");
            f.staff=null;
            b.entry(f.key(),"Hiring request withdrawn. No charge.");
            return;
        }
        require(f.staff==null && roles(f).contains(role),"Choose a free desk qualified for this assignment");
        require(limit>=2 && limit<=1_000_000,"Allow a wage and at least one bead for the assignment");
        f.staff=new Instruction(role,limit,addExact(b.day,7),CorporateControl.officer(b,f));
        b.entry(f.key(),pending(f).terms());
    }
    static Pending pending(Firm f) {
        Instruction i=f.staff;
        return i==null?null:new Pending(i.role,i.limit,i.through);
    }
    static void expire(Exchange b,Firm f) {
        Instruction i=f.staff;
        if(i!=null && (f.failed || i.through<b.day || !i.officer.equals(CorporateControl.officer(b,f)))) {
            f.staff=null;
            b.entry(f.key(),"Hiring request lapsed. No charge.");
        }
    }
    static void audit(Exchange b,Firm f) {
        Instruction i=f.staff;
        if(i!=null) require(!f.failed && i.role!=null && roles(f).contains(i.role) && i.through>=b.day &&
            i.through-b.day<=7 && i.limit>=2 && i.limit<=1_000_000 && i.officer.equals(CorporateControl.officer(b,f)),
            "Invalid hiring request");
        if(f.shift!=null) require(f.shift.role!=null && roles(f).contains(f.shift.role) && f.shift.day>=0 &&
            f.shift.day<=b.day && f.wages>0 && f.clerk!=null && f.clerk.startsWith("n"),"Invalid desk payroll");
    }

    private static int experience(Firm f,Resident p) {
        int training=switch(p.trade()) {
            case "merchant","trader","scribe","steward" -> 4;
            case "","labourer","laborer" -> 1;
            default -> 0;
        };
        return training+(p.id().equals(f.clerk)?3:0)+(p.regard()>0?1:0);
    }
    private static Resident available(Exchange b,MarketDay market,Firm desk,List<Resident> hands) {
        String officer=CorporateControl.officer(b,desk);
        return hands.stream().filter(p->p.fed() && !market.onDuty.contains(p.id()) && p.mood()>=45 &&
                p.regard()>=-10 && !p.id().equals(officer) && p.id().startsWith("n"))
            .max(Comparator.comparingInt((Resident p)->experience(desk,p)).thenComparingLong(p->-market.wage(desk,p)))
            .orElse(null);
    }

    /** Allocate after existing town jobs, construction and the ordinary lending
     * round. Each match removes the worker before the next employer can bid. */
    static void hire(Exchange b,MarketDay market,Conditions c,List<Resident> hands) {
        if(!market.local || c.shut() || market.shortage || b.orders.size()>=480 || b.deals.size()>=230) return;
        var desks=b.firms.values().stream().filter(f->!f.failed && f.missed==0 && !roles(f).isEmpty() &&
            (f.staff!=null || f.id==1 || CorporateControl.resident(b,f)) &&
            (f.shift==null || f.shift.day<b.day) && b.estates.due(f.id)==0)
            .sorted(Comparator.comparingLong((Firm f)->f.shift==null?-1:f.shift.day).thenComparingInt(f->f.id))
            .toList();
        for(Firm desk:desks) {
            if(hands.isEmpty()) return;
            long available=min(b.free(desk),Banking.headroom(b,desk));
            // Private instructions are a ceiling. Resident officers put at
            // most one quarter of uncommitted capital at risk per assignment.
            long limit=min(available,desk.staff==null?available/4:desk.staff.limit);
            if(limit<2) continue;
            Resident clerk=available(b,market,desk,hands);
            if(clerk==null) continue;
            long wage=market.wage(desk,clerk);
            if(wage>=limit) continue;
            var roles=desk.staff==null?roles(desk):List.of(desk.staff.role);
            for(Role role:roles) {
                // A cautious clerk declines speculation on an expedition with
                // poor odds. A sure spread and a screened loan use other tests.
                var work=new Placements(b,market,c,desk,clerk,wage,limit-wage);
                if(!work.fill(role,hands)) continue;
                b.payShift(desk.key(),clerk.id(),wage);
                desk.wages=addExact(desk.wages,wage);
                desk.staff=null;
                desk.shift=new Shift(role,b.day);
                desk.clerk=clerk.id();
                hands.remove(clerk);
                b.entry(desk.key(),role.title+" · paid "+wage+" wages. "+role.notice);
                break;
            }
        }
    }
}
