package com.cybersicilian.exile_core.mixin.compat.moonlight;

import java.util.Optional;
import net.mehvahdjukaar.moonlight.api.set.leaves.LeavesType;
import net.mehvahdjukaar.moonlight.api.set.leaves.LeavesTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamic Trees' leaves get no Moonlight leaves type (#1414). Moonlight already skips Dynamic Trees' own namespaces,
 * but an addon's leaves (Exile Core's species, #812) sit under the addon's namespace next to its real wood, so Moonlight
 * took them for a leaves type and Immersive Weathering and Every Compat built leaf piles and hedges for leaves that
 * have no item (174 load errors). Those leaves shed their primitive's pile instead ({@code LeafPileTwins}, #651).
 * Dynamic Trees is matched by class name, so this needs no compile dependency on it.
 */
@Mixin(value = LeavesTypeRegistry.class, remap = false)
abstract class DynamicLeavesTypeMixin {
    @Unique private static final String EXILE$DYNAMIC_LEAVES = "com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock";

    @Inject(method = "detectTypeFromBlock", at = @At("HEAD"), cancellable = true)
    private void exile$skipDynamicLeaves(Block block, ResourceLocation id, CallbackInfoReturnable<Optional<LeavesType>> cir) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if (c.getName().equals(EXILE$DYNAMIC_LEAVES)) {
                cir.setReturnValue(Optional.empty());
                return;
            }
        }
    }
}
