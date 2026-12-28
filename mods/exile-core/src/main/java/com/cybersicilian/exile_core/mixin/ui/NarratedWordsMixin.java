package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_core.ui.client.DisplayWords;
import net.minecraft.client.GameNarrator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Narration bypasses visual layout. Change only the string sent to the speech engine. */
@Mixin(GameNarrator.class)
public abstract class NarratedWordsMixin {
    @ModifyArg(method = {"say", "sayChat", "sayNow(Ljava/lang/String;)V", "updateNarratorStatus"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/text2speech/Narrator;say(Ljava/lang/String;Z)V"),
            index = 0)
    private String exile$narratedWords(String text) {
        return BeadText.readable(DisplayWords.render(text));
    }
}
