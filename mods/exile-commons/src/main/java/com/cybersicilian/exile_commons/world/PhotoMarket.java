package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A print commission is paid once from the resident town's treasury. */
public final class PhotoMarket {
    static final long PRICE = new Coins.Purse(0,1,0,0).totalCopper();
    private PhotoMarket() {}

    public static boolean sell(ServerPlayer p, TownspersonEntity buyer, ItemStack print) {
        if (print.isEmpty() || !CountingHouse.local() || p.isCreative() || p.isSpectator() || TownShop.shunned(p)
                || buyer.isBaby() || !buyer.isAlive() || buyer.isBound() || buyer.isSleeping()
                || buyer.isMigrating() || buyer.occupied() || !buyer.hasLineOfSight(p)) return false;
        var data = SettlementData.get(p.server);
        var resident = data.resident(buyer.getUUID()).orElse(null);
        if (resident == null || data.townAt(p.serverLevel(),buyer.blockPosition()).orElse(null) != resident.town()) return false;
        var market = resident.town().settlement.market;
        if (market.treasury() < PRICE || Purse.balance(p) > Long.MAX_VALUE-PRICE) return false;
        market.addTreasury(-PRICE);
        print.shrink(1);
        Purse.add(p,PRICE);
        data.setDirty();
        Cue.say(buyer,Component.literal("+"+BeadText.format(PRICE)));
        return true;
    }
}
