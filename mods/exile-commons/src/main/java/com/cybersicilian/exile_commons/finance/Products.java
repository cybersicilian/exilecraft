package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.Kind;

/** One exhaustive list for drafting and explaining products. No client-supplied owner. */
public final class Products {
    private Products() {}
    public record Field(String label,List<String> choices,int initial,int max,List<String> captions,boolean tender) {
        public Field(String label,List<String> choices,int initial,int max,List<String> captions) {
            this(label,choices,initial,max,captions,false);
        }
        public Field(String label,List<String> choices,int initial,int max) {
            this(label,choices,initial,max,choices);
        }
        public String caption(int n) {
            if(!numeric()) return captions.get(n);
            if(n<=0) return "Set Limit";
            return tender?DeskMoney.amount(n):value(n);
        }
        public boolean numeric() { return max>0; }
        public String value(int n) { return numeric()?String.valueOf(n):choices.get(n); }
    }
    public record Form(String label,String hint,String verb,List<Field> fields) {
        public String instruction(int[] values) {
            StringBuilder s=new StringBuilder(verb);
            for(int i=0;i<fields.size();i++) {
                var field=fields.get(i);
                if(field.numeric() && (values[i]<=0 || values[i]>field.max()))
                    throw new IllegalArgumentException("Enter "+field.label());
                s.append(" ").append(field.value(values[i]));
            }
            return s.toString();
        }
    }
    static Field amount(String label,int value,int max) { return new Field(label,List.of(),value,max); }
    static Field amount(String label,int value) { return amount(label,value,1_000_000); }
    static Field funds(String label,int value) { return funds(label,value,1_000_000); }
    static Field funds(String label,int value,int max) { return new Field(label,List.of(),value,max,List.of(),true); }
    static Field select(String label,List<?> list) {
        return new Field(label,list.stream().map(Object::toString).toList(),0,0);
    }
    static Form form(String label,String hint,String verb,Field... fields) {
        return new Form(label,hint,verb,List.of(fields));
    }
    public static String risk(String name) { return risk(Kind.valueOf(name)); }
    static String risk(Kind kind) {
        return switch(kind) {
            case CALL -> "Lock shares until exercise or expiry. The buyer pays strike for delivery.";
            case PUT -> "Lock the full strike. The buyer must deliver shares to exercise.";
            case BOND,SOVEREIGN -> "Unsecured. The issuer owes principal plus interest. Recovery follows secured claims and deposits.";
            case SAVINGS -> "Early withdrawal forfeits interest and depends on available cash. Secured lenders rank first.";
            case CONVERTIBLE -> "Lock treasury shares. The lender can take them instead of repayment before maturity.";
            case LOAN -> "Lock shares. Miss repayment and the lender takes the pledge.";
            case MORTGAGE -> "Pledge shop or factory shares, or use Market Ground to pledge a lease. Miss repayment and the lender takes the pledge.";
            case SHORT -> "Lender locks shares. Borrower posts face and returns shares. Recall can cost all margin.";
            case POLICY -> "First loss only. A premium of at least 25% of cover includes levies, empty tombs and lost final blows. Writs cover only lost net pay. Lesser quarry excluded. Insure before departure.";
            case CALAMITY -> "Town Stores covers flood, wildfire and tornado. Sea Cargo covers cash invoices from next dawn. Only the town buys. Lock the cap for seven days.";
            case WRIT -> "Choose the job. Pay the fee on signing. A late crew forfeits the award. Great Hunts pay half for lesser quarry or another killer. Family claims take a third on heirlooms.";
            case FUTURE -> "Seller locks goods. Buyer posts a quarter plus fee. Miss margin or final payment and cover is at risk.";
            case FORWARD -> "Lock goods against full payment. Physical delivery at maturity. Buyer pays fee.";
            case CREDIT -> "Both sides pledge face. Holder can name a charter to receive payment before expiry.";
            case SWAP -> "Both post face. Local fixing less strike times units moves to the buyer, capped at face in either direction.";
        };
    }
    static String label(Kind k) {
        return switch(k) {
            case CALL -> "Write Call";
            case PUT -> "Write Put";
            case FORWARD -> "Forward";
            case FUTURE -> "Commodity Future";
            case BOND -> "Corporate Bond";
            case SOVEREIGN -> "Treasury Bond";
            case CONVERTIBLE -> "Convertible Bond";
            case MORTGAGE -> "Mortgage";
            case LOAN -> "Secured Loan";
            case SHORT -> "Lend Shares";
            case POLICY -> "Expedition Insurance";
            case SWAP -> "Commodity Swap";
            case CREDIT -> "Letter of Credit";
            case SAVINGS -> "Term Deposit";
            case CALAMITY -> "Insure Stores or Cargo";
            case WRIT -> "Expedition Writ";
        };
    }
    public static List<String> charters(Statement s) {
        return s.stocks().stream().filter(i->!i.closed() && i.asset().startsWith("c")).map(i->i.asset().substring(1)).toList();
    }
    static Form write(Statement s,Kind k,String security,boolean privateOffer) {
        var fields=new ArrayList<Field>();
        if(privateOffer) fields.add(select("Buyer #",ContractMenu.other(s,0)));
        switch(k) {
            case FUTURE,SWAP,FORWARD -> fields.add(commodity(s,k!=Kind.SWAP,""));
            case SHORT,LOAN,MORTGAGE,CALL,PUT,CONVERTIBLE -> {
                var shares=s.stocks().stream().filter(i->ContractMenu.eligible(s,i,k)).toList();
                List<String> keys=shares.stream().map(Stock::asset).toList();
                List<String> captions=shares.stream().map(i->i.asset()+" · "+i.name()+" · "+i.free()+" free").toList();
                fields.add(new Field("Security",keys,Math.max(0,keys.indexOf(security)),0,captions));
            }
            case CALAMITY -> fields.add(new Field("Cover",List.of("beads","cargo"),0,0,List.of("Town Stores","Sea Cargo")));
            case WRIT -> {
                boolean ore=s.quotes().containsKey("ore");
                fields.add(new Field("Writ",ore?List.of("beads","ore","hunt"):List.of("beads","hunt"),0,0,
                    ore?List.of("Restless Dead","Ore Delivery","Great Hunt"):List.of("Restless Dead","Great Hunt")));
            }
            default -> fields.add(select("Currency",List.of("beads")));
        }
        boolean debt=k.debt();
        fields.add(amount("Units",1,k==Kind.WRIT || k==Kind.CALAMITY?1:1_000_000));
        fields.add(funds(debt?"Principal Each":k==Kind.CALAMITY?"Claim Cap":k==Kind.WRIT?"Bounty":"Strike / Face Each",k==Kind.WRIT?12:k==Kind.CALAMITY?8:2));
        fields.add(funds(debt?"Total Interest":k==Kind.WRIT?"Signing Fee":"Total Premium",1));
        fields.add(k==Kind.CALAMITY?select("Days",List.of("7")):amount("Days",7,120));
        if(k==Kind.MORTGAGE || k==Kind.LOAN) fields.add(select("Repayment",List.of("Maturity","Daily")));
        return new Form(privateOffer?"Private Forward":label(k),risk(k),privateOffer?"forward":
            "offer "+k.name().toLowerCase(Locale.ROOT),fields);
    }
    public static Form invitation(Statement s) {
        var fields=new ArrayList<>(write(s,Kind.FORWARD,"",true).fields());
        fields.set(0,amount("Buyer Desk #",1,999));
        return new Form("Personal Forward","Use the buyer’s temporary number at this branch. Only that character can take or counter. Goods lock now.","invite",fields);
    }
    public static Form option(Statement s,Stock i,boolean call) {
        var ticket=write(s,call?Kind.CALL:Kind.PUT,i.asset(),false);
        Field field=ticket.fields().getFirst();
        if(field.choices().contains(i.asset())) return ticket;
        var fields=new ArrayList<>(ticket.fields());
        fields.set(0,select("Security",List.of()));
        return new Form(ticket.label(),ticket.hint(),ticket.verb(),fields);
    }
    /** Prices and resting orders are from the same private statement. A
     * missing quote leaves an empty limit, never a suggested one-bead sale. */
    public static Form order(Statement s,Stock i,boolean buy) {
        var base=order(s,i,buy,0);
        if(s.registrars().size()<2) return base;
        var choices=new ArrayList<String>();
        choices.add("best");
        s.registrars().forEach(id->choices.add(""+id));
        var fields=new ArrayList<>(base.fields());
        fields.add(select("Desk",choices));
        return new Form(base.label(),base.hint(),base.verb(),fields);
    }
    static Form order(Stock i,boolean buy) { return order(null,i,buy,0); }
    private static Form order(Statement s,Stock i,boolean buy,int venue) {
        var depth=buy?i.asks():i.bids();
        var best=depth.stream().filter(q->venue==0 || q.venue()==venue).findFirst().orElse(null);
        boolean own=best!=null && s!=null && s.orders().stream().anyMatch(o->
            o.bid()!=buy && o.asset().equals(i.asset()) && o.limit()==best.price() && o.venue()==best.venue());
        int price=own || best==null || best.price()>1_000_000?0:(int)best.price();
        var last=i.tape().isEmpty()?null:i.tape().getLast();
        String how=venue==0?"Best":"Desk #"+venue;
        String side=buy?"ask":"bid";
        String label=own?"Own "+side+" at "+DeskMoney.amount(best.price())+". Avoid crossing your order.":
            best==null?"No "+side+" shown. Set a limit.":
            how+" "+side+" "+DeskMoney.amount(best.price())+" × "+best.size()+".";
        if(last!=null) label+=" Last "+DeskMoney.amount(last.price())+" on d"+last.day()+(s!=null && s.day()-last.day()>2?" (stale).":".");
        return form((buy?"Buy ":"Sell ")+i.asset(),label+" Unfilled lots lock "+(buy?"beads.":"shares. Seller pays fees."),
            (buy?"buy ":"sell ")+i.asset(),amount("Shares",1),funds("Limit Each",price));
    }
    /** Ticket-local state. Changing a venue only replaces an automatic price.
     * Applying even the same number by hand makes the limit the player's. */
    public static final class Draft {
        private final Statement statement;
        private final Stock stock;
        private final Form form;
        private final boolean routed;
        private final int[] values;
        private boolean entered;
        public Draft(Statement statement,Stock stock,Form form) {
            this.statement=statement;
            this.stock=stock;
            this.form=form;
            values=form.fields().stream().mapToInt(Field::initial).toArray();
            routed=values.length==3 && (form.verb().equals("buy "+stock.asset()) || form.verb().equals("sell "+stock.asset()));
        }
        private Form quote() {
            String desk=form.fields().get(2).value(values[2]);
            return order(statement,stock,form.verb().startsWith("buy "),desk.equals("best")?0:Integer.parseInt(desk));
        }
        public String hint() { return routed?quote().hint():form.hint(); }
        /** Live ticket arithmetic only. The server quotes actual fills, escrow
         * and available funds after checking this branch and the current day. */
        public String effect() {
            String verb=form.verb();
            if(verb.startsWith("buy ") || verb.startsWith("sell ")) {
                if(values[1]<=0) return "";
                long face=(long)values[0]*values[1];
                return (verb.startsWith("buy ")?"Spend at Most ":"Gross at Limit ")+DeskMoney.amount(face);
            }
            if(verb.equals("found")) return "Pay "+DeskMoney.amount(2L*values[1]+1)+" · Charter Gets "+DeskMoney.amount(2L*values[1]);
            if(!verb.startsWith("offer ") || verb.indexOf(' ',6)>=0 || values.length<5) return "";
            Kind kind=Kind.valueOf(verb.substring(6).toUpperCase(Locale.ROOT));
            long face=(long)values[1]*values[2];
            if(kind.debt()) return "If Funded  +"+DeskMoney.amount(face)+"   →   Owe "+DeskMoney.amount(face+values[3]);
            return switch(kind) {
                case CREDIT,POLICY,PUT,SWAP,WRIT,CALAMITY -> "Lock "+DeskMoney.amount(face)+" · Fee if Taken "+DeskMoney.amount(values[3]);
                case CALL,SHORT -> "Lock "+values[1]+" Shares · Fee if Taken "+DeskMoney.amount(values[3]);
                case FUTURE,FORWARD -> "Delivery Value "+DeskMoney.amount(face)+" · Fee "+DeskMoney.amount(values[3]);
                default -> "";
            };
        }
        public int get(int index) { return values[index]; }
        public int size() { return values.length; }
        public String instruction() { return form.instruction(values); }
        public void set(int index,int value) {
            var f=form.fields().get(index);
            if(f.numeric()?value<1 || value>f.max():value<0 || value>=f.choices().size()) throw new IllegalArgumentException();
            values[index]=value;
            if(!routed) return;
            if(index==1) entered=true;
            if(index==2 && !entered) values[1]=quote().fields().get(1).initial();
        }
    }
    private static Field commodity(Statement s,boolean delivery,String chosen) {
        var goods=ContractMenu.commodities(s,delivery);
        var captions=goods.stream().map(id->id+" · "+s.stores().getOrDefault(id,0L)+" held · @"+DeskMoney.amount(s.quotes().get(id))).toList();
        return new Field("Commodity",goods,Math.max(0,goods.indexOf(chosen)),0,captions);
    }
    public static Form goods(Statement s,String verb,String chosen) {
        return form(verb.equals("stock")?"Buy Goods":"Deliver Goods","The town quotes the whole lot before signing.",
            verb,commodity(s,verb.equals("deliver"),chosen),amount("Units",1,100));
    }
    public static Form receiver(ReceiverSales.Lot lot) {
        return form("Buy From Receiver",lot.label()+". Final sale. Proceeds go to creditors.",
            "receiver "+lot.issuer()+" "+lot.good(),amount("Units",1,(int)lot.available()));
    }
    public static Optional<Form> succession(Statement s) {
        if(s.trustee()>0) return Optional.of(form("Revoke Trustee #"+s.trustee(),"Release the bead and pass orders to the heir.","revoke trustee"));
        if(s.trustees()==null || s.trustees().isEmpty()) return Optional.empty();
        return Optional.of(form("Appoint Trustee",Trustees.TERMS,"trustee",select("Bank #",s.trustees())));
    }
    public static List<Form> ground(Statement s) {
        var view=s.ground();
        if(view==null || s.equityOnly() || s.readOnly() || view.pledged()) return List.of();
        if(!view.owner()) return !view.active() || view.ask()==0?List.of():
            List.of(form(view.number()==0?"Lease Market Ground":"Buy Remaining Lease",view.terms(),"buyground "+view.ask()));
        if(view.ask()>0) return List.of(form("Withdraw Sale",view.terms(),"unlistground now"));
        if(!view.active()) return List.of();
        List<Form> forms=new ArrayList<>();
        forms.add(form("List Ground Lease",view.terms(),"listground",funds("Sale Price",4)));
        int days=(int)Math.min(120,view.end()-s.day()-1);
        if(days>=1) forms.add(form("Mortgage Ground",view.terms()+" Default transfers the remaining lease.",
            "offer mortgage "+view.asset()+" 1",funds("Principal",4),funds("Interest",1),
            amount("Days",Math.min(days,6),days),select("Repayment",days>=2?List.of("Maturity","Daily"):List.of("Maturity"))));
        return forms;
    }
    public static List<Form> staffing(Statement s) {
        if(s.readOnly() || s.account()==0) return List.of();
        if(s.assignment()!=null)
            return List.of(form("Withdraw Request",s.assignment().terms(),"unstaff now"));
        return s.roles()==null?List.of():s.roles().stream()
            .map(r->form("Hire "+r.title,r.terms+" Seven days. Cost includes wages.","staff "+r.name().toLowerCase(Locale.ROOT),
                funds("Total Limit",10))).toList();
    }
    public static List<Form> create(Statement s,String asset) {
        if(s.readOnly()) return List.of();
        var out=new ArrayList<Form>();
        if(s.account()==0) {
            out.add(form("Deposit","Move Ledger beads into this branch vault.","deposit",funds("Beads",1)));
            out.add(form("Withdraw","Return free beads to this town Ledger.","withdraw",funds("Beads",1)));
            out.add(form("Found Charter","Two shares + "+DeskMoney.amount(1)+" filing fee. The charter keeps the rest.",
                "found",select("Charter",Arrays.stream(Trade.values()).filter(t->t!=Trade.HOARD).toList()),
                funds("Price Each",2),select("Registrar #",s.registrars())));
            out.add(form("Public Works","One loan up to this amount. Seven days at 5% rounded up. Current cap "+DeskMoney.amount(s.subscription()),
                "subscribe",funds("Limit",10)));
            if(s.subscription()>0) out.add(form("Cancel Subscription","Withdraw the unfilled instruction.","unsubscribe now"));
            if(s.hearing()) out.add(form("Salvage Hearing","Court "+DeskMoney.amount(1)+" · Family receives one sixth. Review both costs before filing.",
                "hearing",select("Writ",s.writs())));
            if(!s.writs().isEmpty()) out.add(form("File Expedition Proof","Report at the issuing branch.","file",select("Writ",s.writs())));
            out.add(form("Town Relief","Permanent treasury gift.","relief",funds("Beads",1)));
        } else {
            if(s.posting()!=null) out.add(form("Advertise Vacancy",s.posting().review(),"recruit now"));
            if(s.gap()!=null) out.add(form("Bridge Bond",s.gap().terms(),"bridge now"));
            out.addAll(staffing(s));
            if(s.stocks().stream().anyMatch(i->i.asset().equals("c"+s.account()) &&
                    (i.kind()==Trade.BANK || i.kind()==Trade.COOP))) {
                out.add(form("Branch Lending","One observed public debt issue. Tied to an open trading link.","branch",funds("Maximum",5)));
                out.add(form("Recall Mandate","Cancel unused lending authority.","recall now"));
            }
            if(s.stocks().stream().anyMatch(i->i.asset().equals("c"+s.account()) && RoomHire.eligible(i.kind()))) {
                out.add(form("Hire Evening Crew","One profitable extra shift. Limit includes material, rent and wages. Seven days.","evening",funds("Cost Limit",10)));
                out.add(form("Cancel Evening Hire","Withdraw a pending request at no charge.","unhire now"));
            }
            if(!s.counters().isEmpty()) out.add(form("Sponsor Counter","Pay "+DeskMoney.amount(6)+" now for seven days of commissions.","sponsor",select("Counter",s.counters())));
        }
        out.addAll(ground(s));
        for(String v:List.of("stock","deliver")) out.add(goods(s,v,""));
        out.add(form("Sealed Dispatch",Intelligence.TERMS,"dispatch sealed"));
        Trade trade=ContractMenu.account(s);
        for(var k:Kind.values()) {
            if(!Contracts.writer(k,trade,false)) continue;
            out.add(write(s,k,asset,false));
            if(k==Kind.FORWARD) {
                out.add(write(s,k,asset,true));
                out.add(invitation(s));
            }
        }
        if(s.account()==0) {
            if(!s.heirs().isEmpty()) out.add(form("Name Heir","Transfer assets and liabilities together on retirement.","will",select("Sleeper",s.heirs())));
            succession(s).ifPresent(out::add);
            out.add(form("Publish Ore Rumour","Publication costs "+DeskMoney.amount(2)+". A false report risks a fine.","rumour",funds("Claimed Price",1)));
            var directors=s.stocks().stream().filter(i->i.director()&&i.asset().startsWith("c")&&!i.closed()).map(i->i.asset().substring(1)).toList();
            if(!directors.isEmpty()) {
                Field issuer=select("Charter #",directors);
                var producers=s.stocks().stream().filter(i->i.director() && i.asset().startsWith("c") &&
                    !i.closed() && !Improvements.material(i.kind()).isEmpty()).toList();
                var ready=producers.stream().filter(i->i.work()==0 && i.scale()<10).map(i->i.asset().substring(1)).toList();
                var pending=producers.stream().filter(i->i.work()>0).map(i->i.asset().substring(1)).toList();
                if(!ready.isEmpty()) out.add(form("Expand","Reserve one local material, four wages and one permit. Review the cap before signing.",
                    "expand",select("Charter #",ready)));
                if(!pending.isEmpty()) out.add(form("Cancel Expansion","Return unused capital to the charter.","halt",select("Charter #",pending)));
                out.add(form("Retain Earnings","Suspend automatic dividends.","retain",issuer));
                out.add(form("Merge","A corporate parent needs every outside share.","merge",issuer,select("Target #",charters(s))));
            }
        }
        if(s.equityOnly()) out.removeIf(f->!Set.of("deposit","withdraw","found","expand","halt","retain","merge").contains(f.verb()));
        if(s.house()) out.removeIf(f->f.verb().equals("invite"));
        return out;
    }
    public static List<Form> actions(Statement s,Claim d) {
        if(s.readOnly() || s.equityOnly() || ContractMenu.need(s,d)!=null) return List.of();
        List<Form> out=new ArrayList<>();
        String terms=d.terms();
        boolean shortfall=d.kind().equals("SHORT") && d.live() && d.holder() &&
                s.stores().getOrDefault(d.asset(),0L)<d.units();
        if(!d.action().isEmpty() && !(shortfall && d.action().equals("Return")))
            out.add(form(d.action(),terms,d.instruction()));
        if(d.kind().equals("SHORT") && !d.live() && !d.writer())
            out.add(form("Borrow and Sell","Post margin and sell the full loan into a real bid. Buyback costs can rise.","short "+d.id()));
        if(d.directed() && !d.live()) {
            if(!d.writer() && d.counter()==0)
                out.add(form("Counter",terms,"counter "+d.id(),funds("Price Each",(int)Math.min(1_000_000,d.strike())),funds("Fee",1)));
            if(!d.writer()) out.add(form("Refuse",terms,"refuse "+d.id()));
            if(d.writer() && d.counter()>0) {
                out.add(form("Decline",terms,"decline "+d.id()));
                out.add(form("Close",terms,"close "+d.id()));
            }
        }
        if(d.live() && d.writer() && (d.kind().equals("LOAN") || d.kind().equals("MORTGAGE"))) {
            long remaining=d.units()*d.strike()-d.prepaid();
            if(remaining>1) out.add(form("Instalment",terms,"instalment "+d.id(),funds("Principal",1,(int)Math.min(1_000_000,remaining-1))));
            out.add(form("Repay",terms,"repay "+d.id()));
        }
        if(d.live() && d.holder()) {
            Field firm=select("Recipient #",ContractMenu.other(s,d.kind().equals("CREDIT")?0:d.writerFirm()));
            switch(Kind.valueOf(d.kind())) {
                case CREDIT -> out.add(form("Pay Charter",terms,"exercise "+d.id(),firm));
                case SHORT,FUTURE -> {
                    if(shortfall)
                        out.add(form("Buy to Cover","Use posted margin and free cash only against a full return.","cover "+d.id()));
                    long extra=d.kind().equals("FUTURE")?d.units()*d.strike()-d.collateral():1_000_000;
                    if(d.margin()==0 && extra>0)
                        out.add(form("Add Margin",terms,"margin "+d.id(),funds("Beads",1,(int)Math.min(extra,1_000_000))));
                    if(!shortfall && d.kind().equals("SHORT") && d.margin()>0) out.add(form("Return",terms,"return "+d.id()));
                }
                case LOAN,MORTGAGE,SAVINGS,BOND,SOVEREIGN,CONVERTIBLE -> {
                    if(d.kind().equals("SAVINGS")) out.add(form("Redeem",terms,"redeem "+d.id()));
                    if(!firm.choices().isEmpty()) out.add(form("Assign",terms,"assign "+d.id(),firm));
                    if(Set.of("BOND","SOVEREIGN","CONVERTIBLE").contains(d.kind())) {
                        if(d.ask()>0) out.add(form("Unlist",terms,"unlist "+d.id()));
                        out.add(form("List",terms,"list "+d.id(),funds("Sale Price",1)));
                    }
                }
                default -> { }
            }
        }
        return out;
    }
}
