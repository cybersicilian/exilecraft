package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.Exchange.*;
import java.util.*;

public final class CheckPerformance {
    private static Performance.Return view(Exchange b,String who) {
        var encoded=TradingDesk.view(b,who,0,"Port",0,List.of()).encode();
        return TradingDesk.read(encoded).returns().getFirst();
    }
    public static void main(String[] args) {
        var b=new Exchange();
        b.day=1;
        for(String key:List.of("p-founder","p-buyer","p-bid")) b.change(key,CASH,1000);
        b.found("p-founder",Trade.FACTORY,20);
        var f=b.firm(2);
        assert view(b,"p-founder").change()==-1;
        assert TradingDesk.view(b,"p-founder",2,"Town",0,List.of()).returns().isEmpty();
        b.order("p-buyer","c2",true,8,20);
        b.order("p-bid","c2",true,3,30);
        var result=view(b,"p-buyer");
        assert result.paid()==160 && result.change()==0;
        assert result.bidSize()==3 && result.netBid()==87;
        assert !result.details().contains("p-bid");
        b.order("p-buyer","c2",false,3,30);
        assert b.cash("p-buyer")==927;
        b.pay("p-founder",f.key(),20);
        Contracts.income(b,f.key(),20);
        b.dividend(f);
        b=b.draft();
        result=view(b,"p-buyer");
        assert result.change()==87 && result.dividends()==10 && result.receipts()==87;
        assert result.bidSize()==0 && result.netBid()==0;
        b.day=5;
        assert view(b,"p-buyer").change()==null && view(b,"p-buyer").status().startsWith("Stale");
        var migrated=b.draft();
        migrated.performance.retire("p-buyer");
        assert view(migrated,"p-buyer").status().equals("Basis unknown");
        var inherited=b.draft();
        inherited.inherit("p-buyer","p-heir");
        assert view(inherited,"p-heir").change()==null;
        b.order("p-bid","c2",true,5,40);
        assert view(b,"p-buyer").netBid()==190;
        b.order("p-buyer","c2",false,5,40);
        result=view(b,"p-buyer");
        assert result.owned()==0 && result.change()==127 && result.status().equals("Realised");
        assert !b.bulletin().contains("p-buyer") && !b.bulletin().contains("performance");
        assert b.census()==3000;
        b.audit();
        System.out.println("PASS private net returns, actual depth and seller fees, stale quote, inheritance, issuer separation and cash after final sale");
    }
}
