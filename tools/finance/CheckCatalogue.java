package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;
import static com.cybersicilian.exile_commons.finance.Products.*;
import static com.cybersicilian.exile_commons.finance.ContractMenu.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.CheckDesk.defaults;
import static com.cybersicilian.exile_commons.finance.CheckFinance.reject;

/** The client selects terms, the server repeats all checks. New and older
 * screens can only see their own collateral and locally advertised terms. */
public final class CheckCatalogue {
    static final String chief="p-issuer",client="p-customer",runner="p-runner";
    static Exchange market() {
        Exchange b=new Exchange();
        b.day=8;
        b.quotes.putAll(Map.of("grain",3L,"ore",6L));
        start(b,chief,Trade.BANK,80);
        start(b,client,Trade.FACTORY,20);
        start(b,runner,Trade.VENTURE,20);
        b.change(client,CASH,100);
        b.change(chief,CASH,100);
        return b;
    }
    static Statement open(Exchange b,String actor,int id) {
        var screen=view(b,actor,id,"Headland",0,List.of());
        String packet=screen.encode();
        for(String key:List.of(chief,client,runner)) assert !packet.contains(key);
        return read(packet);
    }
    static Row row(Statement s,String verb) {
        return rows(s,"c1",Group.ALL).stream().filter(r->r.form().verb().equals(verb)).findFirst().orElseThrow();
    }
    static List<String> choices(Statement s,String verb) { return row(s,verb).form().fields().getFirst().choices(); }
    static boolean contains(Statement s,String verb) {
        return rows(s,"c2",Group.ALL).stream().anyMatch(r->r.form().verb().equals(verb));
    }
    static void prepare(Exchange b) {
        b.change("f2","ore",2);
        b.order("f2","c5",true,1,20);
        var ask=b.best("p2",false,"");
        b.cancel("f2",ask.id());
    }
    static void groups() {
        var b=market();
        var desk=open(b,chief,2);
        assert row(desk,"offer convertible").need().link()==Link.ORDERS;
        assert row(desk,"offer future").need().link()==Link.GOODS;
        assert row(desk,"offer mortgage").need().link()==Link.SHARES;
        assert choices(desk,"offer swap").equals(List.of("grain","ore"));
        assert contains(desk,"offer savings") && !contains(desk,"offer sovereign");
        var personal=open(b,chief,0);
        var mill=open(b,client,5);
        assert !contains(personal,"offer savings") && !contains(personal,"offer bond") && !contains(personal,"offer convertible");
        assert !contains(mill,"offer savings") && contains(mill,"offer bond");
        assert !choices(desk,"forward").contains("2");
        assert !choices(desk,"offer call").contains("c2");
        reject(()->b.draft().act(client,0,b.revision,"manage 5 offer savings beads 1 3 1 5"));
        reject(()->b.draft().act(chief,0,b.revision,"offer mortgage c2 1 4 1 7"));
        assert choices(personal,"offer loan").equals(List.of("c2"));
        assert choices(personal,"offer mortgage").isEmpty();
        var chosen=personal.stocks().stream().filter(i->i.asset().equals("c5")).findFirst().orElseThrow();
        assert need(option(personal,chosen,true)).link()==Link.SHARES;
        assert defaults(option(personal,chosen,false)).startsWith("offer put c5 ");
        var frozen=view(b,chief,2,"Headland",0,List.of(),0,false,"Hosted");
        assert rows(frozen,"c2",Group.ALL).isEmpty() && create(frozen,"c2").isEmpty();
        prepare(b);
        var stocked=open(b,chief,2);
        assert choices(stocked,"offer convertible").equals(List.of("p2"));
        assert choices(stocked,"offer mortgage").equals(List.of("c5"));
        assert choices(stocked,"offer future").equals(List.of("ore"));
        assert choices(stocked,"deliver").equals(List.of("ore"));
        assert row(stocked,"offer loan").form().fields().getFirst().caption(0).contains("free");
        int total=0;
        for(var group:Group.values()) if(group!=Group.ALL) {
            var page=rows(stocked,"c2",group);
            assert page.stream().allMatch(r->r.group()==group);
            total+=page.size();
        }
        assert total==rows(stocked,"c2",Group.ALL).size();
        System.out.println("PASS empty and funded catalogue, all tabs, no class substitution or self invitation, bank and property screens agree with authority");
    }

