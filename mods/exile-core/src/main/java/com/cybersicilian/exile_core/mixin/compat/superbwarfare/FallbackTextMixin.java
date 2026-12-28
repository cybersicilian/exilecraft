package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.client.perf.SharedText;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Only share strings at publication on the apply thread. Keep the prepared English components and direction. */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.client.language.ClientLanguageGetter$onResourcePackReload$1", remap = false)
abstract class FallbackTextMixin {
    @ModifyArg(method = "apply(Lnet/minecraft/client/resources/language/ClientLanguage;"
            + "Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At(value = "INVOKE", target = "Lcom/atsuishio/superbwarfare/client/language/ClientLanguageGetter;"
                    + "setEN_US(Lnet/minecraft/client/resources/language/ClientLanguage;)V"),
            index = 0, require = 0, allow = 1)
    private ClientLanguage exile$shareEnglish(ClientLanguage english) {
        var active = Language.getInstance();
        if (active.getClass() != ClientLanguage.class || english.getClass() != ClientLanguage.class
                || !(english instanceof ClientLanguageAccess access)) return english;

        var original = english.getLanguageData();
        var text = SharedText.snapshot(active.getLanguageData(), original);
        return text == original ? english
                : ClientLanguageAccess.exile$create(text, english.isDefaultRightToLeft(), access.exile$components());
    }
}
