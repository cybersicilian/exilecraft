package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_core.ui.client.DisplayWords;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.chat.Style;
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

    /** Dark ledger ink and tinted prices would multiply away the gems' colours. Only
     * the icon takes white ink. Leave the surrounding count and its style alone. */
    @ModifyVariable(method = "feedChar", at = @At("HEAD"), argsOnly = true)
    private static Style exile$beadInk(Style style, @Local(argsOnly = true) char character) {
        return BeadText.isIcon(character) ? style.withColor(0xFFFFFF).withFont(Style.DEFAULT_FONT) : style;
    }
}
