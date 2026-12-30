package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** Voting rights follow beneficial ownership. A candidate consents by standing.
 * Only the local ticket number and platform leave the branch. No voter key,
 * individual share balance or household link crosses the statement boundary. */
public final class Ballot {
    enum Policy {
        CURRENT("Keep Policy"), RETAIN("Retain Earnings"), PAY("Resume Dividends");
        final String label;
        Policy(String label) { this.label=label; }
    }
    private record Offer(int number,Policy plan) {}
    private int last;
    private Map<String,Offer> slate=new TreeMap<>();

    void restore() { slate=new TreeMap<>(slate); }
    private static boolean stands(Exchange b,Firm f,String party) {
        if(f.failed || party.equals(f.key())) return false;
        if(!party.startsWith("f")) return true;
        Firm office=b.firms.get(Integer.parseInt(party.substring(1)));
        return office!=null && !office.failed && office.kind==Trade.CORPORATION && CorporateControl.eligible(f);
    }
    private void retire(Firm f,String who) {
        slate.remove(who);
        f.votes.values().removeIf(who::equals);
    }
    /** Run only once custody is complete. An order or covered call leaves
     * its writer on the register until the trade or exercise transfers it. */
    void reconcile(Exchange b,Firm f) {
        if(f.votes.isEmpty() && slate.isEmpty()) return;
        var owners=b.owners("c"+f.id);
        if(f.failed) { slate.clear(); f.votes.clear(); return; }
        for(String party:List.copyOf(slate.keySet())) {
            if(!owners.containsKey(party) || !stands(b,f,party) || !party.equals(f.votes.get(party))) retire(f,party);
        }
        f.votes.entrySet().removeIf(v->v.getKey().equals(f.key()) || !owners.containsKey(v.getKey()) ||
            !owners.containsKey(v.getValue()) || !stands(b,f,v.getValue()) ||
            !v.getValue().equals(f.director) && !slate.containsKey(v.getValue()) && !v.getKey().equals(v.getValue()));
        // Pre-ballot saves contain genuine self-votes, with no stated policy.
        for(var e:f.votes.entrySet()) if(e.getKey().equals(e.getValue()) && !e.getKey().equals(f.director) &&
                !slate.containsKey(e.getKey())) nominate(f,e.getKey(),Policy.CURRENT);
        var numbers=new HashSet<Integer>();
        for(var offer:slate.values())
            require(offer.number>0 && offer.number<=last && offer.plan!=null && numbers.add(offer.number),"Invalid candidate record");
    }
    private void nominate(Firm f,String party,Policy plan) {
        Offer old=slate.get(party);
        if(old!=null && old.plan==plan) return;
        // A changed promise requires every supporter to sign again.
        if(old!=null) retire(f,party);
        last=Math.incrementExact(last);
        slate.put(party,new Offer(last,plan));
    }
    private static long votes(Firm f,Map<String,Long> owners,String candidate) {
        return f.votes.entrySet().stream().filter(e->candidate.equals(e.getValue()))
            .mapToLong(e->owners.getOrDefault(e.getKey(),0L)).sum();
    }
    static long turnout(Firm f,Map<String,Long> owners) {
        return f.votes.keySet().stream().mapToLong(who->owners.getOrDefault(who,0L)).sum();
    }
    void cast(Exchange b,Firm f,String who,String candidate,Policy policy) {
        reconcile(b,f);
        var owners=b.owners("c"+f.id);
        require(!who.equals(f.key()) && owners.containsKey(who) && !f.failed,"Hold common shares to vote");
        if(candidate==null) {
            require(f.votes.remove(who)!=null,"No vote to withdraw");
            if(slate.containsKey(who)) retire(f,who);
            return;
        }
        require(owners.containsKey(candidate),"Only common holders can stand");
        require(stands(b,f,candidate),"Only a holding corporation can stand for an operating charter");
        boolean self=candidate.equals(who), incumbent=candidate.equals(f.director);
        require(self || incumbent || slate.containsKey(candidate),"The nomination has closed");
        if(!self && slate.containsKey(who)) retire(f,who);
        if(self && !incumbent) nominate(f,who,policy);
        f.votes.put(who,candidate);
        long total=10-owners.getOrDefault(f.key(),0L);
        long count=votes(f,owners,candidate);
        if(count*2<=total || incumbent) return;
        Offer mandate=slate.remove(candidate);
        CorporateControl.revoke(b,f);
        // A displaced incumbent has not consented to a new candidacy.
        f.votes.values().removeIf(f.director::equals);
        f.director=candidate;
        if(mandate!=null && mandate.plan!=Policy.CURRENT) f.retain=mandate.plan==Policy.RETAIN;
        f.report(News.ELECTION,b.day);
        b.entry(f.key(),"New director · "+count+" common votes. The chair is vacant only between signatures.");
        reconcile(b,f);
    }
    void sign(Exchange b,Firm f,String voter,String[] a) {
        require(a.length>=2 && a.length<=4,"Choose one ballot");
        String action=a.length==2?"stand":a[2];
        require(action.equals("back")?a.length==4:a.length<=3,"Review the voting terms");
        switch(action) {
            case "stand" -> cast(b,f,voter,voter,Policy.CURRENT);
            case "retain","pay" -> {
                require(!voter.equals(f.director),"Directors set policy under Contracts");
                cast(b,f,voter,voter,action.equals("pay")?Policy.PAY:Policy.RETAIN);
            }
            case "incumbent" -> cast(b,f,voter,f.director,Policy.CURRENT);
            case "abstain" -> cast(b,f,voter,null,Policy.CURRENT);
            case "back" -> {
                int number=Integer.parseInt(a[3]);
                String nominee=slate.entrySet().stream().filter(e->e.getValue().number==number).map(Map.Entry::getKey)
                    .findFirst().orElseThrow(()->new IllegalArgumentException("The nomination has closed"));
                require(!voter.equals(nominee),"Use Stand to change your policy");
                cast(b,f,voter,nominee,Policy.CURRENT);
            }
            default -> throw new IllegalArgumentException("Choose a current nominee");
        }
    }
    static String preview(Exchange before,Exchange after,int id,String who,String[] terms) {
        Firm target=after.firm(id),old=before.firm(id);
        String choice=target.votes.get(who);
        var owners=after.owners("c"+id);
        boolean withdrawn=old.ballot.slate.containsKey(who) &&
            !Objects.equals(old.ballot.slate.get(who),target.ballot.slate.get(who)) && !target.director.equals(who);
        String forfeited=withdrawn?" Your previous nomination and all its support lapse.":"";
        if(choice==null) return "Withdraw all "+owners.get(who)+" votes. The serving director stays in office."+forfeited;
        Offer offer=old.ballot.slate.get(choice);
        if(target.ballot.slate.containsKey(choice)) offer=target.ballot.slate.get(choice);
        String name=choice.equals(who)?"Your account":choice.equals(old.director)?"Incumbent":"Nominee #"+offer.number;
        Policy plan=offer==null?Policy.CURRENT:offer.plan;
        if(choice.equals(who) && !old.director.equals(who)) {
            plan=terms.length==3 && terms[2].equals("pay")?Policy.PAY:
                terms.length==3 && terms[2].equals("retain")?Policy.RETAIN:Policy.CURRENT;
        }
        String policy=". "+plan.label+" on election";
        return name+policy+" · "+votes(target,owners,choice)+" of "+after.issued("c"+id)+" common votes. "+
            (target.director.equals(old.director)?"Director unchanged.":
            "Replaces the director now. The new board can trade and borrow for this charter.")+
            (plan==Policy.PAY?" Only realised surplus after commitments can be paid.":"")+forfeited;
    }

