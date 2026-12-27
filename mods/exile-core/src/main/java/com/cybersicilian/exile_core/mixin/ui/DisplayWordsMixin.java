package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.DisplayWords;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The common formatted layout path for Font, StringSplitter and component visual order.
 * Leave raw strings, registry lookups, component serialization and commands alone. */
@Mixin(StringDecomposer.class)
public abstract class DisplayWordsMixin {
    @ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;"
            + "Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String exile$displayWords(String text) {
        return DisplayWords.render(text);
    }
}
