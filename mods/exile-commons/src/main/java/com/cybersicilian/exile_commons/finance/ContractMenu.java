package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Contracts.Kind;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Products.Form;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;

/**
 * Choices for one private statement. No access token or counterparty identity
 * is inferred here. Server settlement repeats all eligibility and asset checks.
 */
public final class ContractMenu {
    private ContractMenu() {}
    public enum Group {
        ALL("All"),DEBT("Debt"),TRADE("Trade"),SHARES("Shares"),COVER("Cover"),OFFICE("Office");
        public final String label;
        Group(String label) { this.label=label; }
        public boolean includes(Group row) { return this==ALL || this==row; }
        public boolean includes(Claim deed) { return includes(of(Kind.valueOf(deed.kind()))); }
        static Group of(Kind k) {
            return switch(k) {
                case LOAN,MORTGAGE,SAVINGS,BOND,SOVEREIGN,CONVERTIBLE -> DEBT;
                case CREDIT,FORWARD,FUTURE,SWAP -> TRADE;
                case CALL,PUT,SHORT -> SHARES;
                case WRIT,POLICY,CALAMITY -> COVER;
            };
        }
        static Group service(String verb) {
            return switch(verb.split(" ",2)[0]) {
                case "deposit","withdraw","subscribe","unsubscribe","bridge","branch","recall" -> DEBT;
                case "deliver","stock","invite","forward","sponsor" -> TRADE;
                case "retain","merge","found","expand","halt" -> SHARES;
                case "file","hearing" -> COVER;
                case "offer" -> of(Kind.valueOf(verb.split(" ")[1].toUpperCase(Locale.ROOT)));
                default -> OFFICE;
            };
        }
    }
    public enum Link {
        ACCOUNTS("Accounts"),SHARES("Stocks"),ORDERS("Orders"),GOODS("Goods"),GROUND("Ground"),INFO("Terms");
        public final String label;
        Link(String label) { this.label=label; }
    }
    public record Requirement(String reason,Link link) {}
    public record Row(Form form,Group group,Requirement need) {}
    static Trade account(Statement s) {
        return s.stocks().stream().filter(i->i.asset().equals("c"+s.account()) && !i.closed())
            .map(Stock::kind).findFirst().orElse(null);
    }
    static boolean eligible(Statement s,Stock i,Kind kind) {
        if(i.closed()) return false;
        if(kind==Kind.PUT) return true;
        if(i.free()==0) return false;
        return switch(kind) {
            case CONVERTIBLE -> i.asset().substring(1).equals(""+s.account());
            case MORTGAGE -> Contracts.property(i.kind());
            default -> true;
        };
    }
    static List<String> commodities(Statement s,boolean delivery) {
        return s.quotes().keySet().stream().filter(id->!delivery || s.stores().getOrDefault(id,0L)>0)
            .sorted().toList();
    }
    static List<String> other(Statement s,int exclude) {
        return Products.charters(s).stream().filter(id->!id.equals(""+s.account()) && !id.equals(""+exclude)).toList();
    }

    /** Keep an unavailable line discoverable, with a way to become eligible.
     * Never silently write on a different class from the selected option. */
    public static Requirement need(Form form) {
        for(var f:form.fields()) if(!f.numeric() && f.choices().isEmpty()) {
            return switch(form.verb()) {
                case "offer call","offer short","offer loan" ->
                    new Requirement("Free shares required",Link.SHARES);
                case "offer mortgage" -> new Requirement("Pledge shop or factory shares",Link.SHARES);
                case "offer convertible" -> new Requirement("Release treasury shares",Link.ORDERS);
                case "offer future","offer forward","invite","deliver" -> new Requirement("Buy goods first",Link.GOODS);
                case "forward" -> f==form.fields().getFirst()?new Requirement("Another charter required",Link.ACCOUNTS):
                    new Requirement("Buy goods first",Link.GOODS);
                default -> new Requirement("No local match",Link.INFO);
            };
        }
        return null;
    }
    public static List<Row> rows(Statement s,String asset,Group selection) {
        if(s.readOnly()) return List.of();
        var rows=new ArrayList<Row>();
        for(var f:Products.create(s,asset)) {
            var group=Group.service(f.verb());
            if(selection.includes(group)) rows.add(new Row(f,group,need(f)));
        }
        // Available actions lead within each view, preserving the product order.
        rows.sort(Comparator.comparing(row->row.need()!=null));
        return rows;
    }
    public static Requirement need(Statement s,Claim d) {
        if(d.live() || d.writer()) return null;
        Kind k=Kind.valueOf(d.kind());
        if(k==Kind.CALAMITY) return new Requirement("Only the treasury buys this cover.",Link.INFO);
        if(k==Kind.WRIT || k==Kind.POLICY) {
            if(account(s)!=Trade.VENTURE) return new Requirement("Open a venture account to sign.",Link.ACCOUNTS);
            if(s.claims().stream().anyMatch(c->c.live() && c.holder() && c.kind().equals(d.kind())))
                return new Requirement(k==Kind.POLICY?"One live policy per venture.":"Complete the current writ first.",Link.INFO);
        }
        return null;
    }
}
