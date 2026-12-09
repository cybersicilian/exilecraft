package com.cybersicilian.exile_core.mixin.compat.botania;

import com.cybersicilian.exile_core.compat.MachineRuns;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A generating flower's first run (#2499, ledger {@code mechanic:garden_flower_xp}): the first mana it makes pays the
 * player who planted it once, through {@link MachineRuns#worked} under {@code exile_core:first_run/botania/<flower>}.
 * {@code machine_xp/botania.json} names the flowers (planting them pays nothing there) and {@code recipe_skills/botania.json}
 * makes that first run train Arcana. Once nothing is left to pay, the flower stops asking. Applied only with Botania
 * ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "vazkii.botania.api.block_entity.GeneratingFlowerBlockEntity", remap = false)
abstract class FlowerFirstRunMixin {
    @Unique
    private boolean exile$settled;

    @Inject(method = "addMana(I)V", at = @At("HEAD"))
    private void exile$firstRun(int mana, CallbackInfo ci) {
        if (exile$settled || mana <= 0) return;
        exile$settled = MachineRuns.worked((BlockEntity) (Object) this);
    }
}
