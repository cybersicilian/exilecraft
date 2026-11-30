package com.cybersicilian.exile.compat.mixin.numismatics;

import dev.ithundxr.createnumismatics.content.backend.Coin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets {@link CoinMixin} revalue Numismatics' denominations in copper (#507). */
@Mixin(value = Coin.class, remap = false)
public interface CoinAccessor {
    @Mutable
    @Accessor("value")
    void exile_compat$setValue(int value);
}
