package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class NettleHandMixin {
    // Suppress the plant's own sting, including mod plants that apply poison instead of contact damage.
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void exile$nettle(Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (!(entity instanceof Player p)) return;
        var state = (BlockState) (Object) this;
        if (!state.isAir() && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("nettle")
                && FeatKit.feat(p, "nettle_hand")) ci.cancel();
    }
}
