package com.cybersicilian.exile_core.mixin.compat.computercraft;

import com.cybersicilian.exile_core.compat.computercraft.TurtleToolStats;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A tool turtle hits with its tool's attack damage (TurtleToolStats, #534). CC: Tweaked reads the fake player's
 * attack attribute, which never picks up the held tool's modifiers; this adds them for the pack's turtle tools.
 * Applied only with CC: Tweaked loaded (CompatMixinPlugin).
 */
@Pseudo
@Mixin(targets = "dan200.computercraft.shared.turtle.upgrades.TurtleTool")
abstract class TurtleToolDamageMixin {
    @WrapOperation(
            method = "attack(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/Direction;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double exile$toolDamage(ServerPlayer player, Holder<Attribute> attribute, Operation<Double> original) {
        double value = original.call(player, attribute);
        return attribute.value() == Attributes.ATTACK_DAMAGE.value() ? TurtleToolStats.attackDamage(value, player.getMainHandItem()) : value;
    }
}
