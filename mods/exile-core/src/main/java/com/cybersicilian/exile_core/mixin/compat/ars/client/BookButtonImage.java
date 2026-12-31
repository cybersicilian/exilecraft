package com.cybersicilian.exile_core.mixin.compat.ars.client;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The spell editor and guide use different image buttons. Nuggets ships nested inside Ars. */
@Mixin(targets = {
        "com.hollingsworth.arsnouveau.client.gui.buttons.GuiImageButton",
        "com.hollingsworth.nuggets.client.gui.NuggetImageButton"
}, remap = false)
public interface BookButtonImage {
    @Accessor("image")
    ResourceLocation exile$bookButtonImage();
}
