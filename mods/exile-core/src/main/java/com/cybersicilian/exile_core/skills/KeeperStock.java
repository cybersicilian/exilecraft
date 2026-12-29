package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;

/** A keeper saves the last sale of the most valuable line for their patron.
 * Keep the patron on the keeper, never change prices, supply, restock or demand. */
public interface KeeperStock {
    void exile$keepFor(Merchant merchant, Mob keeper);

    static boolean patron(ServerPlayer customer, Mob keeper) {
        var data = PerkAction.state(keeper);
        return PerkAction.active(keeper, "reserved") && data.hasUUID("patron") && data.getUUID("patron").equals(customer.getUUID())
                && FeatKit.feat(customer, "good_tipper");
    }

    static boolean reserve(ServerPlayer p, Mob keeper, Merchant merchant) {
        if (patron(p, keeper) || PerkAction.active(keeper, "reserved") || best(merchant) == null || !Purse.pay(p, 1))
            return false;
        PerkAction.state(keeper).putUUID("patron", p.getUUID());
        PerkAction.start(keeper, "reserved", 24000);
        return true;
    }

    private static MerchantOffer best(Merchant trader) {
        return trader.getOffers().stream().filter(o -> !ShopPrice.buysFromPlayer(o) && !o.isOutOfStock())
                .max(Comparator.comparingLong(ShopPrice::coins)).orElse(null);
    }

    static void opening(Merchant trader) {
        if (!(trader instanceof Mob keeper) || !PerkAction.active(keeper, "reserved")) return;
        // An earlier customer may have left one sale. Recompute with the full stock visible.
        for (var line : trader.getOffers()) if (line instanceof KeeperStock held) held.exile$keepFor(null, null);
        MerchantOffer offer = best(trader);
        if (offer instanceof KeeperStock line) line.exile$keepFor(trader, keeper);
    }

    static boolean held(Merchant trader, Mob keeper) {
        return trader.getTradingPlayer() instanceof ServerPlayer buyer
                && PerkAction.active(keeper, "reserved") && !patron(buyer, keeper);
    }
}
