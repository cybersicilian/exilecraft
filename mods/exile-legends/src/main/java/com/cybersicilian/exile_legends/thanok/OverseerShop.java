package com.cybersicilian.exile_legends.thanok;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * A factor's counter (#3460): the overseers' shop, kept by an {@link OverseerEntity} of the factor's kind in the
 * Pithead's weigh house and the Gilded Hall. It is a vanilla {@link Merchant} standing beside the factor, so the
 * pack's one-click shop window works on it; its offers are the factor's own for the day ({@link OverseerEntity#wares}),
 * so what one customer buys is gone for the next. One customer at a time; the window closes when the factor dies,
 * leaves, or the customer walks away.
 */
final class OverseerShop implements Merchant {
    private static final double REACH = 8;
    private static final Map<UUID, OverseerShop> OPEN = new ConcurrentHashMap<>();

    private final OverseerEntity keeper;
    @Nullable private Player customer;

    private OverseerShop(OverseerEntity keeper) {
        this.keeper = keeper;
    }

    /** Opens the factor's counter for {@code player}; false when it has nothing to sell or serves someone else. */
    static boolean open(OverseerEntity keeper, ServerPlayer player) {
        OverseerShop shop = OPEN.computeIfAbsent(keeper.getUUID(), id -> new OverseerShop(keeper));
        Player serving = shop.getTradingPlayer();
        if (serving != null && serving != player) return false;
        if (keeper.wares().isEmpty()) {
            shop.setTradingPlayer(null);
            return false;
        }
        shop.setTradingPlayer(player);
        shop.openTradingScreen(player, keeper.getDisplayName(), 1);
        return true;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        customer = player;
        if (player == null) OPEN.remove(keeper.getUUID(), this);
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        if (customer != null && (!keeper.isAlive() || keeper.routed()
                || customer.distanceToSqr(keeper) > REACH * REACH)) {
            return null;
        }
        return customer;
    }

    @Override
    public MerchantOffers getOffers() {
        return keeper.wares();
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.ITEM_PICKUP;
    }

    @Override
    public boolean isClientSide() {
        return false;
    }
}
