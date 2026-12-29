package com.cybersicilian.exile_core.storage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** The same edition gets the same binding. No world seed, slot, stack count or reading progress. */
public final class BookBinding {
    public static final int COUNT = 18;
    private static final ResourceLocation GUIDE = ResourceLocation.fromNamespaceAndPath("patchouli", "book");

    private BookBinding() {}

    /** Zero denotes an empty place. Only this number is broadcast to chunk watchers. */
    public static byte style(ItemStack book) {
        if (book.isEmpty()) return 0;
        StringBuilder key = new StringBuilder(BuiltInRegistries.ITEM.getKey(book.getItem()).toString());
        var written = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (written != null) key.append('|').append(written.author()).append('|').append(written.title().raw());
        var name = book.get(DataComponents.CUSTOM_NAME);
        if (name != null) key.append('|').append(name.getString());
        var itemName = book.get(DataComponents.ITEM_NAME);
        if (itemName != null) key.append('|').append(itemName.getString());
        var guide = BuiltInRegistries.DATA_COMPONENT_TYPE.get(GUIDE);
        if (guide != null && book.get(guide) instanceof ResourceLocation id) key.append('|').append(id);
        var spells = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (!spells.isEmpty()) {
            spells.keySet().stream().map(spell -> spell.getRegisteredName() + "=" + spells.getLevel(spell))
                    .sorted().forEach(entry -> key.append('|').append(entry));
        }
        int hash = key.toString().hashCode();
        return (byte) (1 + Math.floorMod(hash ^ (hash >>> 16), COUNT));
    }

    /** Signed titles respect the reader's filter. Preserve translated names for guides and unnamed books. */
    public static Component title(ItemStack book, boolean filtered) {
        var written = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (written != null) {
            String title = written.title().get(filtered);
            return title.isBlank() ? book.getItem().getDescription() : Component.literal(title);
        }
        var custom = book.get(DataComponents.CUSTOM_NAME);
        return custom == null ? book.getHoverName() : Component.literal(custom.getString());
    }
}
