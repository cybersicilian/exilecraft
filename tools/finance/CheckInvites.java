package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckInvites {
    private static final UUID buyer=UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String customer="p"+buyer;
    private static final String seller="p22222222-3333-4444-5555-666666666666";
    private static final String heir="p33333333-4444-5555-6666-777777777777";
    private static TradingDesk.Statement personal(Exchange b,String who) {
        return TradingDesk.view(b,who,0,"Port",0,List.of());
    }
    private static String action(Exchange b,String who,String name,int... values) {
        var s=personal(b,who);
        return Products.actions(s,s.claims().getFirst()).stream().filter(f->f.label().equals(name))
            .findFirst().orElseThrow().instruction(values);
    }
    private static void reject(Exchange b,String who,String instruction) {
        try { b.draft().act(who,0,b.revision,instruction); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { b.audit(); }
    }
    public static void main(String[] args) {
        var b=new Exchange();
        b.day=3;
        b.quotes.put("ore",4L);
        b.change(seller,"ore",2);
        b.change(customer,CASH,20);
        var ticket=Products.invitation(personal(b,seller));
        String request=ticket.instruction(new int[]{67,0,2,4,1,4});
        reject(b,seller,request);
        reject(b,seller,request.replace("67",customer));
        int deed=b.next;
        var draft=b.draft();
        draft.act(seller,0,b.revision,request,buyer);
        String review=TradingDesk.review(b,draft,seller,request,0,0);
        assert review.contains("desk #67") && !review.contains(customer);
        b=draft.draft();
        assert b.hasEstate(customer) && personal(b,heir).claims().isEmpty();
        assert !b.bulletin().contains("FORWARD") && !b.page(heir).toString().contains("FORWARD");
        assert !b.page(seller).toString().contains(customer) && !personal(b,seller).encode().contains(customer);
        reject(b,heir,"take "+deed);
        reject(b,heir,"refuse "+deed);
        b.act(customer,0,b.revision,action(b,customer,"Counter",3,1));
        assert b.cash(customer)==13;
        var refused=b.draft();
        refused.act(customer,0,refused.revision,action(refused,customer,"Refuse"));
        assert refused.cash(customer)==20 && refused.get(seller,"ore")==2 && refused.invited.isEmpty();
        var lapse=b.draft();
        lapse.day=7;
        Contracts.settle(lapse);
        assert lapse.cash(customer)==20 && lapse.get(seller,"ore")==2 && lapse.census()==20;
        var unified=b.draft();
        unified.inherit(customer,seller);
        assert unified.cash(seller)==20 && unified.get(seller,"ore")==2 && unified.invited.isEmpty();
        b.inherit(customer,heir);
        b=b.draft();
        assert personal(b,customer).claims().isEmpty();
        b.act(seller,0,b.revision,action(b,seller,"Agree"));
        assert b.cash(seller)==1 && b.census()==20 && b.deals.get(deed).holder().equals(heir);
        b=b.draft();
        b.day=7;
        Contracts.settle(b);
        b.audit();
        assert b.cash(seller)==7 && b.cash(heir)==13 && b.get(heir,"ore")==2 && b.invited.isEmpty();
        System.out.println("PASS personal invitation, raw ID refusal, privacy, funded counter, refusal, expiry, combined estates, heir delivery");
    }
}
