package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientLanguage.class)
public interface ClientLanguageAccess {
    @Accessor("componentStorage")
    Map<String, Component> exile$components();

    @Invoker("<init>")
    static ClientLanguage exile$create(Map<String, String> text, boolean rtl, Map<String, Component> components) {
        throw new AssertionError();
    }
}
