package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brush and webs don't hold a thick skin ({@link BoonVerbs#THICK_SKIN}); powder snow still does. */
@Mixin(Player.class)
abstract class ThickSkinMixin {
    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void exile$thickSkin(BlockState state, Vec3 slowing, CallbackInfo ci) {
        if (!state.is(Blocks.POWDER_SNOW) && Characters.has((Player) (Object) this, BoonVerbs.THICK_SKIN)) ci.cancel();
    }
}
