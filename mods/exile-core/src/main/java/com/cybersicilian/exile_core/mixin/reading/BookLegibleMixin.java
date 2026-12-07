package com.cybersicilian.exile_core.mixin.reading;

import com.cybersicilian.exile_core.reading.client.LegibleText;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A book opened from an item (held, or on a lectern) is written as the local player reads it, by Reading
 * (docs/reading.md). Books the game builds itself (a speech's transcript) don't pass through {@code fromItem}.
 */
@Mixin(BookViewScreen.BookAccess.class)
public abstract class BookLegibleMixin {
    @Inject(method = "fromItem", at = @At("RETURN"), cancellable = true)
    private static void exile$legible(ItemStack stack, CallbackInfoReturnable<BookViewScreen.BookAccess> cir) {
        BookViewScreen.BookAccess access = cir.getReturnValue();
        if (access != null) cir.setReturnValue(LegibleText.book(access, stack));
    }
}
