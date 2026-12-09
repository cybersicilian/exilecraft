package com.cybersicilian.exile_core.mixin.reading;

import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The page a book screen shows, for Reading's Bookmark ({@code reading/client/Bookmarks}). */
@Mixin(BookViewScreen.class)
public interface BookPageAccessor {
    @Accessor("currentPage")
    int exile$page();
}
