package com.cybersicilian.exile_core.mixin.compat.supplementaries;

import com.cybersicilian.exile.rules.hunt.NearestColour;
import io.github.mortuusars.chalk.Config;
import io.github.mortuusars.chalk.world.item.MarkDrawable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chalk 2 stores all colours on one item. Read the stick or selected box slot before the white item tag. */
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.block.blocks.BlackboardBlock", remap = false)
abstract class BlackboardChalkMixin {
    @Inject(method = "getStackChalkColor(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/DyeColor;",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void exile$chalk(ItemStack stack, CallbackInfoReturnable<DyeColor> result) {
        if (!(stack.getItem() instanceof MarkDrawable chalk)) return;
        int color = chalk.getMarkDrawingColor(stack);
        if (color == -1) return; // Empty box. Keep the board's normal interaction.

        var palette = Config.Server.CHALK_COLORS;
        DyeColor exact = palette.inverse().get(color);
        if (exact != null) {
            result.setReturnValue(exact);
            return;
        }

        // Mixed chalk needs a board colour. Reserve black (the eraser) for a deliberate black stick.
        long best = Long.MAX_VALUE;
        DyeColor closest = DyeColor.WHITE;
        for (var entry : palette.entrySet()) {
            if (entry.getKey() == DyeColor.BLACK) continue;
            long distance = NearestColour.distance(color, entry.getValue());
            if (distance < best) {
                closest = entry.getKey();
                best = distance;
            }
        }
        result.setReturnValue(closest);
    }
}
