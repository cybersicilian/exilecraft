package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.FilterMode;
import com.simibubi.create.content.logistics.filter.AbstractFilterMenu;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.PackageFilterMenu;
import com.simibubi.create.foundation.gui.menu.HeldItemGhostItemMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractFilterMenu.class, remap = false)
public abstract class FilterTabsMixin extends HeldItemGhostItemMenu {
    protected FilterTabsMixin(MenuType<?> type, int id, Inventory inventory, ItemStack stack) {
        super(type, id, inventory, stack);
    }

    /** PackageFilterMenu calls super.saveData with zero slots. It must not erase the saved Items tab. */
    @Inject(method = "saveData(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void exile$keepList(ItemStack stack, CallbackInfo ci) {
        if ((Object) this instanceof PackageFilterMenu) ci.cancel();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer server) || player.containerMenu != this || !stillValid(player)
                || !getCarried().isEmpty() || contentHolder != player.getMainHandItem()) return false;
        FilterMode next = FilterMode.forButton(contentHolder, button);
        if (next == null || next == FilterMode.of(contentHolder)) return false;
        server.closeContainer(); // Create writes the outgoing editor to the held stack on removal.
        if (server.getMainHandItem() != contentHolder || !next.select(contentHolder)) return false;
        server.getInventory().setChanged();
        server.openMenu((FilterItem) contentHolder.getItem(), buf -> ItemStack.STREAM_CODEC.encode(buf, contentHolder));
        return true;
    }
}
