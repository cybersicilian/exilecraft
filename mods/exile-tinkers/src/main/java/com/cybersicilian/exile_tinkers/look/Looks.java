package com.cybersicilian.exile_tinkers.look;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Armor looks (docs/gear/immersive-armors.md): a piece of armor can wear another set's model while its stats stay its
 * own build's. A look is the item component {@code exile_tinkers:look}, a set id {@code <mod>:<set>} such as
 * {@code immersive_armors:heavy}; a client renderer registered for the id's namespace
 * ({@code look/client/LookRenderers}) draws it in place of the piece's own model. A look template carries the same
 * component and puts it on, or takes it off, when carried onto the armor in an inventory and right-clicked; it is not
 * used up. Nothing here names another mod: without a renderer for a look's namespace the armor draws as itself.
 */
public final class Looks {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);

    /** The look a piece wears, or on a template the look it applies. */
    public static final Supplier<DataComponentType<ResourceLocation>> LOOK = COMPONENTS.registerComponentType("look",
            b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    public static final DeferredItem<LookTemplateItem> TEMPLATE = ITEMS.register("look_template",
            () -> new LookTemplateItem(new Item.Properties().stacksTo(1)));
    /** What can wear a look (data: Tinkers' worn armor, not shields). */
    public static final TagKey<Item> WEARS_LOOKS = ItemTags.create(ExileTinkers.id("wears_looks"));

    private Looks() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
    }

    /** Looks items wear without a component (a prefab set's, {@code prefab/Prefabs}), by item id. */
    private static final Map<ResourceLocation, ResourceLocation> WORN_AS = new ConcurrentHashMap<>();

    /** Makes every {@code item} wear {@code look} unless a look is put on it. */
    public static void wornAs(ResourceLocation item, ResourceLocation look) {
        WORN_AS.put(item, look);
    }

    /** The look {@code stack} wears (its own, else its item's), or null. */
    public static @Nullable ResourceLocation of(ItemStack stack) {
        ResourceLocation own = stack.get(LOOK.get());
        return own != null || stack.isEmpty() ? own : WORN_AS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * Puts {@code look} on {@code armor}, or takes it off when the piece already wears it. Another look is replaced.
     * Returns false, changing nothing, when the stack can't wear looks.
     */
    public static boolean toggle(ItemStack armor, ResourceLocation look) {
        if (!armor.is(WEARS_LOOKS)) {
            return false;
        }
        if (look.equals(armor.get(LOOK.get()))) {
            armor.remove(LOOK.get());
        } else {
            armor.set(LOOK.get(), look);
        }
        return true;
    }

    /** A template for {@code look}. */
    public static ItemStack template(ResourceLocation look) {
        ItemStack stack = new ItemStack(TEMPLATE.get());
        stack.set(LOOK.get(), look);
        return stack;
    }

    /** The look's display name, lang key {@code exile_tinkers.look.<mod>.<set>}. */
    public static Component name(ResourceLocation look) {
        return Component.translatable("exile_tinkers.look." + look.getNamespace() + "." + look.getPath());
    }
}
