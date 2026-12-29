package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.compat.superbwarfare.RelayInput;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Leave grid and battery transfer intact. The mod clamps generation to at least one FE/t (#3751). */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.block.entity.ChargingStationBlockEntity$Companion", remap = false)
abstract class RelayTickMixin {
    // Filter the input check only. Old food or fuel remains visible and recoverable in the menu.
    @ModifyExpressionValue(method = "serverTick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/atsuishio/superbwarfare/block/entity/ChargingStationBlockEntity;getItem(I)Lnet/minecraft/world/item/ItemStack;"),
            require = 1)
    private ItemStack exile_core$source(ItemStack stack) {
        return RelayInput.accepts(stack) ? stack : ItemStack.EMPTY;
    }

    // A previously lit burner can finish counting down without producing any new FE.
    @ModifyExpressionValue(method = "serverTick", at = @At(value = "FIELD",
            target = "Lcom/atsuishio/superbwarfare/block/entity/ChargingStationBlockEntity;CHARGE_SPEED:I"), require = 1)
    private int exile_core$burn(int speed) { return 0; }
}
