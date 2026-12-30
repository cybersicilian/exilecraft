package com.cybersicilian.exile_commons.world;

import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * The shop a specialist's body keeps ({@link ResidentBodies}): the same {@link TownShop} stall a
 * {@link TownspersonEntity} keeps, served through a vanilla {@link Merchant} that stands beside the body, so the
 * pack's one-click shop window works on it. One customer at a time; the window closes when the body dies or the
 * customer walks away.
 */
final class BodyMerchant implements Merchant, com.cybersicilian.exile_core.skills.StallTrial.Keeper {
    @Override public Mob exile$keeper() { return body; }

    private static final double REACH = 8;
    private static final Map<UUID, BodyMerchant> OPEN = new java.util.concurrent.ConcurrentHashMap<>();

    private final ServerLevel level;
    private final Mob body;
    @Nullable private Player customer;
    @Nullable private TownShop.Stall stall;

    private BodyMerchant(ServerLevel level, Mob body) {
        this.level = level;
        this.body = body;
    }

    /** Opens the body's shop for {@code player}; false when it has nothing to offer (closed) or serves someone else. */
    static boolean open(ServerLevel level, Mob body, Player player) {
        BodyMerchant m = OPEN.computeIfAbsent(body.getUUID(), id -> new BodyMerchant(level, body));
        if (m.customer != null && m.customer != player && m.getTradingPlayer() != null) return false;
        m.setTradingPlayer(player);
        if (m.getOffers().isEmpty()) {
            m.setTradingPlayer(null);
            return false;
        }
        m.openTradingScreen(player, body.getDisplayName(), 1);
        return true;
    }

    @Override public void setTradingPlayer(@Nullable Player player) {
        customer = player;
        if (player == null) {
            stall = null;
            OPEN.remove(body.getUUID(), this);
        } else {
            stall = TownShop.reopen(level, body.getUUID(), stall, player); // priced for this customer
        }
    }

    @Nullable @Override public Player getTradingPlayer() {
        if (customer != null && (!body.isAlive() || customer.distanceToSqr(body) > REACH * REACH)) return null;
        return customer;
    }

    @Override public MerchantOffers getOffers() {
        if (stall == null) stall = TownShop.open(level, body.getUUID(), customer);
        else if (customer != null) TownShop.check(level, body.getUUID(), stall);   // what storage can move right now
        return stall.offers();
    }

    @Override public void overrideOffers(MerchantOffers offers) {}

    @Override public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (stall != null) TownShop.settle(level, body.getUUID(), stall, offer, customer);
    }

    @Override public void notifyTradeUpdated(ItemStack stack) {}

    @Override public int getVillagerXp() { return 0; }

    @Override public void overrideXp(int xp) {}

    @Override public boolean showProgressBar() { return false; }

    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.ITEM_PICKUP; }

    @Override public boolean isClientSide() { return false; }
}
