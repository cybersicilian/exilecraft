package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.VanityContainer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The creative inventory tab lays out every inventory-menu slot by index, which would put the vanity slots over the
 * hotbar. They are left out there (creative has no room for them; the survival inventory is where they live).
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeVanityMixin {
    @Inject(method = "selectTab", at = @At("TAIL"))
    private void exile$hideVanity(CreativeModeTab tab, CallbackInfo ci) {
        ((AbstractContainerScreen<?>) (Object) this).getMenu().slots.removeIf(s -> s.container instanceof VanityContainer);
    }
}
