package com.cybersicilian.exile.compat.mixin.dataanchor;

import com.bawnorton.mixinsquared.TargetHandler;
import dev.corgitaco.dataanchor.data.registry.TrackedDataRegistries;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Data Anchor looks up every ticking block entity a second time, every tick on both sides, to tick the data mods tied
 * to it (3.0% of the server thread and 1.7% of the render thread, 17 Dec 2026). No mod in the pack ties any to a block
 * entity (Enhanced Celestials uses levels), so while none is registered the lookup is skipped.
 */
@Mixin(value = Level.class, priority = 1500)
public abstract class BlockEntityDataUnusedMixin {
    @TargetHandler(mixin = "dev.corgitaco.dataanchor.mixin.LevelMixin", name = "dataAnchor$onTickBlockEntitiesEnd")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile_compat$noneRegistered(CallbackInfo ci) {
        if (TrackedDataRegistries.BLOCK_ENTITY.factories().isEmpty()) ci.cancel();
    }
}
