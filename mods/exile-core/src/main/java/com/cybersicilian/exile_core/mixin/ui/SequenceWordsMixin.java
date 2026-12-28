package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.DisplayWords;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Some mod widgets construct styled runs directly, skipping component layout. */
@Mixin(FormattedCharSequence.class)
public interface SequenceWordsMixin {
    @ModifyVariable(method = {"forward", "backward"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String exile$sequenceWords(String text) {
        return DisplayWords.render(text);
    }
}
