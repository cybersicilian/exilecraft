package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_commons.town.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import static com.cybersicilian.exile_commons.world.FinanceAccess.*;

/** No live player, world or inventory. Call the exact quote, signature preflight,
 * settlement and private statement path with a counted handoff of one bead. */
public final class ShopOfferCheck {
    private static final UUID A=new UUID(0,17), B=new UUID(0,18), K=new UUID(0,19), W=new UUID(0,20);
    private static void refused(Runnable r) {
        try { r.run(); throw new AssertionError("Expected a refusal"); }
        catch(IllegalArgumentException|ArithmeticException expected) { }
    }
    public static void main(String[] args) throws Exception {
        CounterEscrowCheck.localConfig();
        var town=new SettlementData.Town(new Settlement(W,"Ash",2),"minecraft:overworld",BlockPos.ZERO);
        var keeper=new Townsperson(K,null);
        town.settlement.people.add(keeper);
        var guest=new Townsperson(new UUID(0,21),null);
        town.settlement.people.add(guest);
        var book=town.finance;
        book.day=8;
        var market=town.settlement.market;
        long[] hand={200};
        Runnable take=()->hand[0]-=100;
        var offer=ShopOffer.quote(LOCAL,A,keeper,100,market.treasury());
        var review=offer.review("Sprig");
        assert review.contains("Pay "+com.cybersicilian.exile_commons.finance.DeskMoney.amount(100)) && !review.contains("100 garnets") && review.contains("0% → 1%") && review.contains("No sales") && review.contains("Sprig");
        assert keeper.haggles.isEmpty() && book.revision==0 && market.treasury()==2;
        refused(()->book.requireTradingDay(9,false));
        refused(()->book.requireTradingDay(8,true));
        for(var mode:List.of(HOSTED,CHECKPOINT,DISCONNECTED)) {
            refused(()->ShopOffer.quote(mode,A,keeper,100,market.treasury()));
            refused(()->ShopOffer.settle(mode,town,keeper,offer,A,100,true,take));
        }
        refused(()->ShopOffer.quote(LOCAL,A,keeper,100,Long.MAX_VALUE));
        refused(()->ShopOffer.settle(LOCAL,town,keeper,offer,B,100,true,take));
        refused(()->ShopOffer.settle(LOCAL,town,keeper,offer,A,100,false,take));
        refused(()->ShopOffer.settle(LOCAL,town,keeper,offer,A,1,true,take));
        refused(()->ShopOffer.settle(LOCAL,town,guest,offer,A,100,true,take));
        refused(()->ShopOffer.settle(LOCAL,town,new Townsperson(K,null),offer,A,100,true,take));
        assert hand[0]==200 && market.treasury()==2 && keeper.haggles.isEmpty();
        ShopOffer.settle(LOCAL,town,keeper,offer,A,100,true,take);
        refused(()->ShopOffer.settle(LOCAL,town,keeper,offer,A,100,true,take));
        assert hand[0]==100 && market.treasury()==102 && keeper.haggles.get(A).shares==1 && book.revision==1;
        System.out.println("PASS itemised shop proposal, character, keeper, identity, price, clock and authority checks, one real debit and stale replay refused");
        TownHaggle.memory(keeper,B,8).shares=9;
        refused(()->ShopOffer.quote(LOCAL,A,keeper,100,market.treasury()));
        TownHaggle.memory(guest,B,8).shares=1;
        ResidentAccounts.dividend(town.settlement,keeper,175);
        var own=ShopOffer.positions(town,A,p->p==keeper?"Sprig":"Guest");
        assert own.size()==1;
        assert own.getFirst().ready()==1 && own.getFirst().accrued()==75;
        assert own.getFirst().details().contains("75 hundredths");
        assert ShopOffer.positions(town,B,p->"Booth").size()==2;
        assert ShopOffer.positions(town,W,p->"Booth").isEmpty();
        var visit=new TradingDesk.Visit(null,own,0);
        var view=TradingDesk.view(book,"p"+A,0,"Ash",0,List.of(),0,false,"",visit);
        var packet=TradingDesk.read(view.encode());
        assert packet.visit().rights().equals(own) && !view.encode().contains(B.toString());
        var house=TradingDesk.view(book,HouseBooks.key(A),0,"Ash",0,List.of(),0,true,"",visit);
        assert house.visit().rights().isEmpty() && !house.encode().contains("Sprig");
        assert !book.bulletin().contains("Sprig") && !book.bulletin().contains("haggles");
        assert hand[0]+market.treasury()+CounterEscrow.custody(town)==202;
        System.out.println("PASS ten-right limit, exact paid and pending interest, personal portfolio and house and public separation");
    }
}
