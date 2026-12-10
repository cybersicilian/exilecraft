package com.cybersicilian.exile_core.mixin.compat.moonlight;

import java.util.Optional;
import java.util.Set;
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
 * Leaves that have no item get no Moonlight leaves type (#1414, #3043). Moonlight takes every {@code *_leaves}
 * {@code LeavesBlock} outside a few ignored namespaces for a leaves type, and Immersive Weathering and Every Compat then
 * build a leaf pile and a hedge for each, whose loot tables and recipes name the leaves' item: for leaves that have
 * none, that is a load error each (218 in the 2026-12-09 boot). Two kinds of leaves are itemless:
 * <ul>
 *   <li>Dynamic Trees leaves, from any addon (Exile Core's species #812, dtquark, dtterralith): Moonlight skips only
 *       Dynamic Trees' own namespaces. Those leaves shed their primitive's pile instead ({@code LeafPileTwins}, #651).</li>
 *   <li>MineTorio's withered leaves, the pollution stage of the vanilla leaves, which are never an item.</li>
 * </ul>
 * Matched by class name, so this needs no compile dependency on either mod.
 */
@Mixin(value = LeavesTypeRegistry.class, remap = false)
abstract class DynamicLeavesTypeMixin {
    @Unique private static final Set<String> EXILE$ITEMLESS_LEAVES = Set.of(
            "com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock",
            "com.projectreddog.minetorio.pollution.WitheredLeavesBlock");

    @Inject(method = "detectTypeFromBlock", at = @At("HEAD"), cancellable = true)
    private void exile$skipDynamicLeaves(Block block, ResourceLocation id, CallbackInfoReturnable<Optional<LeavesType>> cir) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if (EXILE$ITEMLESS_LEAVES.contains(c.getName())) {
                cir.setReturnValue(Optional.empty());
                return;
            }
        }
    }
}
