package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.DuskText;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A dark label over a dusk panel is written in cream ({@link DuskText}). */
@Mixin(Font.class)
public abstract class FontMixin {
    @ModifyVariable(method = "drawInternal*", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int exile$onDusk(int colour, @Local(argsOnly = true, ordinal = 0) boolean shadow) {
        return DuskText.colour(colour, shadow);
    }
}
