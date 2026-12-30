package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** A single character's branch statement. Never send the clearing book to a client. */
public final class TradingDesk {
    private TradingDesk() {}
    public static final int WIRE_LIMIT=230_000;
    private static final BoundedJson WIRE=new BoundedJson(WIRE_LIMIT,2*1024*1024);
    public record Level(long price,long size,int venue,int divisor) {}
    public record Tick(long day,long price,long size) {}
    public record Week(long start,long end,long cash) {
        public String change() { return String.format(Locale.ROOT,"%+.1f%%",100.0*(end-start+cash)/start); }
        public String details() {
            return "Seven-day return "+change()+" · "+amount(start)+" → "+amount(end)+" plus "+amount(cash)+
                " in cash dividends per share after the first day. Before fees. Uses closes on both dates. Your own fills can differ.";
        }
    }
    public record Stock(String asset,String name,Trade kind,long issued,long owned,long free,long paid,long earnings,
                        boolean director,boolean closed,int scale,long work,List<Level> bids,List<Level> asks,List<Tick> tape,Week week,Ballot.Notice board,ShiftReceipt batch) {}
    public record Resting(int id,String asset,boolean bid,long units,long limit,long day,int venue) {}
    public record Claim(int id,String asset,String kind,long units,long strike,long premium,long end,
                        String issuer,int writerFirm,boolean writer,boolean holder,boolean live,long ask,long collateral,long margin,long deadline,boolean directed,long counter,long counterFee,String evidence,long prepaid,boolean receiver) {
        public boolean option() { return kind.equals("CALL") || kind.equals("PUT"); }
        public OptionPayoff payoff() {
            if(!option()) throw new IllegalStateException("Choose a call or put");
            return new OptionPayoff(kind.equals("CALL"),writer,units,strike,premium);
        }
        public String action() {
            if(kind.equals("CALAMITY") && !writer) return "";
            if(!live && counter>0) return writer?"Agree":"Retract";
            if(!live) return writer?"Close":option()?"Buy":"Take";
            if(!holder && !writer) return "Purchase";
            if(writer) return "";
            if(kind.equals("POLICY") && !evidence.isEmpty()) return "Claim";
            if(option() || kind.equals("CONVERTIBLE")) return "Exercise";
            if(margin>0) return "Margin";
            return kind.equals("SHORT")?"Return":"";
        }
        public String instruction() {
            return switch(action()) {
                case "Buy","Take" -> "take "+id;
                case "Margin" -> "margin "+id+" "+min(1_000_000,margin);
                case "" -> "";
                default -> action().toLowerCase(Locale.ROOT)+" "+id;
            };
        }
        public boolean debt() { return Contracts.Kind.valueOf(kind).debt(); }
        public String yield(long cost) {
            if(!debt() || cost<=0) return "";
            long due=units*strike+premium-prepaid;
            return String.format(Locale.ROOT,"%+.2f%% for the term if paid",100.0*(due-cost)/cost);
        }
        private String security() {
            String lot=units+" "+asset;
            String custody=collateral>0?" · "+amount(collateral)+" in escrow":"";
            return switch(Contracts.Kind.valueOf(kind)) {
                case LOAN,MORTGAGE,CONVERTIBLE -> " · pledged "+lot;
                case SHORT -> live?custody+" · return "+lot:" · held "+lot;
                case FUTURE,FORWARD -> " · held "+lot+custody;
                default -> custody;
            };
        }
        public String terms() {
            String terms=kind+" · "+units+(asset.equals(CASH)?"":" "+asset)+" @ "+amount(strike)+" · day "+end;
            if(kind.equals("CALAMITY")) terms=(asset.equals("cargo")?"Sea Cargo · cash invoices":"Town Stores · units lost")+" up to "+amount(strike)+" · day "+end;
            if(kind.equals("WRIT") && asset.equals("ore")) terms="Ore Writ · 3 fresh ore · bounty "+amount(strike)+" · day "+end;
            if(kind.equals("WRIT") && asset.equals("hunt")) terms="Great Hunt · bounty "+amount(strike)+" · day "+end;
            if(prepaid>0) terms+=" · principal paid "+amount(prepaid)+" · still due "+amount(units*strike+premium-prepaid);
            if(!evidence.isEmpty()) terms+=" · "+evidence;
            if(counter>0) terms+=" · counter "+amount(counter)+" each plus "+amount(counterFee);
            if(!option()) {
                if(debt()) {
                    if(prepaid==0) terms+=" · "+amount(units*strike+premium)+" due";
                    terms+=" · interest "+amount(premium);
                    if(ask>0) terms+=" · listed for "+amount(ask)+" · "+this.yield(ask);
                    else if(!live) terms+=" · "+this.yield(units*strike);
                } else terms+=" · fee "+amount(premium);
                return terms+" · "+issuer+security()+
                    (margin==0?"":" · add "+amount(margin)+(deadline<0?"":" before day "+deadline));
            }
            long face=multiplyExact(units,strike);
            boolean call=kind.equals("CALL");
            String cover=call?units+" shares":amount(face);
            String risk=writer?(call?"Delivery caps upside. Shares can fall to zero.":"Net loss up to "+amount(Math.max(0,face-premium))+" if assigned.") :
                "Premium at risk. Exercise "+(call?"costs "+amount(face)+".":"requires "+units+" shares.");
            return terms+" · premium "+amount(premium)+" total · writer locks "+cover+". "+risk+
                " Buyer net if exercised at value V = "+(call?"V − ":"")+amount(face)+(call?"":" − V")+" − "+amount(premium)+
                " (V is the whole lot).";
        }
    }
    /** Settled flows since record keeping began. Custody movements are never profits. */
    public record Flows(long purchases,long sales,long dividends,long premiums) {
        static final Flows EMPTY=new Flows(0,0,0,0);
        Flows plus(Flows other) {
            return new Flows(addExact(purchases,other.purchases),addExact(sales,other.sales),
                addExact(dividends,other.dividends),addExact(premiums,other.premiums));
        }
    }
    public record ShopRight(String counter,int percent,long ready,long accrued) {
        public String label() { return percent+"% · "+amount(ready)+" ready · "+counter; }
        public String details() {
            return counter+" · "+percent+"% of gross sales. "+amount(ready)+" available. "+
                accrued+" hundredths still awaiting payment.\nWith Investor, crouch and use an empty hand at the keeper. "+
                "A move carries the account. Death ends future payments. No voting or resale.";
        }
    }
    public record Visit(DeskStaff.Greeting speaker,List<ShopRight> rights,long purchase,Expeditions.Filing filing) {
        public Visit(DeskStaff.Greeting speaker,List<ShopRight> rights,long purchase) {
            this(speaker,rights,purchase,null);
        }
        public static final Visit NONE=new Visit(null,List.of(),0);
        public Visit { rights=List.copyOf(rights); }
        public int initial(List<Stock> stocks) {
            if(speaker!=null) for(int i=0;i<stocks.size();i++)
                if(stocks.get(i).asset.equals("c"+speaker.office())) return i;
            return 0;
        }
    }
    public record Statement(String town,long day,long ledger,long vault,Flows flows,List<Stock> stocks,
                            List<Resting> orders,List<Claim> claims,int account,List<Integer> accounts,List<String> counters,
                            Map<String,Long> quotes,Map<String,Long> stores,List<String> history,List<Integer> writs,boolean hearing,
                            long subscription,List<Integer> registrars,List<String> heirs,String voice,List<String> recoveries,List<String> reports,int receiving,List<Performance.Return> returns,List<ReceiverSales.Lot> lots,boolean officer,boolean house,int trustee,List<Integer> trustees,String notice,
                            List<String> weekReports,MarketGround.View ground,DeskStaff.Pending assignment,List<DeskStaff.Role> roles,Visit visit,Refinancing.Need gap,Recruitment.Terms posting) {
        public Stock common(Stock selected) {
            String key="c"+selected.asset().substring(1);
            return stocks.stream().filter(s->s.asset().equals(key)).findFirst().orElseThrow();
        }
        public Stock preferred(Stock selected) {
            String key="p"+selected.asset().substring(1);
            return stocks.stream().filter(s->s.asset().equals(key)).findFirst().orElse(null);
        }
        public String weekDetails(Stock stock) {
            require(stock.week()!=null,"Both closing prices are required");
            String observations=weekReports==null || weekReports.isEmpty()?"No local reports filed.":String.join("\n",weekReports);
            return stock.name()+" · "+stock.asset()+" · days "+(day-7)+"–"+day+"\n"+stock.week().details()+
                "\n\nLocal reports during the interval · price effects unknown\n"+observations;
        }
        public boolean readOnly() { return notice!=null && !notice.isEmpty(); }
        public boolean equityOnly() { return house && account==0; }
        public String encode() { return WIRE.encode(JSON.toJson(this)); }
    }
    public static Statement read(String json) { return JSON.fromJson(WIRE.decode(json),Statement.class); }
    static void flow(Exchange b,String who,long cost,long sale,long dividend,long premium) {
        if(HouseBooks.records(who)) b.flows.merge(who,new Flows(cost,sale,dividend,premium),Flows::plus);
    }
    static void stock(Exchange b,String asset,String buyer,String seller,long units,long value) {
        b.performance.exchange(b,asset,buyer,seller,units,value,0);
        if(!buyer.equals("f"+asset.substring(1))) flow(b,buyer,value,0,0,0);
        if(!seller.equals("f"+asset.substring(1))) flow(b,seller,0,value,0,0);
    }
    private static Claim claim(Exchange b,Contracts.Deal d,String who) {
        boolean writer=d.writer().equals(who);
        boolean liable=d.live() && !writer && (d.kind()==Contracts.Kind.SHORT || d.kind()==Contracts.Kind.FUTURE);
        String proof=d.daily()?d.schedule(b.day):Underwriting.notice(b,d);
        if(b.resale.containsKey(d.id()) && EstateMarket.seller(b,d)!=null)
            proof="Receiver sale · Your claim depends on the issuer. No recourse to the estate.";
        var bank=Refinancing.issuer(b,d);
        if(bank!=null) proof+=(proof.isEmpty()?"":" ")+"Bridge bond · Payment depends on day "+
            bank.bill.need().collection()+" collections. No lien. A closed road can delay recovery.";
        if(MarketGround.asset(d.asset())) proof+=
            " Ground mortgage · "+b.ground.view(b,who).terms()+" Until default the borrower keeps rent. A short payment transfers the remaining lease.";
        return new Claim(d.id(),d.asset(),d.kind().name(),d.units(),d.price(),d.fee(),d.end(),
            d.writer().equals(TOWN)?"Town":d.writer().startsWith("f")?"Charter "+d.writer().substring(1):"Private",
            d.writer().startsWith("f")?Integer.parseInt(d.writer().substring(1)):0,
            writer,d.holder().equals(who),d.live(),b.resale.getOrDefault(d.id(),0L),
            b.cash(lock(d.id())),liable?Contracts.margin(b,d):0,
            liable && b.calls.containsKey(d.id())?b.calls.get(d.id())+1:-1,b.invited.containsKey(d.id()),
            b.counters.containsKey(d.id())?b.counters.get(d.id()).price():0,
            b.counters.containsKey(d.id())?b.counters.get(d.id()).fee():0,proof,d.prepaid(),b.resale.containsKey(d.id()) && EstateMarket.seller(b,d)!=null);
    }
    public static Statement view(Exchange b,String principal,int account,String town,long ledger,List<String> heirs) {
        return view(b,principal,account,town,ledger,heirs,0);
    }
    public static Statement view(Exchange b,String principal,int account,String town,long ledger,List<String> heirs,int receiving) {
        return view(b,principal,account,town,ledger,heirs,receiving,false);
    }
    public static Statement view(Exchange b,String principal,int account,String town,long ledger,List<String> heirs,int receiving,boolean officer) {
        return view(b,principal,account,town,ledger,heirs,receiving,officer,"");
    }
    public static Statement view(Exchange b,String principal,int account,String town,long ledger,List<String> heirs,
                                 int receiving,boolean officer,String notice) {
        return view(b,principal,account,town,ledger,heirs,receiving,officer,notice,Visit.NONE);
    }
    public static Statement view(Exchange b,String principal,int account,String town,long ledger,List<String> heirs,
                                 int receiving,boolean officer,String notice,Visit visit) {
        boolean house=HouseBooks.house(principal);
        require(!house || officer,"House office required");
        require(account==0 || b.manages(principal,account),"Director only");
        String who=account==0?principal:"f"+account;
        var accounts=new ArrayList<Integer>();
        accounts.add(0);
        for(int id:b.firms.keySet()) if(b.manages(principal,id)) accounts.add(id);
        var stocks=new ArrayList<Stock>();
        for(var f:b.firms.values()) for(String prefix:List.of("c","p")) {
            if(f.id==1 && prefix.equals("p")) continue;
            String asset=prefix+f.id;
            var owners=b.owners(asset);
            long issued=(prefix.equals("p")?4:10)-owners.getOrDefault(f.key(),0L);
            List<Tick> ticks=b.history.chart(b,asset);
            Firm parent=CorporateControl.parent(b,f);
            String name=f.id==1?BANK:(f.association==null?f.kind.title:f.association.title)+" #"+f.id;
            if(parent!=null && !f.failed) name+=" · Board #"+parent.id;
            stocks.add(new Stock(asset,name,f.kind,issued,owners.getOrDefault(who,0L),
                    b.get(who,asset),f.paid,f.earnings(),account==0 && b.manages(principal,f.id),f.failed,
                    f.scale,f.work==null?0:f.work.budget(),
                    Venues.levels(b,asset,true),Venues.levels(b,asset,false),ticks,b.history.week(b,asset),
                    prefix.equals("c")?f.ballot.notice(b,f,who,owners,notice!=null && !notice.isEmpty()):null,
                    prefix.equals("c")?f.batch:null));
        }
        var orders=b.orders.values().stream().filter(o->o.who().equals(who))
                .map(o->new Resting(o.id(),o.asset(),o.bid(),o.units(),o.price(),o.day(),o.venue())).toList();
        var claims=b.deals.values().stream().filter(d->d.writer().equals(who)||d.holder().equals(who)||
            b.resale.containsKey(d.id()) || !d.live() && b.invited.getOrDefault(d.id(),who).equals(who))
            .map(d->claim(b,d,who)).sorted(Comparator.comparingLong(Claim::end).thenComparingLong(Claim::strike)
                .thenComparing(Claim::kind).thenComparingInt(Claim::id)).toList();
        var claimsOwed=b.estates.statement(who);
        if(account!=0 || house || !principal.startsWith("p")) visit=Visit.NONE;
        else visit=new Visit(visit.speaker(),visit.rights(),visit.purchase(),b.writs.filing(b,who));
        var reports=b.intelligence.reports(b,who);
        if(visit.speaker()!=null) reports.addFirst(visit.speaker().title()+" · Desk #"+
            visit.speaker().office()+" · "+visit.speaker().words());
        if(account>0) claimsOwed.addAll(b.branches.statement(account));
        return new Statement(town,max(0,b.day),ledger,b.cash(who),b.flows.getOrDefault(who,Flows.EMPTY),stocks,orders,claims,account,
            accounts,b.shops.available(b),b.quotes,b.holdings.getOrDefault(who,Map.of()),
            b.statements.getOrDefault(who,List.of()),visit.filing()!=null && visit.filing().ready()?List.of(visit.filing().id()):List.of(),
            account==0 && b.writs.hearing(b,principal),b.projects.mandates.getOrDefault(who,0L),
            b.firms.values().stream().filter(Banking::registrar).map(f->f.id).toList(),house?List.of():heirs,BranchRecord.voice(b.firm(1)),claimsOwed,reports,receiving,b.performance.statement(b,who,stocks),ReceiverSales.list(b),officer,house,b.trustees.selected(who),b.trustees.candidates(b,who),notice,
            stocks.stream().anyMatch(s->s.week()!=null)?Gazette.observed(b,b.day-7):List.of(),b.ground.view(b,who),account==0?null:DeskStaff.pending(b.firm(account)),
            account==0?List.of():DeskStaff.roles(b.firm(account)),visit,
            account==0?null:Refinancing.opportunity(b,b.firm(account)),
            account==0?null:Recruitment.pending(b,b.firm(account)));
    }

