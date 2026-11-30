package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Astikor calls this criterion once per successful tool use by a player-driven plow. */
@Mixin(targets = "com.jusipat.astikorcartsredux.advancement.UsePlowCriterion", remap = false)
abstract class UsePlowCriterionMixin {
    @Inject(method = "trigger", at = @At("TAIL"), remap = false)
    private void exile$trainFarming(ServerPlayer player, ItemStack tool, CallbackInfo ci) {
        // Plows also accept shovels and other tools; only tilling with a hoe trains Farming.
        if (!player.isCreative() && tool.getItem() instanceof HoeItem) {
            ExileXp.award(player, Skill.FARMING, 1);
        }
    }
}
