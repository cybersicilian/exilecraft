package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.CheckDesk.*;
import static com.cybersicilian.exile_commons.finance.OptionChain.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;

public final class CheckChain {
    private static final String FIRST="p-private-first",SECOND="p-private-second";
    private static OptionChain chain(String who,int account,String asset,View view) {
        Statement s=get(who,account);
        Stock stock=s.stocks().stream().filter(x->x.asset().equals(asset)).findFirst().orElseThrow();
        return new OptionChain(s,stock,view);
    }
    private static void write(String person,int account,String key,boolean call,int units,int strike,int total,int days) {
        var s=get(person,account);
        var stock=s.stocks().stream().filter(x->x.asset().equals(key)).findFirst().orElseThrow();
        var t=Products.option(s,stock,call);
        String order=t.instruction(new int[]{t.fields().getFirst().initial(),units,strike,total,days});
        assert order.equals("offer "+(call?"call ":"put ")+key+" "+units+" "+strike+" "+total+" "+days);
        String review=sign(person,(account==0?"":"manage "+account+" ")+order);
        assert review.contains("premium "+DeskMoney.amount(total)+" total") && review.contains("writer locks");
    }
    public static void main(String[] args) {
        book=new Exchange();
        book.day=8;
        for(String p:List.of(FIRST,SECOND,buyer,owner)) book.change(p,CASH,125);
        long start=book.census();
        sign(owner,"found shop 3");
        sign(FIRST,"found broker 30");
        sign(SECOND,"found bank 30");
        sign(FIRST,"manage 5 buy c2 4 3");
        sign(SECOND,"manage 8 buy c2 1 3");
        sign(SECOND,"manage 8 buy p2 1 4");
        write(FIRST,5,"c2",true,1,4,3,5);
        write(SECOND,8,"c2",true,1,4,2,5);
        write(FIRST,5,"c2",true,2,4,1,5);
        write(SECOND,8,"c2",false,1,4,1,5);
        write(FIRST,5,"c2",false,1,3,3,5);
        write(FIRST,5,"c2",true,1,4,5,6);
        write(SECOND,8,"p2",true,1,4,1,5);
        write(owner,0,"c2",false,1,4,7,6);
        OptionChain market=chain(buyer,0,"c2",View.OFFERS);
        assert market.expiries().equals(Map.of(13L,5,14L,2));
        assert market.rows(ALL).size()==4 && market.rows(13).size()==3;
        assert market.rows(13).getFirst().terms().strike()==3;
        assert market.rows(13).getFirst().face(true,false).equals("—");
        assert market.rows(13).getFirst().face(false,false).equals("Buy "+DeskMoney.amount(3));
        Series quoted=market.rows(13).get(1);
        assert quoted.calls().size()==2 && quoted.puts().size()==1 && quoted.terms().units()==1;
        assert quoted.calls().getFirst().premium()==2 && quoted.calls().getLast().premium()==3;
        assert quoted.face(true,false).equals("2 · From "+DeskMoney.amount(2)+" ›");
        assert quoted.face(false,true).equals("Terms "+DeskMoney.amount(1));
        assert quoted.hint(false,false).contains("writer locks "+DeskMoney.amount(4));
        assert market.rows(13).get(2).terms().units()==2 && market.rows(13).get(2).face(true,false).equals("Buy "+DeskMoney.amount(1));
        assert chain(buyer,0,"p2",View.OFFERS).rows(ALL).size()==1;
        assert chain(buyer,0,"c5",View.OFFERS).rows(ALL).isEmpty();
        assert chain(buyer,0,"c2",View.MINE).rows(ALL).isEmpty();
        assert chain(FIRST,5,"c2",View.MINE).rows(ALL).size()==4;
        assert chain(FIRST,5,"c2",View.OFFERS).rows(13).size()==1;
        System.out.println("PASS class, date, strike and quantity, price priority at equal size, authenticated own side, absent quotes, read-only labels");
        Claim call=quoted.calls().getFirst();
        assert sign(buyer,call.instruction()).contains("premium "+DeskMoney.amount(2)+" total");
        assert chain(buyer,0,"c2",View.OFFERS).rows(13).get(1).calls().size()==1;
        Series own=chain(buyer,0,"c2",View.MINE).rows(13).getFirst();
        assert own.face(true,false).equals("Exercise "+DeskMoney.amount(2));
        Series written=chain(SECOND,8,"c2",View.MINE).rows(13).getFirst();
        assert written.face(true,false).equals("Terms "+DeskMoney.amount(2));
        assert written.face(false,false).equals("Close "+DeskMoney.amount(1));
        String filing=book.bulletin();
        assert !filing.contains("p-private");
        String approval=sign(buyer,own.calls().getFirst().instruction());
        assert approval.contains("Exercise ends") && book.get(buyer,"c2")==1 && book.cash(buyer)==119;
        assert book.census()==start && chain(buyer,0,"c2",View.MINE).rows(ALL).isEmpty();
        sign(SECOND,"manage 8 "+written.puts().getFirst().instruction());
        book=book.draft();
        book.day=13;
        Contracts.settle(book);
        assert chain(buyer,0,"c2",View.OFFERS).expiries().equals(Map.of(14L,2));
        assert book.census()==start && book.get("f8","p2")==1;
        book.audit();
        System.out.println("PASS competing writers, signature, delivery, close, no stale quotes at expiry and no inferred option owners");
        if(args.length>0) System.out.println("PAIRS "+filing);
    }
}
