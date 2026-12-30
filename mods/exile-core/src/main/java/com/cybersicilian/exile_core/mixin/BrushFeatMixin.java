package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.entity.Entity.class)
public abstract class BrushFeatMixin {
    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void exile$brush(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.phys.Vec3 slow,
            CallbackInfo ci) {
        if (!((Object) this instanceof Player p))
            return;
        if (com.cybersicilian.exile_core.skills.OffMap.freeStride(p,state)) {
            ci.cancel();
            return;
        }
        if (state.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW) && Characters.has(p, "snowshoe")) {
            ci.cancel();
            return;
        }
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (Characters.has(p, "bog_foot") && p.getDeltaMovement().horizontalDistanceSqr() > .001
                        && name.matches(".*(bog|mud|quicksand).*")
                || Characters.has(p, "dune_walker") && name.endsWith("sand")
                || Characters.has(p, "burr_proof") && name.matches(".*(burr|bush|nettle|bramble|thorn|seed|sticker).*")
                || Characters.has(p, "double_jointed") && name.matches(".*(rope|web|cuff|stocks).*")
                || Characters.has(p, "thicket_slip") && !p.isSprinting() && name.matches(".*(vine|hedge|leaves).*"))
            ci.cancel();
    }
}
