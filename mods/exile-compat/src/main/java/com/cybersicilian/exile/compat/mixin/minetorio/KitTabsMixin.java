package com.cybersicilian.exile.compat.mixin.minetorio;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * The tabs MineTorio draws beside the inventory are dusk, as the panel they hang on is: its light tabs' greys
 * become Exile Core's palette ({@code ui/client/dusk/Dusk.java}). Its own screens' dark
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
            case 0xFF000000 -> 0xFF080504;
            case 0xFFFFFFFF -> 0xFF4A3B29;
            default -> 0xFF120D0A;
        };
    }

    /** The open tab, one pointed at and the others (each tab and the pager), and the pager's arrows: seven in all. */
    @ModifyConstant(method = "onRender", remap = false, require = 7, constant = {
            @Constant(intValue = 0xFFC6C6C6), @Constant(intValue = 0xFFA8A8A8), @Constant(intValue = 0xFF8B8B8B),
            @Constant(intValue = 0xFF373737), @Constant(intValue = 0xFF6E6E6E)})
    private static int exile_compat$faces(int grey) {
        return switch (grey) {
            case 0xFFC6C6C6 -> 0xFF1B1510;
            case 0xFFA8A8A8 -> 0xFF33281C;
            case 0xFF8B8B8B -> 0xFF0E0A08;
            case 0xFF373737 -> 0xFFE8DCC0;
            default -> 0xFF5E4C34;
        };
    }
}
