package com.cybersicilian.exile_core.compat.fossils;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Which items a Fossils Legacy animal can eat at all, asked of Legacy once (#3489). A Legacy animal's
 * {@code isFood} looks the item up in Legacy's feeder foods, and Legacy builds that whole table again on every call
 * ({@code FeederFood.getFeederFood}); asked about every item in the game for every animal, that held the server tick
 * for most of a minute after a start. Only an item in the feeder foods (the datapack registry
 * {@code fossilslegacy:feeder_food}) can be food to such an animal, so the table is read here once and {@code isFood}
 * is asked about those items only.
 *
 * <p>One of these is made for each reading of the Bestiary's creatures, and a reading is made again when data reloads,
 * so nothing here outlives a datapack. Legacy is read by name, as in {@link TroughFeeding}, so Core builds without the
 * jar. An animal whose {@code isFood} is not Legacy's own diet lookup (another mod's, or a Legacy animal that
 * overrides it), or a table that can't be read, gets no narrowing: every item is asked, under the reading's time
 * budget.
 */
public final class LegacyFoods {
    private static final ResourceKey<Registry<Object>> FEEDER_FOOD =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(FossilRevivals.MODID, "feeder_food"));
    /** Legacy's base animal, whose {@code isFood} is "my diet gives this item a food value", read off the feeder foods. */
    private static final String DIET_EATER = "Dinosaur";
    private static final String LEGACY_PACKAGE = "willatendo.fossilslegacy.";

    private final RegistryAccess registries;
    private final Map<Class<?>, Boolean> dietEaters = new HashMap<>();
    private boolean read;
    @Nullable private Set<Item> feeder;
    private int narrowed;

    public LegacyFoods(RegistryAccess registries) { this.registries = registries; }

    /**
     * The items worth asking {@code body}'s {@code isFood} about, or null to ask about them all (any creature that
     * isn't a Legacy diet eater).
     */
    @Nullable
    public Predicate<ItemStack> mayEat(LivingEntity body) {
        if (!dietEaters.computeIfAbsent(body.getClass(), LegacyFoods::dietEater)) return null;
        Set<Item> foods = feeder();
        if (foods == null) return null;
        narrowed++;
        return stack -> foods.contains(stack.getItem());
    }

    /** How many creatures were asked about the feeder foods only. */
    public int narrowed() { return narrowed; }

    /** How many items the feeder foods name; -1 when they weren't read. */
    public int size() { return feeder == null ? -1 : feeder.size(); }

    /** Whether the class's {@code isFood} is the one Legacy's base animal declares. */
    private static boolean dietEater(Class<?> kind) {
        for (Class<?> c = kind; c != null; c = c.getSuperclass()) {
            try {
                c.getDeclaredMethod("isFood", ItemStack.class);
            } catch (NoSuchMethodException | LinkageError e) {
                continue;
            }
            return c.getName().startsWith(LEGACY_PACKAGE) && c.getSimpleName().equals(DIET_EATER);
        }
        return false;
    }

    @Nullable
    private Set<Item> feeder() {
        if (!read) {
            read = true;
            feeder = read(registries);
        }
        return feeder;
    }

    /** Every item Legacy's feeder foods name, or null when the registry or its entries can't be read. */
    @Nullable
    static Set<Item> read(RegistryAccess registries) {
        Optional<Registry<Object>> foods = registries.registry(FEEDER_FOOD);
        if (foods.isEmpty()) {
            ExileCore.LOGGER.warn("Fossils: Legacy's feeder foods aren't a registry here; its animals' diets are read item by item (#3489)");
            return null;
        }
        Set<Item> out = new HashSet<>();
        Method item = null;
        for (Object food : foods.get()) {
            try {
                if (item == null) item = accessor(food.getClass());
                Item named = item(item.invoke(food));
                if (named == null) throw new NoSuchMethodException("item() of " + food.getClass().getName() + " names no item");
                if (named != Items.AIR) out.add(named);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                ExileCore.LOGGER.warn("Fossils: Legacy's feeder foods can't be read ({}); its animals' diets are read item by item (#3489)", e.toString());
                return null;
            }
        }
        return Set.copyOf(out);
    }

    /** A feeder food's item: the record's {@code item()}, or its {@code getItem()}. */
    private static Method accessor(Class<?> food) throws NoSuchMethodException {
        try {
            return food.getMethod("item");
        } catch (NoSuchMethodException e) {
            return food.getMethod("getItem");
        }
    }

    /** The item a feeder food names, however this version of Legacy holds it; an id of no item is air. */
    @Nullable
    private static Item item(@Nullable Object named) {
        if (named instanceof Holder<?> h) named = h.value();
        if (named instanceof ResourceLocation id) return BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        if (named instanceof ItemStack stack) return stack.getItem();
        return named instanceof Item i ? i : null;
    }
}
