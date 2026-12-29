package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
@Mixin(Player.class)
public abstract class SteadyEdgeMixin {
    @Inject(method = "isStayingOnGroundSurface", at = @At("RETURN"), cancellable = true)
    private void exile$steady(CallbackInfoReturnable<Boolean> result) {
        Player p = (Player) (Object) this;
        if (result.getReturnValue() || p.isPassenger())
            return;
        var s = p.getBlockStateOn();
        if (Characters.has(p, "cliff_sitter") && p.getDeltaMovement().horizontalDistanceSqr() < .001
                || Characters.has(p, "rope_walker")
                        && (s.is(BlockTags.FENCES) || s.is(Blocks.CHAIN) || s.toString().contains("rope"))
                || Characters.has(p, "beam_walker")
                        && (s.is(Blocks.SCAFFOLDING) || s.is(BlockTags.LOGS) || s.toString().contains("beam"))
                || Characters.has(p, "roof_runner")
                        && (s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS)
                                || s.toString().matches(".*(tile|thatch|roof).*")))
            result.setReturnValue(true);
    }
}
