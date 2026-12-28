package com.cybersicilian.exile_core.mixin.compat.ambientsounds;

import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 6.3.11 clones all six directions for both the loop bound and every indexed read. */
@Pseudo
@Mixin(targets = "team.creative.ambientsounds.environment.pocket.AirPocketScanner", remap = false)
abstract class AirPocketScannerMixin {
    @Unique private static final Direction[] exile$faces = Direction.values();

    // Neither call escapes. The offline check pins ARRAYLENGTH and ILOAD/AALOAD.
    @Redirect(method = "scan", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/Direction;values()[Lnet/minecraft/core/Direction;"), require = 0, allow = 2)
    private Direction[] exile$directions() {
        return exile$faces;
    }
}
