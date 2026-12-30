package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.TreeFalls;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.entity.FallingTreeEntity", remap = false)
abstract class FallingTimberMixin {
    @Shadow protected List<ItemStack> payload;
    @Unique private int exile$sticks;

    // Establish the direction before Dynamic Trees writes its voxel sync packet.
    @Inject(method = "setData", at = @At("HEAD"))
    private void exile$notch(@Coerce Object data, List<ItemStack> logs, @Coerce Object cause,
            CallbackInfoReturnable<Object> result) {
        if (((Entity)(Object)this).level() instanceof ServerLevel level && data instanceof TreeFalls.Trunk trunk)
            exile$sticks = TreeFalls.start(level, trunk, (Entity)(Object)this);
    }

    @Inject(method = "setData", at = @At("RETURN"))
    private void exile$limb(CallbackInfoReturnable<Object> result) {
        if (exile$sticks <= 0) return;
        payload = new ArrayList<>(payload);
        TreeFalls.branches(payload, exile$sticks);
        exile$sticks = 0;
    }
}