    /** A worker prefers a solvent employer to a special distribution.
     * A co-resident spouse may support a compatible household candidacy.
     * The decision uses only the local books and the voter's own ties. */
    void resident(Exchange b,Firm f,MarketDay.Resident p,Households home,int risk) {
        String voter=p.id();
        if(f.failed || f.id==1 || voter.equals(f.director)) return;
        long profit=f.earnings()-f.paid;
        boolean employed=voter.equals(f.clerk);
        boolean sound=f.missed==0 && profit>0 && b.free(f)>=b.issued("c"+f.id);
        Policy wanted=employed || !sound || risk>=33?Policy.RETAIN:Policy.PAY;
        String spouse=home.partner(voter);
        if(spouse!=null && home.partners(voter,spouse) && slate.containsKey(spouse) && slate.get(spouse).plan==wanted) {
            cast(b,f,voter,spouse,Policy.CURRENT);
            return;
        }
        if(sound && !f.retain && !employed && p.regard()>=0 && b.owners("c"+f.id).containsKey(f.director)) {
            cast(b,f,voter,f.director,Policy.CURRENT);
            return;
        }
        if(employed || p.regard()<0 || f.missed>0 || !sound || f.retain && wanted==Policy.PAY)
            cast(b,f,voter,voter,wanted);
    }

