package com.cybersicilian.exile_core.mixin.compat.ars.client;

import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the book's in-game tools. Remove promotions from rendering, input and narration on each rebuild. */
@Mixin(targets = {
        "com.hollingsworth.arsnouveau.client.gui.book.GuiSpellBook",
        "com.hollingsworth.arsnouveau.client.gui.documentation.BaseDocScreen"
}, remap = false)
abstract class BookLinksMixin extends Screen {
    private BookLinksMixin(Component title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("RETURN"))
    private void exile$removeBookPromotions(CallbackInfo ci) {
        for (var child : List.copyOf(children())) {
            if (!(child instanceof BookButtonImage button)) continue;
            var image = button.exile$bookButtonImage();
            if (image == null || !image.getNamespace().equals("ars_nouveau")) continue;
            switch (image.getPath()) {
                case "textures/gui/discord_tab.png", "textures/gui/starbuncle_plush.png" -> removeWidget(child);
            }
        }
    }
}
