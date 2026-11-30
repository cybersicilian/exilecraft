package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The worn pack's rows (design bible: Inventory; #16, #95): the backpack on your back carries everything past your own
 * 18 slots, up to {@link #MAX} more, and the inventory shows those rows as its own. A backpack mod's compat registers a
 * {@link #backend} that opens its packs. Other things worn on the back ({@link #WORN_ON_BACK}: the elytra) carry
 * nothing. Server side: the client sees the rows through the menu's sync.
 */
public final class PackRows {
    /** Slots the biggest pack adds: the design's top step (54) less your own 18. */
    public static final int MAX = Inventory.STEP_SLOTS[Inventory.STEP_SLOTS.length - 1] - Inventory.STEP_SLOTS[0];

    /** Worn on the back, never as armour: backpacks and the elytra. Curios' {@code back} slot takes this tag. */
    public static final TagKey<Item> WORN_ON_BACK =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "worn_on_back"));

    private static final List<Function<ItemStack, IItemHandlerModifiable>> BACKENDS = new CopyOnWriteArrayList<>();

    private PackRows() {}

    /** Adds a way to open a pack: the stack's storage, or null when it isn't this backend's pack. */
    public static void backend(Function<ItemStack, IItemHandlerModifiable> open) { BACKENDS.add(open); }

    /** The storage of what {@code wearer} has on its back, or null when it wears no pack. */
    @Nullable
    public static IItemHandlerModifiable of(LivingEntity wearer) {
        return open(BackSlot.get(wearer));
    }

    /** A pack stack's storage, or null when it isn't a pack. */
    @Nullable
    public static IItemHandlerModifiable open(ItemStack pack) {
        if (pack.isEmpty()) return null;
        for (Function<ItemStack, IItemHandlerModifiable> backend : BACKENDS) {
            IItemHandlerModifiable handler = backend.apply(pack);
            if (handler != null) return handler;
        }
        return null;
    }

    /** Rows' slots the worn pack opens, 0 to {@link #MAX}. */
    public static int size(LivingEntity wearer) {
        IItemHandlerModifiable handler = of(wearer);
        return handler == null ? 0 : Math.min(MAX, handler.getSlots());
    }

    /** Whether a stack is worn on the back (so it is not armour, and doesn't go in a pack). */
    public static boolean wornOnBack(ItemStack stack) {
        return stack.is(WORN_ON_BACK) || open(stack) != null;
    }
}
