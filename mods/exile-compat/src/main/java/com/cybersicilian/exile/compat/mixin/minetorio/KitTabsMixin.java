package com.cybersicilian.exile.compat.mixin.minetorio;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * The tabs MineTorio draws beside the inventory are in the UI kit's parchment and ink, as the panel they hang on is:
 * each grey of its light tabs goes through the kit's ramp ({@code tools/gui/kit_textures.py}). Its own screens' dark
 * tabs use other colours.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.ScreenTabs", remap = false)
public abstract class KitTabsMixin {
    /** The outline, the lit edge and the shadowed edge. */
    @ModifyConstant(method = "body", remap = false, require = 3, constant = {
            @Constant(intValue = 0xFF000000), @Constant(intValue = 0xFFFFFFFF), @Constant(intValue = 0xFF555555)})
    private static int exile_compat$edges(int grey) {
        return switch (grey) {
            case 0xFF000000 -> 0xFF1E120A;
            case 0xFFFFFFFF -> 0xFFEEDFB8;
            default -> 0xFF5E4A32;
        };
    }

    /** The open tab, one pointed at and the others (each tab and the pager), and the pager's arrows: seven in all. */
    @ModifyConstant(method = "onRender", remap = false, require = 7, constant = {
            @Constant(intValue = 0xFFC6C6C6), @Constant(intValue = 0xFFA8A8A8), @Constant(intValue = 0xFF8B8B8B),
            @Constant(intValue = 0xFF373737), @Constant(intValue = 0xFF6E6E6E)})
    private static int exile_compat$faces(int grey) {
        return switch (grey) {
            case 0xFFC6C6C6 -> 0xFFB9A47C;
            case 0xFFA8A8A8 -> 0xFFA18B67;
            case 0xFF8B8B8B -> 0xFF8A7352;
            case 0xFF373737 -> 0xFF3A2A1C;
            default -> 0xFF725D41;
        };
    }
}
