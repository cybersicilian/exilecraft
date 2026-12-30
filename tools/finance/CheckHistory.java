package com.cybersicilian.exile_commons.finance;

import com.google.gson.JsonParser;
import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckHistory {
    private static void trade(Exchange b,String asset,String seller,String buyer,long price) {
        b.order(seller,asset,false,1,price);
        b.order(buyer,asset,true,1,price);
    }
    public static void main(String[] args) {
        var b=new Exchange();
        b.day=1;
        CheckControl.found(b,"p-owner",Trade.INDEX,4);
        CheckControl.found(b,"n-desk",Trade.BROKER,25);
        b.change("p-client",CASH,1000);
        b.change("p-owner",CASH,1000);
        b.order("f5","c2",true,8,4);
        b.order("p-client","p2",true,1,5);
        long total=b.census();
        assert Arrays.equals(b.history.daily("c2").getFirst(),new long[]{1,4,10,10});
        var legacy=JsonParser.parseString(b.save()).getAsJsonObject();
        legacy.remove("history");
        Exchange earlier=Exchange.load(legacy.toString());
        assert earlier.history.daily("c2")==null && earlier.history.mark(earlier,"c2",0)==4;
        assert earlier.history.chart(earlier,"c2").size()==2;
        System.out.println("PASS separate classes and primary units, legacy prices without fictional historical volume");
        for(int i=0;i<29;i++) {
            b.day=2+i*2;
            trade(b,"c2","p-owner","p-client",5+i%4);
            trade(b,"c2","p-client","p-owner",6+i%4);
        }
        b=b.draft();
        List<long[]> days=b.history.daily("c2");
        assert days.size()==28 && Arrays.equals(days.getFirst(),new long[]{58,6,2,0});
        assert days.getLast()[0]==4 && b.history.daily("p2").getFirst()[0]==1;
        System.out.println("PASS twenty-eight observed fund sessions, chronological gaps, closing execution and double resale volume");
        offer(b,"f5",Kind.CALL,"c2",1,7,2,4);
        take(b,"p-client",b.deals.get(b.next-1));
        offer(b,"f5",Kind.PUT,"c2",1,5,1,7);
        take(b,"p-client",b.deals.get(b.next-1));
        offer(b,"p-owner",Kind.CALL,"c2",1,8,4,7);
        take(b,"p-client",b.deals.get(b.next-1));
        offer(b,"f5",Kind.CALL,"c2",1,7,3,4);
        assert b.history.options("c2").size()==2;
        b.day=65;
        settle(b);
        b=b.draft();
        assert b.deals.isEmpty() && b.history.options("c2").size()==2;
        assert Arrays.equals(b.history.options("c2").getFirst(),new long[]{58,65,1,5,1,1});
        assert !b.bulletin().contains("p-client") && !b.bulletin().contains("n-desk");
        System.out.println("PASS paid public option premiums survive expiry, excluding personal writers and unsigned premiums");
        offer(b,"f5",Kind.SHORT,"c2",1,4,1,6);
        int shortId=b.next-1;
        take(b,"p-client",b.deals.get(shortId));
        b.order("p-client","c5",true,8,25);
        for(int i=0;i<129;i++) {
            trade(b,"c5","p-client","p-owner",4);
            trade(b,"c5","p-owner","p-client",4);
        }
        b=b.draft();
        assert b.tape.stream().noneMatch(p->p.asset().equals("c2"));
        assert margin(b,b.deals.get(shortId))==2;
        assert b.history.chart(b,"c2").getLast().price()==6;
        assert b.history.chart(b,"c2").getLast().day()==58 && b.census()==total;
        assert b.history.daily("c5").getFirst()[2]==266;
        b.audit();
        if(args.length>0) System.out.println("HISTORY "+b.bulletin());
        System.out.println("PASS 258 unrelated resales cannot erase the last mark, release short margin or displace a fund's chart");
    }
}
