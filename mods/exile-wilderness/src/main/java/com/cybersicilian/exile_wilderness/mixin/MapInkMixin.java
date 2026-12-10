package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.places.MapInking;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Re-inks each map pixel as vanilla draws it: relief lit from the north-west, contours and region borders (MapInking).
 * Wrapped rather than redirected, so other mods hooking the same call still run.
 */
@Mixin(MapItem.class)
public abstract class MapInkMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;updateColor(IIB)Z"))
    private boolean exile$ink(MapItemSavedData data, int px, int pz, byte color, Operation<Boolean> original,
                              @Local(argsOnly = true) Level level, @Local(argsOnly = true) Entity viewer) {
        return original.call(data, px, pz, MapInking.ink(level, viewer, data, px, pz, color));
    }
}
