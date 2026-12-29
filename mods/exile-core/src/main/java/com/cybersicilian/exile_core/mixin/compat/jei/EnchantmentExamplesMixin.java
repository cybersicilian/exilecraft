package com.cybersicilian.exile_core.mixin.compat.jei;

import com.cybersicilian.exile_core.compat.jei.EnchantmentExamples;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** UEI 1.6.0 distributes examples over a configurable number of slots. Compact them before it counts. */
@Pseudo
@Mixin(targets = "io.github.suel_ki.uei.client.scroll.EnchantmentScrollContent", remap = false)
abstract class EnchantmentExamplesMixin {
    @ModifyExpressionValue(method = "batchApplicableItems", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"), require = 1, allow = 1)
    private static List<ItemStack> exile$examples(List<ItemStack> examples) {
        return EnchantmentExamples.visible(examples);
    }
}