    /** Independent institutions consider a contested seat only. They may
     * abstain. Existing player mandates and signed debts are never rewritten. */
    static void institutions(Exchange b) {
        for(Firm f:b.firms.values()) {
            if(f.failed || f.ballot.slate.isEmpty()) continue;
            f.ballot.reconcile(b,f);
            var owners=b.owners("c"+f.id);
            for(String owner:owners.keySet()) {
                if(!owner.startsWith("f") || f.key().equals(owner)) continue;
                Firm investor=b.firms.get(Integer.parseInt(owner.substring(1)));
                if(investor==null || investor.failed || investor.missed>0 ||
                        investor.id!=1 && !CorporateControl.resident(b,investor) ||
                        !EnumSet.of(Trade.BANK,Trade.COOP,Trade.HOARD,Trade.INDEX,Trade.FUND).contains(investor.kind))
                    continue;
                long common=10-owners.getOrDefault(f.key(),0L);
                long preferred=b.issued("p"+f.id);
                long surplus=Math.min(b.free(f),f.earnings()-f.paid);
                boolean distressed=f.missed>0 || LabourMarket.unstaffed(b,f) || b.perils.unrest(b.day);
                Policy wants=distressed || surplus<common+preferred?Policy.RETAIN:Policy.PAY;
                if(!distressed && f.retain==(wants==Policy.RETAIN)) continue;
                String pick=null;
                int first=Integer.MAX_VALUE;
                for(var e:f.ballot.slate.entrySet()) {
                    if(e.getValue().plan!=wants || e.getValue().number>=first ||
                            Banking.control(b,e.getKey()).equals(CorporateControl.officer(b,investor))) continue;
                    if(investor.kind==Trade.COOP && wants==Policy.RETAIN && !e.getKey().equals(f.clerk)) continue;
                    if(investor.kind==Trade.INDEX && wants==Policy.RETAIN && !distressed) continue;
                    pick=e.getKey();
                    first=e.getValue().number;
                }
                if(pick==null || pick.equals(f.votes.get(owner))) continue;
                f.ballot.cast(b,f,owner,pick,Policy.CURRENT);
                if(pick.equals(f.director)) break;
            }
        }
    }

    public record Choice(String label,String action,String order) {
        public boolean signed() { return action.startsWith("✓"); }
    }
    public record Notice(long cash,long reserve,long debt,long wages,long inputs,long fees,long corporate,long preferredCorporate,
                         long cast,boolean retain,List<Choice> choices) {}
    private static long companies(Map<String,Long> owners,Firm f) {
        long n=0;
        for(var e:owners.entrySet()) if(e.getKey().startsWith("f") && !e.getKey().equals(f.key())) n+=e.getValue();
        return n;
    }
    Notice notice(Exchange b,Firm f,String viewer,Map<String,Long> owners,boolean readOnly) {
        List<Choice> choices=new ArrayList<>();
        if(!f.failed && owners.containsKey(viewer) && !viewer.equals(f.key())) {
            String prefix="elect "+f.id;
            String support=f.votes.get(viewer);
            if(owners.containsKey(f.director) && stands(b,f,f.director))
                choices.add(new Choice("Incumbent · "+votes(f,owners,f.director)+" votes",
                    f.director.equals(support)?"✓ Backed":"Support",prefix+" incumbent"));
            var candidates=new ArrayList<>(slate.entrySet());
            candidates.sort(Comparator.comparingInt(e->e.getValue().number));
            for(var e:candidates) {
                String party=e.getKey();
                var offer=e.getValue();
                boolean mine=party.equals(viewer);
                choices.add(new Choice((mine?"Yours":"#"+offer.number)+" · "+offer.plan.label+" · "+votes(f,owners,party)+" votes",
                    mine?"Withdraw":party.equals(support)?"✓ Backed":"Support",prefix+(mine?" abstain":" back "+offer.number)));
            }
            if(!readOnly && !viewer.equals(f.director) && stands(b,f,viewer)) {
                choices.add(new Choice("Stand · Retain Earnings","Stand",prefix+" retain"));
                choices.add(new Choice("Stand · Resume Dividends","Stand",prefix+" pay"));
            }
            if(!readOnly && support!=null && !slate.containsKey(viewer))
                choices.add(new Choice("Withdraw Your Vote","Abstain",prefix+" abstain"));
        }
        return new Notice(b.cash(f.key()),f.reserve,Contracts.due(b,f.key()),f.wages,f.inputs,f.fees,
                companies(owners,f),companies(b.owners("p"+f.id),f),turnout(f,owners),f.retain,List.copyOf(choices));
    }
}
