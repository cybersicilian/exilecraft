package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.DisplayWords;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Once styles have been collected, catch words split across differently styled components. */
@Mixin(FormattedBidiReorder.class)
public abstract class VisualOrderWordsMixin {
    @ModifyVariable(method = "shape", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String exile$joinedWords(String text) {
        return DisplayWords.render(text);
    }
}