    /** A readable receipt for an already validated instruction. Never pass
     * a resolved private recipient here. The order itself stays server-side. */
    public static String summary(String order) {
        String[] a=order.trim().split(" +");
        a[0]=a[0].toLowerCase(Locale.ROOT);
        if(a[0].equals("manage")) {
            String[] part=order.trim().split(" +",3);
            return "Charter #"+part[1]+" · "+summary(part[2]);
        }
        String action=a[0].substring(0,1).toUpperCase(Locale.ROOT)+a[0].substring(1);
        return switch(a[0]) {
            case "buy","sell" -> action+" "+a[2]+" "+a[1]+" @ "+amount(number(a[3]))+
                (a.length>4 && !a[4].equals("best")?" · Desk #"+a[4]:"");
            case "stock","deliver" -> (a[0].equals("stock")?"Buy ":"Deliver ")+a[2]+" "+a[1];
            case "deposit","withdraw","relief","subscribe","rumour" -> action+" · "+amount(number(a[1]));
            case "found" -> "Found "+Trade.valueOf(a[1].toUpperCase(Locale.ROOT)).title;
            case "offer" -> Products.label(Contracts.Kind.valueOf(a[1].toUpperCase(Locale.ROOT)));
            case "assign" -> "Assign Deed #"+a[1]+" to Charter #"+a[2];
            case "margin" -> "Add "+amount(number(a[2]))+" · Deed #"+a[1];
            case "staff" -> "Hire "+DeskStaff.Role.valueOf(a[1].toUpperCase(Locale.ROOT)).title;
            case "evening" -> "Hire Evening Crew";
            case "unhire" -> "Cancel Evening Crew";
            case "unstaff" -> "Cancel Assignment";
            case "buyground" -> "Buy Ground Lease";
            case "listground" -> "List Ground Lease · "+amount(number(a[1]));
            case "unlistground" -> "Withdraw Ground Listing";
            case "sponsor" -> "Sponsor "+a[1].replace('_',' ');
            case "branch" -> "Authorize Branch Lending";
            case "bridge" -> "Issue Bridge Bond";
            case "recruit" -> "Advertise Vacancy";
            case "merge" -> "Merge Charter #"+a[2]+" Into #"+a[1];
            case "retain","expand","halt","dividend","elect" -> action+" · Charter #"+a[1];
            case "invite","forward" -> "Private Forward";
            case "receiver" -> "Buy Estate Goods";
            case "cancel" -> "Cancel Order #"+a[1];
            case "will" -> "Name Heir · "+order.trim().split(" +",2)[1];
            case "trustee" -> "Appoint Trustee #"+a[1];
            case "revoke" -> "Revoke Trustee";
            case "dispatch" -> "Sealed Dispatch";
            case "short" -> "Borrow and Sell · Deed #"+a[1];
            case "cover" -> "Buy to Cover · Deed #"+a[1];
            case "recall","unsubscribe" -> action;
            default -> action+" · Deed #"+a[1];
        };
    }

