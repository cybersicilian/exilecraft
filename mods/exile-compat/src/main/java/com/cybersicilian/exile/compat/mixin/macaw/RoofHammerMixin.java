package com.cybersicilian.exile.compat.mixin.macaw;

import com.cybersicilian.exile.compat.shapehammer.ShapeHammers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Macaw's Roofs' roofs, roof tops, glass roofs, awnings and rain gutters change shape under any shape hammer, not only
 * the cut roofing hammer (#1365, {@link ShapeHammers}). Each {@code useItemOn} compares the held item with
 * {@code ItemInit.ROOFING_HAMMER.get()} (mcwroofs 2.3.2); the value of that {@code get()} becomes the held item when
 * both are in {@code #exile_core:shape_hammers}.
 */
@Pseudo
@Mixin(targets = {"com.mcwroofs.kikoz.objects.roofs.RoofBlock", "com.mcwroofs.kikoz.objects.roofs.RoofTopNew",
        "com.mcwroofs.kikoz.objects.roofs.RoofGlass", "com.mcwroofs.kikoz.objects.roofs.AwningBlock",
        "com.mcwroofs.kikoz.objects.gutters.RainGutter"}, remap = false)
public abstract class RoofHammerMixin {
    @ModifyExpressionValue(method = "useItemOn", remap = false, require = 0, expect = 0,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/neoforged/neoforge/registries/DeferredItem;get()Ljava/lang/Object;"))
    private Object exile_compat$anyShapeHammer(Object expected, @Local(argsOnly = true) ItemStack held) {
        return ShapeHammers.standIn(expected, held);
    }
}
