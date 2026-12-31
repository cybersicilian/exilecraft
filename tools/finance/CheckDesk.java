package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;
import static com.cybersicilian.exile_commons.finance.Products.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckDesk {
    static String owner="p-private-owner", buyer="p-private-buyer";
    static Exchange book;
    static Statement get(String who,int id) {
        String data=view(book,who,id,"Port",0,List.of()).encode();
        assert !data.contains("p-private");
        return read(data);
    }
    static String sign(String who,String action) {
        var draft=book.draft();
        draft.act(who,0,book.revision,action);
        String result=review(book,draft,who,action,0,0);
        assert !result.contains("p-private") && result.contains(action.startsWith("manage ")?"Firm Cash ":"Vault ");
        assert draft.census()==book.census();
        book=draft;
        return result;
    }
    static String defaults(Form f) {
        return f.instruction(f.fields().stream().mapToInt(Field::initial).toArray());
    }
    public static void main(String[] args) {
        if(!CheckDesk.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        book=new Exchange();
        book.day=8;
        var unopened=new Exchange();
        try { unopened.tradingDraft(0,false); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert unopened.day<0; }
        book.quotes.put("grain",5L);
        for(String person:List.of(owner,buyer)) book.change(person,CASH,500);
        String initial=book.save();
        var preview=book.tradingDraft(book.day,false);
        preview.act(owner,0,book.revision,"found bank 24");
        for(long time:List.of(book.day-1,book.day,book.day+1)) {
            try {
                book.tradingDraft(time,time==book.day).act(owner,0,book.revision,"found bank 24");
                throw new AssertionError();
            } catch(IllegalArgumentException expected) { assert book.save().equals(initial); }
        }
        sign(owner,"found bank 24");
        assert book.save().equals(preview.save());
        System.out.println("PASS closed till dawn, rewind, stale signature and in-flight checkpoint refuse execution without consuming funds");
        sign(buyer,"found factory 12");
        CheckFinance.reject(()->get(buyer,2));
        assert get(owner,0).accounts().equals(List.of(0,2));
        assert get(owner,2).accounts().equals(List.of(0,2));
        Statement s=get(buyer,0);
        var stock=s.stocks().get(1);
        assert stock.asks().getFirst().size()==8 && stock.tape().size()==1;
        assert sign(buyer,defaults(Products.order(stock,true))).contains("Filled 1");
        sign(owner,"buy c2 1 5");
        assert get(buyer,0).orders().isEmpty();
        assert get(owner,0).orders().size()==1;
        sign(owner,"cancel "+get(owner,0).orders().getFirst().id());
        for(boolean call:List.of(true,false)) {
            String quote=sign(owner,defaults(option(get(owner,0),stock,call)));
            assert quote.contains("writer locks") && quote.contains("Buyer net");
            var c=get(buyer,0).claims().getFirst();
            assert c.action().equals("Buy");
            assert quote.contains("writer net") && quote.contains("Break-even");
            assert c.payoff().net(2)==-1;
            assert sign(buyer,c.instruction()).contains("premium");
            assert get(buyer,5).claims().isEmpty();
            var held=get(buyer,0).claims().getFirst();
            assert held.action().equals("Exercise");
            assert sign(buyer,held.instruction()).contains(held.payoff().delivery().toLowerCase(Locale.ROOT));
            assert get(buyer,0).claims().isEmpty();
        }
        assert get(owner,0).flows().premiums()==2 && get(buyer,0).flows().premiums()==-2;
        for(boolean call:List.of(true,false)) {
            var longSide=new OptionPayoff(call,false,3,10,5);
            var shortSide=new OptionPayoff(call,true,3,10,5);
            assert longSide.threshold().contains(call?"above "+DeskMoney.amount(12):"below "+DeskMoney.amount(8));
            for(long price=0;price<=20;price++) assert longSide.net(price)==-shortSide.net(price);
            assert longSide.net(call?12:8)==1 && longSide.net(call?11:9)==-2;
            assert longSide.move(0,1)==1 && longSide.move(20,1)==20;
        }
        assert new OptionPayoff(false,false,2,2,5).threshold().contains("cannot");
        var huge=new OptionPayoff(true,true,1_000_000,1_000_000,1_000_000);
        assert huge.net(huge.upper())==-999_999_000_000L && huge.move(999999,1)==huge.strike();
        System.out.println("PASS paired payoff curves, indivisible premium, exact delivery, expensive put and large covered call");
        book.change(owner,"grain",4);
        sign(owner,"forward 5 grain 1 3 1 4");
        assert get(buyer,0).claims().isEmpty() && get(owner,2).claims().isEmpty();
        var deed=get(buyer,5).claims().getFirst();
        sign(buyer,"manage 5 "+deed.instruction());
        assert get(buyer,5).claims().getFirst().holder();
        // Equip the issuing desk with actual goods and a mortgageable
        // factory stake. Release a preferred treasury lot for a convertible.
        book.change("f2","grain",1);
        sign(owner,"manage 2 buy c5 1 12");
        int treasury=get(owner,2).orders().stream().filter(o->o.asset().equals("p2")).findFirst().orElseThrow().id();
        sign(owner,"manage 2 cancel "+treasury);
        var catalogue=create(get(owner,2),"c2");
        var forms=EnumSet.noneOf(Kind.class);
        for(var form:catalogue) if(form.verb().startsWith("offer ")) {
            String command=defaults(form);
            forms.add(Kind.valueOf(command.split(" ")[1].toUpperCase(Locale.ROOT)));
            boolean secured=command.startsWith("offer loan ") || command.startsWith("offer mortgage ");
            assert command.split(" ").length==(secured?8:7);
            if(secured) assert command.endsWith(" Maturity");
        }
        assert forms.equals(EnumSet.complementOf(EnumSet.of(Kind.SOVEREIGN)));
        assert create(get(owner,0),"c2").stream().anyMatch(f->f.verb().equals("subscribe"));
        sign(owner,"manage 2 offer bond beads 1 8 2 4");
        var offer=get(buyer,0).claims().getFirst();
        sign(buyer,offer.instruction());
        var held=get(buyer,0).claims().getFirst();
        var sell=actions(get(buyer,0),held).stream().filter(f->f.label().equals("List")).findFirst().orElseThrow();
        sign(buyer,defaults(sell));
        var sale=get(owner,0).claims().stream().filter(d->d.ask()>0).findFirst().orElseThrow();
        assert sale.action().equals("Purchase");
        sign(owner,sale.instruction());
        book.day+=4;
        settle(book);
        assert get(owner,0).history().stream().anyMatch(r->r.contains("repaid"));
        assert !book.bulletin().contains("p-private");
        assert get(owner,0).flows().equals(read(view(book.draft(),owner,0,"Port",0,List.of()).encode()).flows());
        System.out.println("PASS private account, custody, chart and depth, all product forms, stock, calls, puts, invites, debt resale and receipts");
    }
}
