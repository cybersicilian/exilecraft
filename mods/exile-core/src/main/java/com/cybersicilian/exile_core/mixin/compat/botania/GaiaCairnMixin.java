package com.cybersicilian.exile_core.mixin.compat.botania;

import com.cybersicilian.exile_core.crafting.StarAura;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only replace the focus. Botania still checks players, pylons, floor, headroom and concurrent fights. */
@Mixin(targets = "vazkii.botania.common.entity.GaiaGuardianEntity", remap = false)
abstract class GaiaCairnMixin {
    @Shadow private BlockPos source;

    @Redirect(method = "validateArena", at = @At(value = "CONSTANT",
            args = "classValue=net.minecraft.world.level.block.entity.BeaconBlockEntity"))
    private static boolean exile$focus(Object candidate, Class<?> type) {
        return candidate instanceof BlockEntity be && be.getLevel() != null
                && StarAura.active(be.getLevel(), be.getBlockPos());
    }

    @Unique
    private static boolean exile$cup(BlockPos center, BlockPos pos) {
        return pos.getY() == center.getY() && Math.abs(pos.getX()-center.getX()) == 1
                && Math.abs(pos.getZ()-center.getZ()) == 1;
    }

    @Inject(method = "checkArena", at = @At("RETURN"))
    private static void exile$allowCairn(Level level, BlockPos center, CallbackInfoReturnable<List<BlockPos>> result) {
        if (StarAura.active(level,center))
            result.getReturnValue().removeIf(pos -> center.equals(pos) || exile$cup(center,pos));
    }

    @Redirect(method = "smashBlocksAround", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z", ordinal = 1))
    private boolean exile$protectCairn(Level level, BlockPos pos, boolean drop) {
        if ((source.equals(pos) || exile$cup(source,pos)) && StarAura.active(level,source)) return false;
        return level.destroyBlock(pos,drop);
    }
}
