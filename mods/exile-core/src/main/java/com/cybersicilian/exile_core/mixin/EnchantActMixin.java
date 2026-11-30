package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.SkillActs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enchanting at a table trains Enchanting (#548). The vanilla table and Apothic Enchanting's both report the enchant
 * through {@code Player.onEnchantmentPerformed}; NeoForge has no event for it.
 */
@Mixin(Player.class)
abstract class EnchantActMixin {
    @Inject(method = "onEnchantmentPerformed(Lnet/minecraft/world/item/ItemStack;I)V", at = @At("HEAD"))
    private void exile$enchantAct(ItemStack enchanted, int levels, CallbackInfo ci) {
        SkillActs.enchanted((Player) (Object) this, enchanted, levels);
    }
}
