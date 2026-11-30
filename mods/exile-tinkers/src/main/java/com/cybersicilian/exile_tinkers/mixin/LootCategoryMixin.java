package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.bridge.BridgeTables;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Resolves a Tinkers tool's Apotheosis loot category from the bridge's own table
 * ({@code exile_tinkers/bridge/categories.json}) before Apotheosis' predicates run. Apotheosis' predicates read
 * vanilla item classes and abilities, which Tinkers tools lack (a bow is not a BowItem, a javelin not a
 * TridentItem), and its item data map is attached only after reload listeners finish, so affix loot entries for
 * Tinkers gear would fail validation on first load without this.
 */
@Mixin(value = LootCategory.class, remap = false)
abstract class LootCategoryMixin {
    @Inject(method = "forItem", at = @At("HEAD"), cancellable = true)
    private static void exile_tinkers$bridgeCategory(ItemStack stack, CallbackInfoReturnable<LootCategory> cir) {
        LootCategory category = BridgeTables.category(stack);
        if (category != null) {
            cir.setReturnValue(category);
        }
    }
}
