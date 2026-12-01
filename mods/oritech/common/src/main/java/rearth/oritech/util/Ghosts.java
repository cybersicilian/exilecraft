package rearth.oritech.util;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.client.ui.OritechScreenHandler;
import rearth.oritech.init.recipes.OritechRecipeType;

/**
 * Exilecraft pack change (#277): ghost icons. An empty machine slot that waits for one kind of item shows a
 * faint picture of what goes there, drawn by Exile Core's {@code ui.client.GhostIcons} (the pack-wide rule, so solid
 * fuel looks the same in every screen). A machine names its slots' ghosts in
 * {@link ScreenProvider#getGhostItems(int)}. Exile Core is a soft dependency found by reflection, as in {@link Cues},
 * so the fork still builds and runs alone; without it nothing is drawn.
 */
public final class Ghosts {
    private Ghosts() {}

    private static final String ICONS = "com.cybersicilian.exile_core.ui.client.GhostIcons";
    private static @Nullable Method packFuel;

    /** Hooks the machine screens into Exile Core's ghost icons. Call once on the client, after registries load. */
    public static void register() {
        try {
            Class<?> icons = Class.forName(ICONS);
            Class<?> rule = Class.forName(ICONS + "$Rule");
            Object proxy = Proxy.newProxyInstance(rule.getClassLoader(), new Class<?>[] {rule}, (self, m, args) ->
                    switch (m.getName()) {
                        case "ghosts" -> ghosts((AbstractContainerMenu) args[0], (Slot) args[1]);
                        case "equals" -> self == args[0];
                        case "hashCode" -> System.identityHashCode(self);
                        default -> "Oritech ghost icons";
                    });
            icons.getMethod("register", rule).invoke(null, proxy);
            packFuel = icons.getMethod("fuel");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Exile Core is not loaded: no ghost icons.
        }
    }

    @Nullable
    private static List<ItemStack> ghosts(AbstractContainerMenu menu, Slot slot) {
        if (!(menu instanceof OritechScreenHandler h) || slot.container != h.inventory) return null;
        List<ItemStack> out = h.screenData.getGhostItems(slot.getContainerSlot());
        return out == null || out.isEmpty() ? null : out;
    }

    /** Solid fuel, as every screen in the pack shows it. */
    @SuppressWarnings("unchecked")
    public static List<ItemStack> fuel() {
        try {
            if (packFuel != null) return (List<ItemStack>) packFuel.invoke(null);
        } catch (ReflectiveOperationException | ClassCastException ignored) {
            // fall through to vanilla's two
        }
        return of(Items.COAL, Items.CHARCOAL);
    }

    /** Every item in a tag. */
    public static List<ItemStack> tagged(TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.getTag(tag)
                .map(set -> set.stream().map(Holder::value).map(ItemStack::new).toList())
                .orElse(List.of());
    }

    /** One stack of each item a recipe type takes as its first input, in recipe order. */
    public static List<ItemStack> inputs(@Nullable Level level, OritechRecipeType type) {
        if (level == null) return List.of();
        Map<Item, ItemStack> out = new LinkedHashMap<>();
        for (var recipe : level.getRecipeManager().getAllRecipesFor(type)) {
            var inputs = recipe.value().getInputs();
            if (inputs.isEmpty()) continue;
            for (ItemStack s : inputs.get(0).getItems()) out.putIfAbsent(s.getItem(), s.copyWithCount(1));
        }
        return List.copyOf(out.values());
    }

    /** One filled bucket of each fluid a recipe type burns, in recipe order (a fluid generator's container slot). */
    public static List<ItemStack> filledBy(@Nullable Level level, OritechRecipeType type) {
        if (level == null) return List.of();
        Map<Item, ItemStack> out = new LinkedHashMap<>();
        for (var recipe : level.getRecipeManager().getAllRecipesFor(type)) {
            var fluid = recipe.value().getFluidInput();
            if (fluid == null || fluid.isEmpty()) continue;
            for (var stack : fluid.getFluidStacks()) {
                Item bucket = stack.getFluid().getBucket();
                if (bucket != Items.AIR) out.putIfAbsent(bucket, new ItemStack(bucket));
            }
        }
        return List.copyOf(out.values());
    }

    /** Plain stacks of some items. */
    public static List<ItemStack> of(Item... items) {
        return Arrays.stream(items).map(ItemStack::new).toList();
    }
}
