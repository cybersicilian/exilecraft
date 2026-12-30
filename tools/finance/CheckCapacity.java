package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Use the same custody and payload paths as a long-running busy branch.
 * Every trade crosses a funded order. Keep all 512 bids and every deed. */
public final class CheckCapacity {
    static void reject(Runnable call) {
        try { call.run(); throw new AssertionError("Oversize or broken packet"); }
        catch(IllegalArgumentException expected) { }
    }
    public static void main(String[] args) {
        Exchange b=new Exchange();
        b.day=450;
        String viewer="p-viewer";
        for(String owner:List.of(viewer,"p-issuer","p-seller","p-buyer","p-underwriter"))
            b.change(owner,CASH,2_000_000);
        long start=b.census();
        for(int i=0;i<63;i++) {
            int id=b.found("p-issuer",Trade.SHOP,5);
            var f=b.firm(id);
            String common="c"+id,preferred="p"+id;
            b.order(viewer,common,true,1,5);
            b.order("p-seller",preferred,true,4,6);
            for(int j=1;j<8;j++) b.order("p-seller",common,true,1,5);
            for(int j=1;j<8;j++) {
                String who="n-private-"+j;
                b.pay("p-seller",who,5);
                b.order("p-seller",common,false,1,5);
                b.order(who,common,true,1,5);
                b.elect(who,f,who);
            }
        }
        for(int day=451;day<=466;day++) {
            b.day=day;
            for(var f:b.firms.values()) if(f.id>1) for(String prefix:List.of("c","p")) {
                boolean common=prefix.equals("c");
                String owner=common?"p-issuer":"p-seller",other="p-buyer",key=prefix+f.id;
                b.order(day%2==1?owner:other,key,false,1,10+day%3);
                b.order(day%2==1?other:owner,key,true,1,10+day%3);
            }
        }
        for(int i=0;i<512;i++) b.order(viewer,"c2",true,1,i+1);
        for(int i=0;i<256;i++) offer(b,"p-underwriter",Kind.PUT,"c2",1,400+i,2+i%7,40+i%60);
        b.audit();
        assert b.census()==start;
        var s=TradingDesk.view(b,viewer,0,"Old Assay",100,List.of());
        assert s.stocks().size()==127 && s.orders().size()==512 && s.claims().size()==256;
        String plain=JSON.toJson(s);
        assert !plain.contains("n-private") && !plain.contains("p-underwriter");
        System.out.println("Register characters "+plain.length());
        String wire=s.encode();
        assert plain.length()>TradingDesk.WIRE_LIMIT && wire.length()<=TradingDesk.WIRE_LIMIT;
        assert TradingDesk.read(wire).equals(s) && TradingDesk.read(wire).encode().equals(wire);
        reject(()->TradingDesk.read(wire.substring(0,wire.length()-8)));
        reject(()->TradingDesk.read(wire.replace("~z1.","~z9.")));
        reject(()->TradingDesk.read(" ".repeat(TradingDesk.WIRE_LIMIT+1)));
        reject(()->new BoundedJson(TradingDesk.WIRE_LIMIT,plain.length()-1).decode(wire));
        var legacy=TradingDesk.view(new Exchange(),viewer,0,"Old Assay",0,List.of());
        assert legacy.encode().equals(JSON.toJson(legacy)) && TradingDesk.read(legacy.encode()).equals(legacy);
        var tiny=new BoundedJson(512,32768);
        String few="♜".repeat(1000);
        assert tiny.decode(tiny.encode(few)).equals(few);
        reject(()->tiny.encode(few.repeat(11)));
        System.out.println("PASS ordinary reply unchanged, Unicode, corrupt, unsupported, oversized and over-expanding packets");
        System.out.println("PASS complete private desk at 64 charters, 512 bids, 256 deeds and 16 closes, "+wire.length()+" characters");
    }
}
