package com.cybersicilian.exile_core.mixin.compat.sable;

import com.cybersicilian.exile_core.client.perf.PhysicsRows;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Sable 2.0.6 reads its row afresh for every property write. Run after its BlockStateMixin. */
@Mixin(value = BlockState.class, priority = 1500, remap = false)
abstract class SharedPhysicsMixin {
    @Accessor("sable$properties") public abstract void exile$setPhysicsRow(Object[] row);

    @Redirect(method = "sable$applyPropertySet", require = 1, allow = 1,
            at = @At(value = "FIELD", args = "array=set",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;sable$properties:[Ljava/lang/Object;"))
    private void exile$writePhysics(Object[] prior, int slot, Object value) {
        exile$setPhysicsRow(PhysicsRows.updated(prior, slot, value));
    }
}
