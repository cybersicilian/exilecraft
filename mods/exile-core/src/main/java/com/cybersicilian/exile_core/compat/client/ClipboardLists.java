package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.simibubi.create.content.equipment.clipboard.ClipboardBlockItem;
import com.simibubi.create.content.equipment.clipboard.ClipboardEntry;
import java.util.Collection;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** A Create clipboard read as a written list, a schematic's materials most of all: what is not ticked off goes on the Plan. */
public final class ClipboardLists {
    private ClipboardLists() {}

    public static void init() { RecipeBook.lists(ClipboardLists::read); }

    private static List<Thing> read(ItemStack stack) {
        if (!(stack.getItem() instanceof ClipboardBlockItem)) return List.of();
        return ClipboardEntry.readAll(stack).stream().flatMap(Collection::stream).filter(e -> !e.checked && !e.icon.isEmpty())
                .map(e -> ItemThing.of(e.icon).times(Math.max(1, e.itemAmount))).toList();
    }
}
