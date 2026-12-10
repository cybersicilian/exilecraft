package com.cybersicilian.exile.compat.mixin.macaw;

import com.cybersicilian.exile.compat.shapehammer.ShapeHammers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Macaw's Windows' connected and gothic windows cycle their parts under any shape hammer, not only the cut window
 * hammer (#1365, {@link ShapeHammers}); connected windows still take shears too. Each {@code useItemOn} compares the
 * held item with {@code ItemInit.HAMMER.get()} (mcwwindows 2.4.2); the value of that {@code get()} becomes the held
 * item when both are in {@code #exile_core:shape_hammers}.
 */
@Pseudo
@Mixin(targets = {"com.mcwwindows.kikoz.objects.ConnectedWindow", "com.mcwwindows.kikoz.objects.GothicWindow"},
        remap = false)
public abstract class WindowHammerMixin {
    @ModifyExpressionValue(method = "useItemOn", remap = false, require = 0, expect = 0,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/neoforged/neoforge/registries/DeferredItem;get()Ljava/lang/Object;"))
    private Object exile_compat$anyShapeHammer(Object expected, @Local(argsOnly = true) ItemStack held) {
        return ShapeHammers.standIn(expected, held);
    }
}
