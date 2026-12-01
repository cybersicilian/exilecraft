package com.cybersicilian.exile.compat.mixin.terracurio;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Terra Curio's Demon Heart reads the Curios slot type {@code accessory} without checking it exists. This pack has no
 * slot of that name, so its tooltip threw, and with it the creative search tree that collects every item's tooltip:
 * typing in the creative search box crashed the game (1 Dec 2026). Its use threw the same way on the server. Both
 * lambdas now do nothing when the slot is missing: no tooltip line, no use.
 */
@Pseudo
@Mixin(targets = "org.confluence.terra_curio.common.item.DemonHeart", remap = false)
public abstract class DemonHeartSlotGuardMixin {
    @Unique
    private static final String SLOT = "accessory";

    @Inject(method = "lambda$appendHoverText$1", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$tooltipGuard(List<Component> tooltip, ICuriosItemHandler handler, CallbackInfo ci) {
        if (handler.getCurios().get(SLOT) == null) ci.cancel();
    }

    @Inject(method = "lambda$use$0", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$useGuard(ItemStack stack, ServerPlayer player, ICuriosItemHandler handler,
            CallbackInfo ci) {
        if (handler.getCurios().get(SLOT) == null) ci.cancel();
    }
}
