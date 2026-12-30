package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckRemittances {
    static final UUID west=new UUID(1,1),east=new UUID(2,2),migrant=new UUID(3,3),child=new UUID(4,4);
    static final String who="n"+migrant;
    static Exchange a,z;
    static Correspondents.Pair mail(boolean open) {
        return Remittances.route(west,a,Set.of(),east,z,Set.of(migrant),3,open);
    }
    static void setup(boolean express) {
        a=new Exchange();
        z=new Exchange();
        a.day=z.day=10;
        a.change(who,CASH,14);
        if(express) a.change(HOARD,CASH,20);
        else {
            a.change("n-banker",CASH,21);
            a.found("n-banker",Trade.BANK,10);
        }
        z.change(HOARD,CASH,20);
    }
    private static void route(boolean express) {
        setup(express);
        long before=a.census()+z.census();
        assert mail(false)==null;
        assert Remittances.route(west,a,Set.of(migrant),east,z,Set.of(migrant),3,true)==null;
        var notice=mail(true);
        assert notice!=null && notice.principal()==0 && notice.source().cash(who)==14;
        a=notice.source().draft();
        assert mail(true)==null;
        a.day=z.day=express?11:15;
        if(!express) {
            assert mail(true)==null;
            a.day=z.day=16;
        }
        assert mail(false)==null;
        assert Remittances.route(west,a,Set.of(),east,z,Set.of(child),3,true)==null;
        var outcome=mail(true);
        assert a.cash(who)==14 && z.cash(who)==0 && outcome.principal()==13;
        a=outcome.source().draft();
        z=outcome.destination().draft();
        assert a.cash(who)==0 && z.cash(who)==13 && a.firm(express?1:2).postage==1;
        assert !a.bulletin().contains(migrant.toString()) && !a.bulletin().contains(east.toString());
        assert mail(true)==null && a.census()+z.census()==before;
        var close=new MarketDay(z);
        close.local=true;
        close.people.add(new MarketDay.Resident(who,0,5,30,false,"",0));
        close.run(new MarketDay.Conditions(z.day+1,90,false,false,1,2));
        assert close.purses.get(who)==13 && z.cash(who)==0;
        assert a.census()+z.census()+13+close.treasury==before;
    }
    public static void main(String[] args) {
        route(false); route(true);
        System.out.println("PASS ordinary bank mail vs funded spirit route, closure, stale address, census, reload and actual household purse");
        setup(true);
        a.change("n-issuer",CASH,11);
        int shop=a.found("n-issuer",Trade.SHOP,5);
        String stake="c"+shop;
        a.order(who,stake,true,1,5);
        offer(a,who,Kind.MORTGAGE,stake,1,4,1,7);
        take(a,HOARD,a.deals.get(a.next-1));
        a=mail(true).source().draft();
        var inherited=a.draft();
        inherited.inherit(who,"n"+child);
        inherited.day=z.day=11;
        var fresh=Remittances.route(west,inherited,Set.of(),east,z,Set.of(child),3,true);
        assert fresh!=null && fresh.principal()==0 && fresh.source().cash("n"+child)==13;
        a.day=11;
        var transfer=mail(true);
        assert transfer.principal()==7 && transfer.source().cash(who)==5;
        a=transfer.source();
        a.day=17;
        settle(a);
        assert a.cash(who)==0 && a.get(who,stake)==1;
        a.audit();
        System.out.println("PASS succession revokes change of address, debt kept at origin, real repayment and local title returned");
    }
}
