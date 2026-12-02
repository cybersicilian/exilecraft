package com.cybersicilian.exile.compat.mixin.dustydecorations;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Dusty Decorations 2.3.2's scattered papers and fishing lures roll a texture from 0 to 4 when placed, on a property that
 * holds 0 to 3, so one placement in five crashed the server: ours died building the Foundry's labyrinth (2 Dec 2026).
 * They roll 0 to 3. Targets named by string: no Dusty Decorations jar at compile time.
 */
@Mixin(targets = {"net.mhaks.dustydecorations.block.custom.ScatteredPapersBlock",
        "net.mhaks.dustydecorations.block.custom.FishingLuresBlock"}, remap = false)
abstract class TextureRollMixin {
    @ModifyConstant(method = "onPlace", constant = @Constant(intValue = 5))
    private int exile_compat$fourTextures(int five) {
        return 4;
    }
}
