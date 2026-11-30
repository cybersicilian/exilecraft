package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Astikor's seed drill calls this criterion once per seed it plants for the player pulling it: Farming, as by hand (#852). */
@Mixin(targets = "com.jusipat.astikorcartsredux.advancement.SeedDrillPlaceCriterion", remap = false)
abstract class SeedDrillPlaceCriterionMixin {
    @Inject(method = "trigger", at = @At("TAIL"), remap = false)
    private void exile$trainFarming(ServerPlayer player, ItemStack seed, CallbackInfo ci) {
        if (!player.isCreative()) ExileXp.award(player, Skill.FARMING, 1);
    }
}
