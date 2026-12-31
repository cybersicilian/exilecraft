package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.MeasuredTranslation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Consumer;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Let vanilla split, style and cache the adjusted template, with no change to the source component. */
@Mixin(TranslatableContents.class)
abstract class MeasuredComponentMixin {
    @WrapOperation(method = "decompose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/contents/TranslatableContents;decomposeTemplate(Ljava/lang/String;Ljava/util/function/Consumer;)V"))
    private void exile$measure(TranslatableContents self, String template, Consumer<FormattedText> sink, Operation<Void> original) {
        var display = MeasuredTranslation.convert(self.getKey(), template, self.getArgs());
        if (display == null) original.call(self, template, sink);
        else original.call(new TranslatableContents(self.getKey(), self.getFallback(), display.arguments()), display.template(), sink);
    }
}
