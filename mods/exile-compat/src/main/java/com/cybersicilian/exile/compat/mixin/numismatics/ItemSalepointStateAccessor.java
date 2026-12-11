package com.cybersicilian.exile.compat.mixin.numismatics;

import dev.ithundxr.createnumismatics.content.salepoint.states.ItemSalepointState;
import net.minecraft.world.SimpleContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes a Salepoint's item buffer so the town can buy stocked wares from it (#3283). */
@Mixin(value = ItemSalepointState.class, remap = false)
public interface ItemSalepointStateAccessor {
    @Accessor("buffer")
    SimpleContainer exile_compat$buffer();
}
