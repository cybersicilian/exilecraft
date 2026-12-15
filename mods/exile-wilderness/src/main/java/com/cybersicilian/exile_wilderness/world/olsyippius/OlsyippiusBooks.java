package com.cybersicilian.exile_wilderness.world.olsyippius;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The two books Olsyippius is read by (docs/places/olsyippius.md § Lore): the Founding Record on the crown's lectern
 * and the harbour's toll ledger in the customs house. Their pages are lang keys
 * ({@code book.exile_wilderness.olsyippius.<book>.<page>}), so they read in the reader's language.
 */
final class OlsyippiusBooks {
    private OlsyippiusBooks() {
    }

    static ItemStack foundingRecord() {
        return book("founding_record", "The Founding Record", 5);
    }

    static ItemStack tollLedger() {
        return book("toll_ledger", "Harbour Toll Ledger", 3);
    }

    private static ItemStack book(String key, String title, int pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> list = new ArrayList<>();
        for (int i = 1; i <= pages; i++) {
            list.add(Filterable.passThrough(Component.translatable("book.exile_wilderness.olsyippius." + key + "." + i)));
        }
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), "Olsyippius", 0, list, true));
        return stack;
    }
}