    static void execute() {
        Exchange b=market();
        prepare(b);
        var desk=open(b,chief,2);
        for(var k:Kind.values()) {
            var copy=b.draft();
            int id=copy.next;
            if(k==Kind.SOVEREIGN) offer(copy,TOWN,k,CASH,1,20,1,7);
            else {
                var selected=row(desk,"offer "+k.name().toLowerCase(Locale.ROOT));
                assert selected.need()==null:k;
                String order="manage 2 "+defaults(selected.form());
                copy.act(chief,0,b.revision,order);
                String review=TradingDesk.review(b,copy,chief,order,0,0);
                assert !review.contains(client) && review.contains("Firm Cash "+DeskMoney.amount(b.cash("f2")));
                if(k==Kind.MORTGAGE) assert review.contains("pledged 1 c5");
                if(k==Kind.CONVERTIBLE) assert review.contains("pledged 1 p2");
                if(k==Kind.FUTURE) assert review.contains("held 1 ore");
                if(k.debt()) assert review.contains("if paid");
            }
            var buyer=open(copy,client,0);
            var quote=buyer.claims().getFirst();
            assert quote.kind().equals(k.name()) && Group.of(k).includes(quote);
            assert quote.writerFirm()==(k==Kind.SOVEREIGN?0:2);
            if(k==Kind.POLICY || k==Kind.WRIT || k==Kind.CALAMITY) {
                assert actions(buyer,quote).isEmpty();
                reject(()->copy.draft().act(client,0,copy.revision,"take "+id));
                if(k==Kind.CALAMITY) {
                    assert need(buyer,quote).link()==Link.INFO;
                    copy.change(TOWN,CASH,5);
                    take(copy,TOWN,copy.deals.get(id));
                } else {
                    assert need(buyer,quote).link()==Link.ACCOUNTS;
                    var venture=open(copy,runner,8);
                    var take=actions(venture,venture.claims().getFirst()).getFirst();
                    copy.act(runner,0,copy.revision,"manage 8 "+defaults(take));
                }
            } else {
                String order=defaults(actions(buyer,quote).getFirst());
                long total=copy.census();
                copy.act(client,0,copy.revision,order);
                assert copy.census()==total;
            }
            assert copy.deals.get(id).live():k;
            assert copy.save().equals(copy.draft().save());
        }
        System.out.println("PASS every instrument originates and signs from valid controls, plus autonomous sovereign issue and municipal cover");
    }

    static void service() {
        var b=market();
        offer(b,"f2",Kind.BOND,CASH,1,10,2,4);
        int id=b.next-1;
        take(b,"f5",b.deals.get(id));
        Statement lender=open(b,client,5);
        var sale=lender.claims().getFirst();
        var candidates=actions(lender,sale).stream().filter(f->f.label().equals("Assign")).findFirst().orElseThrow();
        assert candidates.fields().getFirst().choices().equals(List.of("1","8"));
        b.act(client,0,b.revision,"manage 5 list "+id+" 15");
        var buyer=open(b,chief,0);
        var listed=buyer.claims().getFirst();
        assert listed.terms().contains("-20.00%") && listed.terms().contains("interest "+DeskMoney.amount(2));
        var draft=b.draft();
        draft.act(chief,0,b.revision,listed.instruction());
        assert review(b,draft,chief,listed.instruction(),0,0).contains("-20.00%");
        var frozen=view(b,client,5,"Headland",0,List.of(),0,false,"Hosted");
        assert actions(frozen,sale).isEmpty();
        b.change("f2","ore",1);
        offer(b,"f2",Kind.FUTURE,"ore",1,10,2,4);
        int future=b.next-1;
        take(b,"f5",b.deals.get(future));
        var counter=open(b,client,5);
        var position=counter.claims().stream().filter(d->d.id()==future).findFirst().orElseThrow();
        assert position.margin()==1;
        var cure=actions(counter,position).stream().filter(f->f.label().equals("Margin")).findFirst().orElseThrow();
        b.act(client,0,b.revision,"manage 5 "+defaults(cure));
        var cured=open(b,client,5);
        var covered=cured.claims().stream().filter(d->d.id()==future).findFirst().orElseThrow();
        assert covered.margin()==0 && covered.collateral()==4;
        var margin=actions(cured,covered).stream().filter(f->f.label().equals("Add Margin")).findFirst().orElseThrow();
        assert margin.fields().getFirst().max()==6;
        b.act(client,0,b.revision,"manage 5 "+margin.instruction(new int[]{6}));
        var paid=open(b,client,5);
        var fixed=paid.claims().stream().filter(d->d.id()==future).findFirst().orElseThrow();
        assert actions(paid,fixed).stream().noneMatch(f->f.label().equals("Add Margin"));
        assert fixed.terms().contains(DeskMoney.amount(10)+" in escrow");
        System.out.println("PASS lender recipients exclude self and issuer, losing term return preview, funded delivery cannot post duplicate margin");
    }
    static void emptyBook() {
        var b=market();
        var buyer=open(b,client,0);
        var stock=buyer.stocks().get(1);
        var empty=Products.order(buyer,stock,false);
        assert empty.fields().get(1).initial()==0 && empty.hint().contains("No bid");
        reject(()->defaults(empty));
        assert empty.instruction(new int[]{1,9,0}).startsWith("sell c2 1 9");
        b.order(client,"c2",true,1,2);
        var me=open(b,client,0);
        var own=Products.order(me,me.stocks().get(1),false);
        assert own.hint().contains("Own bid") && own.fields().get(1).initial()==0;
        b.day+=4;
        var them=open(b,chief,0);
        var valid=Products.order(them,them.stocks().get(1),false);
        assert valid.fields().get(1).initial()==2 && valid.hint().contains("stale");
        System.out.println("PASS empty and own quotes require a chosen limit, separate last trade and stale prices, real external bid");
    }
    public static void main(String[] args) { groups(); execute(); service(); emptyBook(); }
}
