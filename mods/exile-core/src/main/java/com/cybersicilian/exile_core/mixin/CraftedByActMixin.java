package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMakes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A result taken from a stonecutter or loom calls {@code onCraftedBy}, and neither fires NeoForge's crafting event:
 * Masonry and Dyeing read it here ({@link NicheMakes.craftedBy}).
 */
@Mixin(ItemStack.class)
public abstract class CraftedByActMixin {
    @Inject(method = "onCraftedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;I)V", at = @At("HEAD"))
    private void exile$craftedBy(Level level, Player player, int amount, CallbackInfo ci) {
        if (!level.isClientSide()) NicheMakes.craftedBy((ItemStack) (Object) this, player, amount);
    }
}
