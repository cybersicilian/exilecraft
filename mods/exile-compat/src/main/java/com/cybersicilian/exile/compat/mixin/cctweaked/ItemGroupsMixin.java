package com.cybersicilian.exile.compat.mixin.cctweaked;

import com.cybersicilian.exile.compat.cctweaked.TabsOnDemand;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Builds the creative tabs the first time a computer asks which tabs an item is in, in place of CC: Tweaked's build at
 * server start ({@link StartupTabsMixin}, #968). Pinned against CC: Tweaked 1.21.1-1.122.0
 * ({@code ItemDetails.getItemGroups}).
 */
@Mixin(targets = "dan200.computercraft.shared.details.ItemDetails", remap = false)
abstract class ItemGroupsMixin {
    @Inject(method = "getItemGroups", at = @At("HEAD"))
    private static void exile_compat$buildTabs(ItemStack stack, CallbackInfoReturnable<List<Map<String, Object>>> cir) {
        TabsOnDemand.ensureBuilt();
    }
}
