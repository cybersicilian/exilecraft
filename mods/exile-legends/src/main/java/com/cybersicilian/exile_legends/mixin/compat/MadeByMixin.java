package com.cybersicilian.exile_legends.mixin.compat;

import com.cybersicilian.exile_legends.storied.StoriedEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A skilled maker signs what they make anywhere, not only in the crafting grid (#3049): every station that hands a
 * player a result calls {@code onCraftedBy}, which NeoForge's crafting event does not cover ({@link
 * StoriedEvents#craftedBy}). Minecraft's own class, so it sits at the top of {@code mixin.compat} and always applies.
 */
@Mixin(ItemStack.class)
public abstract class MadeByMixin {
    @Inject(method = "onCraftedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;I)V", at = @At("HEAD"))
    private void exile_legends$madeBy(Level level, Player player, int amount, CallbackInfo ci) {
        if (!level.isClientSide()) StoriedEvents.craftedBy((ItemStack) (Object) this, player);
    }
}
