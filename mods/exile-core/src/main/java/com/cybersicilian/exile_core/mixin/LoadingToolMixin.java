package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.SkillStats;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** CBC uses the same loading delay on stationary and mounted guns. Only a successful action sets it. */
@Pseudo
@Mixin(targets = {"rbasamoyai.createbigcannons.equipment.manual_loading.RamRodItem",
        "rbasamoyai.createbigcannons.equipment.manual_loading.WormItem"}, remap = false)
abstract class LoadingToolMixin {
    @WrapOperation(method = "useOn", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"))
    private void exile$ram(ItemCooldowns timer, Item tool, int ticks, Operation<Void> original,
            @Local(argsOnly = true) UseOnContext use) {
        original.call(timer, tool, SkillGains.faster(ticks, SkillStats.predicted(use.getPlayer(), "siegecraft.reload")));
    }

    @WrapOperation(method = "onUseOnCannon", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"))
    private void exile$mounted(ItemCooldowns timer, Item tool, int ticks, Operation<Void> original,
            @Local(argsOnly = true) Player crew) {
        original.call(timer, tool, SkillGains.faster(ticks, SkillStats.predicted(crew, "siegecraft.reload")));
    }
}
