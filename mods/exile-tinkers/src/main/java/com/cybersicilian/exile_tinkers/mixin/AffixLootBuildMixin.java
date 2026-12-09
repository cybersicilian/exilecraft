package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.bridge.TinkersBuilds;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Affix loot as Tinkers builds (#2503): the pack's affix loot entries name bare Tinkers items, so before Apotheosis puts
 * a rarity and affixes on one, it is built of the world tier's metal ({@link TinkersBuilds#built}). Every affixed item
 * Apotheosis makes passes here (chest and mob loot, gateways' rewards); anything already built goes through untouched.
 */
@Mixin(value = LootController.class, remap = false)
abstract class AffixLootBuildMixin {
    @ModifyVariable(
            method = "createLootItem(Lnet/minecraft/world/item/ItemStack;Ldev/shadowsoffire/apotheosis/loot/LootCategory;"
                    + "Ldev/shadowsoffire/apotheosis/loot/LootRarity;Ldev/shadowsoffire/apotheosis/tiers/GenContext;)"
                    + "Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), argsOnly = true)
    private static ItemStack exile_tinkers$build(ItemStack stack, ItemStack original, LootCategory category, LootRarity rarity,
                                                 GenContext context) {
        return TinkersBuilds.built(stack, context == null ? null : context.tier());
    }
}
