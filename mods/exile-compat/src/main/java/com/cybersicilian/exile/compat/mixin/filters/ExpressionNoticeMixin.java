package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.BusSample;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"appeng.parts.automation.IOBusPart",
        "com.glodblock.github.extendedae.common.parts.base.PartSpecialStorageBus"}, remap = false)
public abstract class ExpressionNoticeMixin {
    @Inject(method = "onUseWithoutItem", at = @At("HEAD"))
    private void exile$notice(Player player, Vec3 hit, CallbackInfoReturnable<Boolean> result) {
        if (!player.level().isClientSide() && (Object) this instanceof BusSample.Port port && port.exile$sample().active())
            player.displayClientMessage(Component.translatable("exile_compat.filter.bus.active"), true);
    }
}
