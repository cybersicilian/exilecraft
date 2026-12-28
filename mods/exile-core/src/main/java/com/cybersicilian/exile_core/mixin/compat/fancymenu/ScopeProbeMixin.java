package com.cybersicilian.exile_core.mixin.compat.fancymenu;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.lang.ref.Reference;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Only the temporary lookup key in synchronized resolve. Never reuse a queue-registered map key. */
@Mixin(targets = "de.keksuccino.fancymenu.customization.element.elements.button.custombutton.LayerScopedTemplateCache", remap = false)
abstract class ScopeProbeMixin {
    @Unique private Reference<?> exile$probe;

    @WrapOperation(method = "resolve", require = 0, allow = 1,
            at = @At(value = "NEW", target = "(Ljava/lang/Object;)Lde/keksuccino/fancymenu/customization/element/elements/button/custombutton/LayerScopedTemplateCache$IdentityWeakReference;"))
    @Coerce private Object exile$scopeProbe(Object scope, Operation<Object> original) {
        var previous = exile$probe;
        if (scope != null && previous != null && previous.get() == scope) return previous;
        Object key = original.call(scope);
        exile$probe = (Reference<?>) key;
        return key;
    }
}