    /** Run only after successful simulation. Quote actual fills and remaining collateral from that draft. */
    public static String review(Exchange before,Exchange after,String who,String order,long ledger,long nextLedger) {
        if(order.startsWith("manage ")) {
            String[] parts=order.split(" ",3);
            require(before.manages(who,Integer.parseInt(parts[1])),"Director only");
            return "Charter #"+parts[1]+" · "+review(before,after,"f"+parts[1],parts[2],ledger,nextLedger);
        }
        String[] a=order.split(" ");
        String title=summary(order);
        String impact=(ledger==nextLedger?"":"Ledger "+amount(ledger)+" → "+amount(nextLedger)+" · ")+
            (who.startsWith("f")?"Firm Cash ":"Vault ")+amount(before.cash(who))+" → "+amount(after.cash(who));
        String note=after.warning(order);
        switch(a[0]) {
            case "sell","buy" -> {
                var rest=after.orders.get(before.next);
                long open=rest==null?0:rest.units();
                long fees=0;
                for(Firm desk:after.firms.values()) fees+=desk.commissions-before.firms.get(desk.id).commissions;
                if(before.intelligence.exposed(before,who) && before.security(a[1]).kind==Trade.VENTURE)
                    note+=" A fill before publication forfeits your six-bead deposit.";
                note+=" Seller fee on these fills "+amount(fees)+".";
                if(rest!=null) {
                    Firm desk=after.firm(rest.venue());
                    note+=" Remaining at desk #"+desk.id+". Secondary seller pays "+amount(1)+" per "+amount(Venues.divisor(desk))+" per share, rounded down.";
                }
                impact+="\nFilled "+(number(a[2])-open)+" · resting "+open+" · free "+a[1]+" "+
                    before.get(who,a[1])+" → "+after.get(who,a[1]);
            }
            case "offer","take","exercise","close","return","margin" -> {
                var d=a[0].equals("offer")?after.deals.get(before.next):before.deals.get((int)number(a[1]));
                var c=claim(a[0].equals("offer")?after:before,d,who);
                note=c.terms()+(c.option()?"":"\n"+Products.risk(c.kind())+
                    (a[0].equals("take") || a[0].equals("offer")?" "+note:""));
                if(d.kind()==Contracts.Kind.WRIT) note=c.terms()+"\n"+after.warning(order);
                if(!d.asset().equals(CASH) && d.kind()!=Contracts.Kind.CALAMITY && d.kind()!=Contracts.Kind.WRIT)
                    impact+="\nFree "+d.asset()+" "+before.get(who,d.asset())+" → "+after.get(who,d.asset());
                if(a[0].equals("offer") && !d.debt()) note+=d.kind()==Contracts.Kind.WRIT?" The fee arrives only if taken.":" Premium arrives only if taken.";
                if(c.option() && !a[0].equals("close")) note+="\n"+c.payoff().summary();
                if(d.debt() && a[0].equals("offer")) note+=" No funding until both sides sign.";
                if(a[0].equals("exercise") && d.kind()==Contracts.Kind.CREDIT) note+=" Pay charter #"+a[2]+" "+amount(d.face())+" now.";
                if(a[0].equals("exercise")) note+=" Exercise ends the deed.";
            }
            case "buyground","listground","unlistground" -> {
                var deed=after.ground.view(after,who);
                impact+="\n"+deed.label();
                if(a[0].equals("buyground")) note="Pay "+amount(number(a[1]))+". "+deed.terms();
            }
            case "file","hearing" -> {
                var d=before.deals.get((int)number(a[1]));
                var result=after.writs.last(d.holder());
                boolean tribunal=result.result()==Expeditions.Outcome.HEARING;
                long net=result.award()-result.wages()-result.restitution()-result.fee()-(tribunal?1:0);
                note="Award "+amount(result.award())+" − wages "+amount(result.wages())+" − family claim "+amount(result.restitution())+
                    " − signing fee "+amount(result.fee())+(tribunal?" − court fee "+amount(1):"")+" = "+amount(net)+" net for the venture.";
                if(Expeditions.hunt(d))
                    note=(result.result()==Expeditions.Outcome.PEST?"Under Act IV · nuisance schedule":
                        result.result()==Expeditions.Outcome.RIVAL?"Final blow uncredited":"Hunter credited")+
                        ". Refund "+amount((d.face()-result.award()))+" to patron. "+note;
                if(before.writs.hearing(before,who)) {
                    long saved=result.award()/3-result.award()/6-1;
                    note+=" A hearing saves "+amount(saved)+" after fees.";
                }
                var company=after.firms.get(Integer.parseInt(d.holder().substring(1)));
                if(Expeditions.partial(result.result()) && company.evidence!=null &&
                        company.evidence.loss()>0 && !company.evidence.equals(before.firms.get(company.id).evidence)) {
                    var policy=after.deals.get(company.evidence.policy());
                    if(policy!=null) note+=" "+Underwriting.notice(after,policy)+". Claim separately.";
                }
                note+=" Filing publishes the ruling and closes the writ.";
            }
            case "claim" -> {
                var d=before.deals.get((int)number(a[1]));
                note=Underwriting.notice(before,d)+". Filing closes this policy. Unfiled claims settle at maturity.";
            }
            case "redeem" -> {
                var d=before.deals.get((int)number(a[1]));
                note="Return "+amount(d.face())+" now. Forfeit "+amount(d.fee())+" interest. This closes the deposit.";
            }
            case "instalment" -> {
                var d=after.deals.get((int)number(a[1]));
                note="Pay "+amount(number(a[2]))+" principal now. Still due "+amount(d.balance())+" by day "+d.end()+
                     ", including "+amount(d.fee())+" fixed interest. The pledge stays locked. "+d.schedule(after.day);
            }
            case "repay" -> {
                var d=before.deals.get((int)number(a[1]));
                note="Pay "+amount(d.balance())+" now, including "+amount(d.fee())+" interest. Release "+d.units()+" "+d.asset()+" from the pledge.";
            }
            case "counter","agree","decline","retract" -> {
                int id=(int)number(a[1]);
                var d=before.deals.get(id);
                var c=(a[0].equals("counter")?after:before).counters.get(id);
                note=d.units()+" "+d.asset()+" × "+amount(c.price())+" plus "+amount(c.fee())+" fee · "+amount(c.cost(d))+
                    " total · delivery day "+d.end()+". "+note;
            }
            case "forward","invite" -> {
                var d=after.deals.get(before.next);
                note=(a[0].equals("invite")?"Private to visiting desk #":"Private to charter #")+a[1]+". Lock "+d.units()+" "+d.asset()+" now. If accepted, receive "+
                    amount(d.fee())+" on signing and "+amount(d.face())+" at delivery on day "+d.end()+".";
            }
            case "purchase" -> {
                var d=before.deals.get((int)number(a[1]));
                var c=claim(before,d,who);
                note=c.terms()+"\n"+Products.risk(c.kind())+" The seller receives the sale price. The issuer receives nothing.";
            }
            case "assign" -> {
                var d=before.deals.get((int)number(a[1]));
                note="Give the entire "+amount(d.balance())+" claim and its recovery rights to charter #"+a[2]+" for no payment.";
            }
            case "list" -> note="Accept "+amount(number(a[2]))+" on sale. The buyer keeps repayment and collateral rights.";
            case "short" -> {
                var d=after.deals.get((int)number(a[1]));
                var sale=after.shortSales.get(d.id());
                note="Borrow and sell "+d.units()+" "+d.asset()+" for "+amount(sale.gross())+" · commission "+amount(sale.commission())+
                    " · loan fee "+amount(d.fee())+" · lock "+amount(d.face())+" margin. Return shares by day "+d.end()+
                    ". A rising price can require more margin. No seller is guaranteed. Default forfeits collateral.";
            }
            case "cover" -> {
                var d=before.deals.get((int)number(a[1]));
                var plan=ShortCover.quote(before,d);
                note=plan.terms(d);
                var sale=before.shortSales.get(d.id());
                if(sale!=null && plan.units()==d.units()) note+=" Net after fees "+amount(sale.net(d,plan.cost()))+".";
                else note+=" No paired return calculated for this lot.";
            }
            case "receiver" -> {
                int id=(int)number(a[1]);
                long units=number(a[3]);
                var sale=ReceiverSales.quote(before,id,a[2]);
                impact+="\nEstate #"+id+" · "+units+" "+sale.good()+" × "+amount(sale.each())+" = "+amount(units*sale.each())+
                        ". Free units "+before.get(who,a[2])+" → "+after.get(who,a[2]);
            }
            case "stock","deliver" -> {
                note="Physical stock · "+a[1]+" "+before.get(who,a[1])+" → "+after.get(who,a[1])+". Final at this quote.";
            }
            case "expand","halt" -> {
                var f=before.firm((int)number(a[1]));
                var next=after.firm(f.id);
                impact+="\nCharter #"+f.id+" · free cash "+amount(before.free(f))+" → "+amount(after.free(next));
                if(next.work==null) note="Cancel the build. Return "+amount(f.work.budget())+" to this charter.";
                else note=Improvements.terms(next);
            }
            case "recruit" -> {
                var employer=before.firm(Integer.parseInt(who.substring(1)));
                note=Recruitment.pending(before,employer).review();
                impact+="\nOne posting. No right to displace a working resident.";
            }
            case "bridge" -> {
                var draft=after.firm(Integer.parseInt(who.substring(1))).bill;
                note=draft.need().terms()+" Unsecured. Deposits rank first. An unfunded request lapses if the gap changes.";
                impact+="\nList bridge bond #"+draft.serial()+". No new cash until a lender signs.";
            }
            case "branch" -> {
                Firm bank=before.firm(Integer.parseInt(who.substring(1)));
                long now=Math.min(number(a[1]),Banking.headroom(before,bank)/2);
                if(before.branches.owed(bank.id) || before.perils.unrest(before.day) || bank.missed>0) now=0;
                impact+="\nAvailable for this instruction today "+amount(now)+". No cash moves until matched.";
                note+=" A late remittance can leave depositors unpaid.";
            }
            case "retain" -> note="Suspend automatic dividends until a distribution is ordered.";
            case "elect" -> {
                int id=(int)number(a[1]);
                title="Director Election · Charter #"+id;
                note=Ballot.preview(before,after,id,who,a);
            }
            case "cancel" -> {
                var o=before.orders.get((int)number(a[1]));
                note="Release "+(o.bid()?amount(o.price()*o.units()):o.units()+" "+o.asset())+" from the resting order.";
            }
            case "dividend" -> {
                int id=(int)number(a[1]);
                impact+="\nTotal paid "+amount(after.firm(id).paid-before.firm(id).paid);
            }
            default -> { }
        }
        if(HouseBooks.house(who)) note+="\n"+HouseBooks.NOTICE;
        return title+"\n"+impact+"\n"+note;
    }
}
