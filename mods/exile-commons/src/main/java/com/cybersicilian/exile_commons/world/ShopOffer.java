package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.DeskStaff;
import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;
import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_commons.finance.TradingDesk;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.TradePerks;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static com.cybersicilian.exile_commons.finance.Exchange.require;
import static com.cybersicilian.exile_commons.world.SettlementData.Town;

/** The personal right sold by a keeper is not voting stock. Only an actual
 * Investor gesture can produce the server's one-use, non-transferable quote. */
record ShopOffer(Terms terms,ItemStack coin) {
    record Terms(UUID customer,UUID keeper,long price,int owned,int issued) {
        String review(String name) {
            return "Shop Receipts · "+name+"\nPay "+amount(price)+" from your hand. The town keeps it.\nYour share of this keeper’s gross sales "+
                owned+"% → "+(owned+1)+"% · "+(issued+1)+" of 10 sold.\n"+
                "Use an empty hand while crouching to collect whole beads. No votes, resale or refund. "+
                "No sales means no income. Payments end if the keeper dies.";
        }
    }
    static Terms quote(FinanceAccess access,UUID customer,Townsperson keeper,long price,long treasury) {
        access.requireSettlement();
        require(price>0,"Hold a gem bead the town accepts");
        Math.addExact(price,treasury);
        int issued=0;
        for(var claim:keeper.haggles.values()) {
            require(claim.shares>=0 && claim.shares<=10,"Invalid shop account");
            issued=Math.addExact(issued,claim.shares);
        }
        require(issued<10,"All ten shop rights have sold");
        var account=keeper.haggles.get(customer);
        return new Terms(customer,keeper.id,price,account==null?0:account.shares,issued);
    }

    /** This projection accepts only the requester's own claims. An unloaded
     * trader keeps the account. Names are a convenience and never an address. */
    static List<TradingDesk.ShopRight> positions(Town town,UUID owner,java.util.function.Function<Townsperson,String> name) {
        var rows=new ArrayList<TradingDesk.ShopRight>();
        for(var keeper:town.settlement.people) {
            var claim=keeper.haggles.get(owner);
            if(claim==null || claim.shares==0 && claim.hundredths==0) continue;
            long funded=claim.funded();
            rows.add(new TradingDesk.ShopRight(name.apply(keeper),claim.shares,funded,claim.hundredths-100*funded));
        }
        rows.sort(Comparator.comparingLong(TradingDesk.ShopRight::ready).reversed().thenComparing(TradingDesk.ShopRight::counter));
        return rows;
    }
    static String name(ServerPlayer player,Townsperson keeper) {
        var body=player.serverLevel().getEntity(keeper.id);
        String label=body==null?Objects.toString(keeper.profession,"Shopkeeper").replace('_',' '):body.getName().getString();
        label=label.strip().replaceAll("[\\p{Cntrl}§]","");
        return label.isBlank()?"Shopkeeper":label.substring(0,Math.min(label.length(),48));
    }
    static TradingDesk.Visit visit(ServerPlayer player,DeskNet.Window w,
            Exchange book) {
        Town town=SettlementData.get(player.server).town(w.town).orElseThrow(()->new IllegalArgumentException("Unknown branch"));
        require(Characters.id(player).equals(w.character) && w.account==0 && w.house==null,"Personal counter only");
        var rows=positions(town,w.character,keeper->name(player,keeper));
        var speaker=DeskStaff.greeting(book,w.speaker);
        return new TradingDesk.Visit(speaker,rows,w.purchase==null?0:w.purchase.terms.price());
    }
    static Townsperson contact(ServerPlayer player,Town town,UUID keeper) {
        var body=player.serverLevel().getEntity(keeper);
        require(player.isAlive() && !player.isSpectator() && Characters.created(player) &&
            NicheActs.real(player) && ExileSkills.has(player,TradePerks.INVESTOR),"Investor required");
        require(body!=null && body.isAlive() && player.canInteractWithEntity(body,0) &&
            player.hasLineOfSight(body) && TownShop.keeps(player.serverLevel(),keeper) &&
            !Settlement.SHUT.test(town.settlement),"Return to the open counter");
        return town.settlement.person(keeper).orElseThrow(()->new IllegalArgumentException("The keeper moved"));
    }
    static ShopOffer open(ServerPlayer player,Town town,Townsperson keeper) {
        require(contact(player,town,keeper.id)==keeper,"The keeper changed");
        var hand=player.getMainHandItem();
        var terms=quote(EconomyLink.financeAccess(),Characters.id(player),keeper,Purse.value(hand),town.settlement.market.treasury());
        return new ShopOffer(terms,hand.copyWithCount(1));
    }
    static void confirm(Terms quoted,Terms actual,boolean sameCoin) {
        require(sameCoin && quoted.equals(actual),"The shop, holder, bead or number sold changed. Review again.");
    }
    /** No client input can choose a customer, a keeper or the value of the hand. */
    static void settle(FinanceAccess access,Town town,Townsperson keeper,Terms terms,UUID customer,
                       long price,boolean sameCoin,Runnable takeOne) {
        var market=town.settlement.market;
        var actual=quote(access,customer,keeper,price,market.treasury());
        confirm(terms,actual,sameCoin);
        require(town.settlement.person(keeper.id).orElse(null)==keeper,"The keeper changed");
        long revision=Math.incrementExact(town.finance.revision);
        var account=TownHaggle.memory(keeper,terms.customer,town.settlement.day);
        takeOne.run();
        market.addTreasury(terms.price);
        account.shares++;
        town.finance.revision=revision;
    }
    void buy(ServerPlayer player,Town town) {
        var keeper=contact(player,town,terms.keeper);
        var hand=player.getMainHandItem();
        settle(EconomyLink.financeAccess(),town,keeper,terms,Characters.id(player),Purse.value(hand),
            ItemStack.isSameItemSameComponents(hand,coin),()->hand.shrink(1));
    }
}
