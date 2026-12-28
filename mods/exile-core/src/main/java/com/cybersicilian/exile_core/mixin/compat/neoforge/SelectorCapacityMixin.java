package com.cybersicilian.exile_core.mixin.compat.neoforge;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.world.level.block.state.BlockState;
import java.util.BitSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Only adjust the initial backing arrays. Keep the original map, predicates and per-state BitSets. */
@Mixin(value = MultiPartBakedModel.class, remap = false)
abstract class SelectorCapacityMixin {
    @Redirect(method = "<init>(Ljava/util/List;)V", require = 0, allow = 1,
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/Reference2ObjectOpenHashMap;"))
    private Reference2ObjectOpenHashMap<BlockState, BitSet> exile$smallSelectors() {
        return new Reference2ObjectOpenHashMap<>(4);
    }
}
