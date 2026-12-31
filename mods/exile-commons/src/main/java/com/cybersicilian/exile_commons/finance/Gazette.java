package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** No party keys, private orders, account names, external locations or arbitrary text cross this boundary. */
final class Gazette {
    record Quote(long issued,long bid,long ask,long depth,List<long[]> tape,List<long[]> desks,List<long[]> daily,List<long[]> premiums,Long weekCash) {}
    record Filing(int id,Trade kind,long cash,long reserve,long income,long wages,long inputs,long fees,long debt,
                  long dividends,long newsDay,News news,boolean failed,Quote common,Quote preferred,List<List<Object>> terms,List<long[]> basket,long[] desk,Projects.Notice project,List<Perils.Entry> incidents,Concessions.Report counter,long[] corporate,Expeditions.Return voyage,List<BranchRecord.Entry> events,String steward,long[] plant,Associations.Charter charter,Long proceeds,Integer parent,Correspondents.Exposure advance,Long probate,MarketGround.Report ground,DeskStaff.Shift shift,long[] meeting,EstateMarket.Receipt transfer,long[] bridge,Recruitment.Receipt recruitment,ShiftReceipt batch) {}
    private static long corporate(Exchange b,Firm issuer,String asset) {
        long units=0;
        for(var e:b.owners(asset+issuer.id).entrySet()) {
            String owner=e.getKey();
            if(owner.startsWith("f") && !owner.equals(issuer.key())) units+=e.getValue();
        }
        return units;
    }
    static Quote quote(Exchange b,String a) {
        Order bid=b.best(a,true,""),ask=b.best(a,false,"");
        List<long[]> prints=b.tape.reversed().stream().filter(p->p.asset().equals(a)).limit(7)
                .map(p->new long[]{p.day(),p.price(),p.units(),p.primary()?1:0}).toList();
        List<long[]> desks=new ArrayList<>();
        for(boolean side:List.of(true,false)) for(var l:Venues.levels(b,a,side))
            desks.add(new long[]{l.venue(),side?1:0,l.price(),l.size(),l.divisor()});
        long depth=ask==null?0:b.orders.values().stream().filter(o->!o.bid() && o.asset().equals(a) &&
                o.price()==ask.price()).mapToLong(Order::units).sum();
        var week=b.history.week(b,a);
        return new Quote(b.issued(a),bid==null?0:bid.price(),ask==null?0:ask.price(),depth,prints,desks.isEmpty()?null:desks,b.history.daily(a),b.history.options(a),week==null?null:week.cash());
    }
    static String publish(Exchange b) {
        List<Filing> out=new ArrayList<>();
        var incidents=b.perils.filings(b.day);
        Map<String,List<long[]>> portfolios=new TreeMap<>();
        for(Firm f:b.firms.values()) if(f.kind==Trade.FUND || f.kind==Trade.INDEX) portfolios.put(f.key(),new ArrayList<>());
        if(!portfolios.isEmpty()) for(Firm target:b.firms.values()) {
            var common=b.owners("c"+target.id);
            var preferred=b.owners("p"+target.id);
            portfolios.forEach((fund,positions)->{
                long c=common.getOrDefault(fund,0L),p=preferred.getOrDefault(fund,0L);
                if(!fund.equals(target.key()) && c+p>0) positions.add(new long[]{target.id,c,p});
            });
        }
        for(Firm f:b.firms.values()) {
            List<List<Object>> terms=new ArrayList<>();
            int bridge=0;
            for(var d:b.deals.values()) {
                if(terms.size()>=12) break;
                if(b.invited.containsKey(d.id())) continue;
                if(!(d.writer().equals(f.key()) || f.id==1 && d.writer().equals(TOWN) ||
                     !d.writer().startsWith("f") && !d.writer().equals(TOWN) && !d.live() &&
                     d.asset().matches("[cp]"+f.id))) continue;
                List<Object> term=new ArrayList<>(List.of(d.kind(),MarketGround.asset(d.asset())?"ground":d.asset(),d.units(),d.price(),d.fee(),d.end(),d.live()));
                if(d.daily() || d.prepaid()>0) term.add(d.prepaid());
                if(d.daily()) term.add(d.opened());
                if(b.resale.containsKey(d.id()) || b.basis.containsKey(d.id())) {
                    term.add(b.resale.getOrDefault(d.id(),0L));
                    term.add(b.basis.getOrDefault(d.id(),0L));
                    term.add(b.lastSale.getOrDefault(d.id(),0L));
                }
                terms.add(term);
                if(Refinancing.matches(f,d)) bridge=d.id();
            }
            Firm parent=CorporateControl.parent(b,f);
            out.add(new Filing(f.id,f.kind,b.cash(f.key()),f.reserve,f.income,f.wages,f.inputs,f.fees,
                    Contracts.due(b,f.key()),f.paid,f.newsDay,f.news,f.failed,quote(b,"c"+f.id),quote(b,"p"+f.id),terms,portfolios.get(f.key()),
                    Banking.registrar(f)?new long[]{f.missed,Banking.cushion(f),Banking.liquid(b,f),Venues.divisor(f),f.commissions,f.postage}:null,f.id==1?b.projects.last:null,
                    f.id==1&&!incidents.isEmpty()?incidents:null,b.shops.report(f.id),new long[]{corporate(b,f,"c"),corporate(b,f,"p")},b.writs.last(f.key()),
                    f.events.isEmpty()?null:f.events,f.id==1?("Tithe".equals(f.director)?"TITHE":"VELLUM"):null,
                    Improvements.material(f.kind).isEmpty()?null:new long[]{f.scale,f.work==null?0:f.work.budget(),f.work==null?0:f.work.end()},f.association,f.proceeds>0?f.proceeds:null,
                    f.failed || parent==null?null:parent.id,b.branches.report(f.id),f.probate>0?f.probate:null,f.id==1?b.ground.report(b):null,f.shift,
                    f.failed || f.votes.isEmpty() && !f.retain?null:new long[]{Ballot.turnout(f,b.owners("c"+f.id)),f.retain?1:0},f.transfer,Refinancing.publicTerms(b,f,bridge),f.recruitment,f.batch));
        }
        return JSON.toJson(out);
    }
    /** Use the same open-left interval as a matched cash return. Only include
     * locally filed observations. Paid intelligence has its own audience. */
    static List<String> observed(Exchange b,long after) {
        List<String> lines=new ArrayList<>();
        for(var e:b.perils.filings(b.day).reversed()) {
            if(e.day()<=after) continue;
            String note=switch(e.cause()) {
                case BEAST -> "Town watch · Beast raid. Higher expedition risk through day "+(e.day()+6)+". Retain the tooth as proof of service.";
                case BASKET -> "Market board · Grain, produce and a meal cost at least 25% more together than a week ago. Smaller loans through day "+(e.day()+2)+". Tithe: Bread has outbid the smith.";
                case GRAIN, CROP -> (e.harvest()==null?"Weighhouse":e.harvest().text())+
                    (e.cause()==Perils.Cause.GRAIN?". Grain shortfall. Crews can buy ahead. Tithe suggests smaller heroes.":
                    ". Produce shortfall. Shops can hedge the cost of supper.");
                case WRECK -> "Shipwreck · convoy "+e.day()+" · "+e.lost()+" beads spent, "+e.paid()+" covered. The manifest floated. The merchandise declined.";
                case LABOUR -> "Hiring hall · "+e.lost()+(e.lost()==1?" funded shift":" funded shifts")+" unfilled. Cautious desks pause new unsecured credit to idle firms for up to three days. Vellum requests a second opinion from the other hand.";
                case FREIGHT -> "Freight receipts · "+e.lost()+" whole units short. Unsecured trader credit tightened for seven days. The policy covers the warehouse, not its ambitions.";
                case MILL -> "Survey · Mill recorded. One extra processing slot needs an extra lot, wage and toll.";
                case LEAN -> "Crop calendar · Lean season. Check the local produce book before promising meals.";
                case WAR,CONTEST,REVOLT,PARTITION -> "Title register · "+e.cause()+". Bankers suspend new treasury loans through day "+(e.day()+6)+".";
                case PLAGUE -> "Health register · Plague. Two extra beads per shift through day "+(e.day()+6)+". The council seeks a second day of food.";
                case SACK -> "Sack · "+e.lost()+" units lost. Tithe: Arson is covered. Arson with a flag is foreign policy.";
                default -> e.cause()+" · "+e.lost()+" units lost · indemnity "+e.paid();
            };
            lines.add("Day "+e.day()+" · "+note);
        }
        for(Firm f:b.firms.values()) if(f.shift!=null && f.shift.day()>after && b.day-f.shift.day()<=7)
            lines.add(f.shift.line(f.id));
        for(Firm f:b.firms.values()) if(f.recruitment!=null) {
            var r=f.recruitment;
            long day=r.wages()==0?r.posted():r.hired();
            if(day>after && b.day-day<=7) lines.add(r.news(f.id));
        }
        for(Firm f:b.firms.values()) if(f.transfer!=null && f.transfer.day()>after && b.day-f.transfer.day()<=7) {
            var r=f.transfer;
            lines.add("Day "+r.day()+" · Receiver #"+f.id+" sold "+r.kind()+" for "+r.price()+
                ". The buyer may collect "+r.promised()+". Vellum: We sold the promise. Fulfilment was never in stock.");
        }
        return lines;
    }
    static List<String> reports(Exchange b) {
        List<String> lines=observed(b,-1);
        for(Firm f:b.firms.values()) if(!f.failed && f.association!=null)
            lines.add(f.association.title+" #"+f.id+" · "+switch(f.association) {
                case ORDER -> "Treasury credit. The poor inherit the earth. The Order retains the mineral rights.";
                case GUILD -> "Private credit. A skilled hand is worth two endorsements.";
                case FAMILY -> "Commercial and treasury credit. Death is a change of management.";
                case CROWN -> "Commercial loans. His Majesty guarantees the seal. The seal guarantees nothing.";
            });
        b.dispatches.read(b.day,lines);
        if(b.projects.last!=null) lines.add(b.projects.text());
        return lines;
    }
    static List<String> page(Exchange b,String who) {
        List<String> lines=new ArrayList<>();
        lines.add("◆ "+BANK+" · "+SIGN);
        lines.add(BranchRecord.voice(b.firm(1)));
        lines.addAll(reports(b));
        b.writs.describe(b,who,lines);
        b.shops.describe(b,lines);
        var ground=b.ground.view(b,who);
        if(ground!=null) lines.add(ground.label());
        if(b.projects.mandates.containsKey(who)) lines.add("Public works · one loan up to "+b.projects.mandates.get(who)+" beads");
        lines.add("Free vault · "+b.receipt(who));
        for(Firm f:b.firms.values()) {
            String a="c"+f.id;
            Quote q=quote(b,a);
            if(who.equals(f.director)) lines.add("Director · "+f.key()+" · free assets "+b.receipt(f.key()));
            if(Banking.registrar(f)) lines.add("Filing desk "+f.id+" · 1 bead · missed payments "+f.missed+
                (Contracts.isBank(b,f.key())?" · holdback "+Banking.cushion(f)+"% · deployable "+Banking.liquid(b,f):""));
            lines.add("#"+f.id+" "+f.kind+" · "+f.news+" · "+(f.director.equals(who)?"Director · ":"")+
                "cash "+b.cash(f.key())+" / reserve "+f.reserve+" · profit "+f.earnings()+" · debt "+Contracts.due(b,f.key())+
                " · common "+q.issued+"/10 · bid "+(q.bid==0?"—":q.bid)+" / ask "+(q.ask==0?"—":q.ask)+
                " · preferred "+b.issued("p"+f.id)+"/"+b.total("p"+f.id));
        }
        for(Order o:b.orders.values()) if(o.who().equals(who) || o.who().startsWith("f") &&
                b.firms.get(Integer.parseInt(o.who().substring(1))).director.equals(who))
            lines.add("Order "+o.id()+" · "+(o.bid()?"Buy ":"Sell ")+o.units()+" "+o.asset()+" @ "+o.price());
        for(var d:b.deals.values()) {
            boolean mine=who.equals(d.writer())||who.equals(d.holder())||who.equals(b.invited.get(d.id()));
            if((d.live()||b.invited.containsKey(d.id()))&&!mine && !b.resale.containsKey(d.id()) && b.firms.values().stream().noneMatch(f->who.equals(f.director) &&
                    (d.writer().equals(f.key())||d.holder().equals(f.key())||f.key().equals(b.invited.get(d.id()))))) continue;
            lines.add("Deed "+d.id()+" · "+(d.live()?who.equals(d.writer())?"Written":who.equals(d.holder())?"Held":"Signed":"Open")+" "+d.kind()+
                " "+d.units()+" "+d.asset()+" @ "+d.price()+" · fee "+d.fee()+" · day "+d.end()+
                ((d.kind()==Contracts.Kind.SHORT||d.kind()==Contracts.Kind.FUTURE)&&d.live()?" · margin "+Contracts.margin(b,d):"")+
                (b.resale.containsKey(d.id())?" · buy for "+b.resale.get(d.id())+" · promised "+(d.face()+d.fee()):"")+
                (b.calls.containsKey(d.id())?" · cure by day "+(b.calls.get(d.id())+1):"")+
                (b.invited.containsKey(d.id())?
                    b.invited.get(d.id()).startsWith("f")?" · private to "+b.invited.get(d.id()):" · personal invitation":"")+
                (b.counters.containsKey(d.id())?" · counter "+b.counters.get(d.id()).price()+" plus "+b.counters.get(d.id()).fee():"")+
                (mine?" · custody "+b.holdings.getOrDefault(lock(d.id()),Map.of()):""));
        }
        return lines;
    }
}
