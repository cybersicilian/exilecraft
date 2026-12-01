package com.cybersicilian.exile.compat.mixin.superbwarfare;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Superb Warfare traces from the camera every client tick: a 512-block block clip and two entity sweeps out to its
 * vehicle-info range and 512 blocks, about 2% of the render thread in the 30 Nov smoothness run with nothing of its in
 * hand. Only its own HUDs read the results (vehicle, artillery and gunner HUDs, the mortar, Type 63 and rocket info
 * overlays, the vehicle team overlay, the spyglass range overlay). So the trace keeps its full rate while the player
 * rides one of its vehicles, holds one of its items or is using an item (a spyglass or scope), and otherwise runs every
 * {@link #IDLE_EVERY}th tick: the overlays still appear, a quarter second late at most. The short reach trace
 * ({@code handlePlayerTrace}) is untouched.
 */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.client.overlay.OverlayTraceHandler", remap = false)
public abstract class OverlayTraceRateMixin {
    /** Ticks between camera traces while nothing of Superb Warfare's is in use. */
    @Unique
    private static final int IDLE_EVERY = 5;
    @Unique
    private static final String NAMESPACE = "superbwarfare";

    @Inject(method = "handleCameraTrace", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$idleRate(Player player, CallbackInfo ci) {
        if (player.tickCount % IDLE_EVERY != 0 && !exile_compat$inUse(player)) ci.cancel();
    }

    @Unique
    private static boolean exile_compat$inUse(Player player) {
        if (player.isUsingItem()) return true;
        Entity vehicle = player.getVehicle();
        if (vehicle != null && NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getNamespace())) {
            return true;
        }
        return exile_compat$ours(player.getMainHandItem()) || exile_compat$ours(player.getOffhandItem());
    }

    @Unique
    private static boolean exile_compat$ours(ItemStack stack) {
        return !stack.isEmpty() && NAMESPACE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }
}
