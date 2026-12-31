package com.cybersicilian.exile_core.mixin.compat.draconicevolution.client;

import java.math.BigInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read the core at full precision without changing what connected computers see. */
@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.lib.OPStorageOP", remap = false)
public interface CoreStorageView {
    @Invoker("getStoredBig") BigInteger exile$charge();
    @Invoker("getMaxOPStored") long exile$limit();
}
