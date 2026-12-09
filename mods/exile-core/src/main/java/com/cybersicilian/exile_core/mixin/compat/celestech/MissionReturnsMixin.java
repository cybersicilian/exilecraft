package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.compat.celestech.CelestechTables;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * An asteroid mission brings home only End and asteroid materials of Acts 8-9 (#941): each of CelesTech's minerals
 * names the item {@link CelestechTables#missionReturn} gives it, in place of raw iron, diamond and the rest the map
 * already drops (or the pack cut). {@code item()} is the one place the Launch Platform's delivery and its screens read
 * a mineral's item, so the composition sheet names what arrives. Named by string so Exile Core needs no CelesTech on
 * its compile path; applied only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.espacio.Mineria$Mineral", remap = false)
abstract class MissionReturnsMixin {
    @ModifyReturnValue(method = "item()Ljava/lang/String;", at = @At("RETURN"), remap = false)
    private String exile$packReturn(String original) {
        return CelestechTables.missionReturn(((Enum<?>) (Object) this).name(), original);
    }
}
