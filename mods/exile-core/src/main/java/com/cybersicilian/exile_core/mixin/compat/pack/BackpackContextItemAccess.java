package com.cybersicilian.exile_core.mixin.compat.pack;

import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which inventory handler and slot type a backpack context names (protected in Sophisticated). */
@Mixin(value = BackpackContext.Item.class, remap = false)
public interface BackpackContextItemAccess {
    @Accessor("handlerName")
    String exile$handlerName();

    @Accessor("identifier")
    String exile$identifier();
}
