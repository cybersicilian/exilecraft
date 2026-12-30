package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.shop.ShopCounter;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every trade menu gets the shop counter ({@link ShopCounter}): nine slots after vanilla's 39, on both sides so the
 * indices match, placed off screen (the shop screen moves them under its grid; a mod's own trade screen never shows
 * them). Vanilla's own shift-click ranges stop at slot 39, so they never reach the counter. Server side, closing the
 * window gives the counter back.
 */
@Mixin(MerchantMenu.class)
abstract class MerchantCounterMixin extends AbstractContainerMenu implements ShopCounter,
        com.cybersicilian.exile_core.skills.StallTrial.Counter {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final private Merchant trader;
    @Override public Merchant exile$trader() { return trader; }

    @Unique private SimpleContainer exile$counter;

    protected MerchantCounterMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V",
            at = @At("TAIL"))
    private void exile$addCounter(int id, Inventory inventory, Merchant trader, CallbackInfo ci) {
        if (inventory.player instanceof net.minecraft.server.level.ServerPlayer)
            com.cybersicilian.exile_core.skills.KeeperStock.opening(trader);
        exile$counter = new SimpleContainer(ShopCounter.SIZE);
        for (int i = 0; i < ShopCounter.SIZE; i++) addSlot(new Slot(exile$counter, i, -10_000, -10_000));
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void exile$giveBackCounter(Player player, CallbackInfo ci) {
        if (!player.level().isClientSide) ShopCounter.giveBack(player, exile$counter);
    }

    @Override
    public Container exile$counter() {
        return exile$counter;
    }
}
