package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.CounterCredit;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_core.skills.TradePerks;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.trading.MerchantOffer;

/** A credit sale uses the customer's current stall. The town receives spendable beads only upon repayment. */
final class TownCredit implements CounterCredit.Ledger {
    private final BooleanSupplier local;
    TownCredit() { this(CountingHouse::local); }
    TownCredit(BooleanSupplier local) { this.local = local; }
    @Override public boolean writable() { return local.getAsBoolean(); }
    @Override public boolean handles(Mob seller) { return seller instanceof TownspersonEntity; }

    @Override public boolean serves(ServerPlayer p, Mob seller) {
        if (!writable() || Purse.free(p) || !(seller instanceof TownspersonEntity keeper) || keeper.level() != p.serverLevel()
                || keeper.isBound() || keeper.refusesTalk(p.serverLevel(), p)) return false;
        var local = SettlementData.get(p.server).resident(keeper.getUUID()).orElse(null);
        return local != null && !TownShop.closed(p.serverLevel(), local.town(), local.person())
                && TownShops.open(p.serverLevel(), local.town(), keeper.getUUID())
                && (TradePerks.serves(p, keeper.getUUID()) || Regard.trades(local.person().relationship(Characters.id(p))));
    }

    @Override public UUID supply(ServerPlayer p, Mob seller, MerchantOffer offer, long garnets) {
        if (!(seller instanceof TownspersonEntity keeper) || keeper.getTradingPlayer() != p
                || !serves(p, keeper) || garnets <= 0) return null;
        var level = p.serverLevel();
        var town = keeper.town(level).orElse(null);
        var stall = keeper.stall();
        if (town == null || stall == null || !stall.offers().contains(offer)) return null;
        TownShop.check(level, keeper.getUUID(), stall);
        if (offer.isOutOfStock()) return null;
        var s = town.settlement;
        var ware = stall.wares().get(offer);
        var lot = stall.lots().get(offer);
        if (ware != null) {
            if (ware.bought() || ware.copper() != garnets) return null;
            town.rollWares(s.day);
            town.waresSold.merge(ware.key(), 1, Integer::sum);
        } else {
            if (lot == null || lot.side() != ShopLots.Side.SELLS || lot.copper() != garnets) return null;
            TownStock.sellFrom(level, town, keeper.getUUID(), lot.commodity(), lot.units());
            s.market.addStock(lot.commodity(), -lot.units());
            PriceBook.traded(p.server, s, lot.commodity(), lot.units());
        }
        offer.increaseUses();
        SettlementData.get(p.server).setDirty();
        return s.id;
    }

    @Override public boolean collect(ServerPlayer p, UUID origin, UUID seller, long garnets) {
        if (!writable() || Purse.free(p) || p.isSpectator()) return false;
        var data = SettlementData.get(p.server);
        var town = data.town(origin).orElse(null);
        if (town == null || garnets <= 0 || town.settlement.market.treasury() > Long.MAX_VALUE - garnets) return false;
        if (!Purse.pay(p, garnets)) return false;
        var s = town.settlement;
        s.market.addTreasury(garnets);
        s.person(seller).ifPresent(keeper -> {
            ShopFronts.sold(s, keeper, garnets);
            TownShop.credit(keeper, Characters.id(p), garnets, false);
        });
        data.setDirty();
        return true;
    }
}
