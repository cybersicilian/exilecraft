package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.contamination.ContaminationRegistry;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.world.PaceTable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Batch days on food stacks (Design tab: Calories and cuisine, food spoils). A food stack with a shelf life gets
 * today's batch day the first time it reaches a player's inventory, or when a cook makes it. Rotten stacks become
 * rot. Stacks that differ only by batch day merge into one, keeping the older day: vanilla refuses to stack items
 * whose components differ, so the inventory pass does the merging instead. Two tainted stacks ({@link GrownWhere})
 * merge keeping the worse toxin load; a tainted stack never merges into a clean one. Stacks that differ by their
 * contamination load ({@code LandContamination.load}, #2798), clean ones too, merge with the load averaged over the
 * items (count-weighted), as a furnace pools it (#2797); a food that never spoils merges by load alone, and so does
 * any other item carrying a load merges with another loaded stack of it, such as scraped soil (#2814).
 */
public final class FoodStacks {
    public static final long TICKS_PER_DAY = 24000L;

    private FoodStacks() {}

    /** The in-game day, counted on the overworld's clock so every dimension agrees. */
    public static long today(Level level) {
        Level clock = level.getServer() != null ? level.getServer().overworld() : level;
        return clock.getDayTime() / TICKS_PER_DAY;
    }

    /** The food profile of a stack, or null when it is not food. */
    public static Food food(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ItemStack source = Portions.original(stack);
        Food f = FoodTable.INSTANCE.forStack(source, source.get(DataComponents.FOOD));
        if (f != null && EatingPerks.isLeftover(stack)) f = Portions.profile(stack,f);
        if (f != null && stack.has(ExileFood.CURED.get())) return com.cybersicilian.exile.rules.Curing.cured(f);
        return f != null && stack.has(com.cybersicilian.exile_core.food.pickle.PickleRegistry.PICKLED.get())
                ? com.cybersicilian.exile.rules.Pickling.pickled(f) : f;
    }

    /** A food's shelf at the world's pace (docs/pacing.md): the food table's days times the pace's shelf life. */
    public static Spoilage.Shelf shelf(Food f) {
        return f == null ? Spoilage.Shelf.NEVER : PaceTable.current().shelf(f.shelf());
    }

    /** Salt ({@code Pelts.SALTED}, from {@code SaltRecipe}) keeps a food this many times as long. */
    public static final double SALT_KEEPS = 3;

    /** Let's Do Smoker stamps a copy of the original stack. It does not change its food id. */
    public static boolean smoked(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains("SmokerProcessed") && data.copyTag().getBoolean("SmokerProcessed");
    }

    public static boolean jerky(ItemStack stack) {
        return stack.is(Spicing.SPICEABLE)
                && com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.isPreserved(stack,
                        com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.JERKY_KEY);
    }

    /** Each batch uses one treatment. Curing and pickling take precedence over smoke and salt. */
    public static Spoilage.Shelf shelf(ItemStack stack, Food f) {
        Spoilage.Shelf base = baseShelf(stack, f);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains("exile_preserved")) return base;
        double reduction = Math.clamp(data.copyTag().getDouble("exile_preserved"), 0, 0.95);
        return base.times(1 / (1 - reduction));
    }

    /** Preserve the age already spent, and keep the bonus through storage and table reloads. */
    public static void preserved(net.minecraft.server.level.ServerPlayer maker, ItemStack stack) {
        if (maker == null || stack.isEmpty()) return;
        double reduction = ExileSkills.bonus(maker, "preserving.spoilage_food_preserved");
        Food food = food(stack);
        if (reduction <= 0 || food == null || shelf(stack, food).neverSpoils()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t ->
                t.putDouble("exile_preserved", Math.max(t.getDouble("exile_preserved"), reduction)));
        FoodStamp old = stack.get(ExileFood.STAMP.get());
        if (old != null) stack.set(ExileFood.STAMP.get(), old.afterSmoking(shelf(stack, food), today(maker.level())));
    }

    private static Spoilage.Shelf baseShelf(ItemStack stack, Food f) {
        if (CookingPerks.packed(stack) || com.cybersicilian.exile_core.skills.FieldCraft.sealed(stack)) return Spoilage.Shelf.NEVER;
        Spoilage.Shelf s = shelf(f);
        if (s.rots() && stack.has(ExileFood.CURED.get()))
            return com.cybersicilian.exile.rules.Curing.curedShelf(s, stack.has(com.cybersicilian.exile_core.hunt.pelt.Pelts.NITRE.get()));
        if (s.rots() && stack.has(com.cybersicilian.exile_core.food.pickle.PickleRegistry.PICKLED.get()))
            return com.cybersicilian.exile.rules.Pickling.pickledShelf(s);
        if (s.rots() && smoked(stack)) return jerky(stack) ? s.times(5) : Spoilage.Preservation.SMOKED.apply(s);
        if (!s.rots() || !stack.has(com.cybersicilian.exile_core.hunt.pelt.Pelts.SALTED.get())) return s;
        return new Spoilage.Shelf(s.freshDays() * SALT_KEEPS, s.rotDays() * SALT_KEEPS, true);
    }

    /** Stamps a dish just made: today's batch day, the cook's grade and Cooking level. */
    public static ItemStack stampCooked(ItemStack stack, Level level, int grade, int cookLevel) {
        Food f = food(stack);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        Spoilage.Shelf shelf = data != null && data.contains("exile_preserved") ? shelf(stack, f) : shelf(f);
        stack.set(ExileFood.STAMP.get(), FoodStamp.of(today(level), grade, cookLevel, shelf));
        return stack;
    }

    /** The stage of a stack today (Fresh when it carries no stamp). */
    public static Spoilage.Stage stage(ItemStack stack, long today) {
        FoodStamp s = stack.get(ExileFood.STAMP.get());
        return s == null ? Spoilage.Stage.FRESH : s.stage(today);
    }

    /** One pass over a player's main inventory: stamp, rot and merge. */
    public static void maintain(Inventory inv, Level level) {
        long today = today(level);
        NonNullList<ItemStack> items = inv.items;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            Food f = food(stack);
            if (f == null) continue;
            FoodStamp s = stack.get(ExileFood.STAMP.get());
            Spoilage.Shelf shelf = shelf(stack, f);
            if (s == null) {
                if (shelf.neverSpoils()) continue;
                stack.set(ExileFood.STAMP.get(), FoodStamp.of(today, 0, 0, shelf));
                continue;
            }
            if (!s.equals(s.withShelf(shelf))) {   // the food table or the pace changed under a reload
                s = smoked(stack) ? s.afterSmoking(shelf, today) : s.withShelf(shelf);
                stack.set(ExileFood.STAMP.get(), s);
            }
            if (s.stage(today) == Spoilage.Stage.ROTTEN) items.set(i, new ItemStack(ExileFood.ROT.get(), stack.getCount()));
        }
        merge(items);
    }

    /**
     * Merges stacks of one food that differ only by stamp or load, keeping the older batch day and averaging the load;
     * any other item (scraped soil) merges only loaded with loaded, averaged the same way, so clean soil never dilutes a
     * load under the floor (#2814). A food merge that would round a load under the floor is refused, so a hot item
     * keeps its own stack beside the clean ones ({@link Contamination#poolKeeps}, #2817).
     */
    static void merge(NonNullList<ItemStack> items) {
        for (int i = 0; i < items.size(); i++) {
            ItemStack a = items.get(i);
            if (a.isEmpty() || a.getCount() >= a.getMaxStackSize()) continue;
            FoodStamp sa = a.get(ExileFood.STAMP.get());
            boolean food = sa != null || food(a) != null;
            for (int j = i + 1; j < items.size() && a.getCount() < a.getMaxStackSize(); j++) {
                ItemStack b = items.get(j);
                if (b.isEmpty()) continue;
                if (!food && (a.getItem() != b.getItem() || !(loaded(a) && loaded(b)))) continue;
                FoodStamp sb = b.get(ExileFood.STAMP.get());
                if ((sa == null) != (sb == null) || !sameButStamp(a, b)) continue;
                int move = Math.min(b.getCount(), a.getMaxStackSize() - a.getCount());
                double load = LandContamination.load(b) * move;
                if (!Contamination.poolKeeps(LandContamination.load(a) * a.getCount() + load, a.getCount() + move))
                    continue;   // a hot item never vanishes into a clean stack (#2817)
                if (sa != null) {
                    sa = FoodStamp.merge(sa, sb);
                    a.set(ExileFood.STAMP.get(), sa);
                }
                if (a.has(ExileFood.TOXINS.get())) a.set(ExileFood.TOXINS.get(),
                        com.cybersicilian.exile.rules.Toxins.Load.worse(GrownWhere.load(a), GrownWhere.load(b)));
                a.grow(move);
                LandContamination.carryBatch(a, load, move);
                b.shrink(move);
                if (b.isEmpty()) items.set(j, ItemStack.EMPTY);
            }
        }
    }

    private static boolean loaded(ItemStack s) {
        return s.has(ContaminationRegistry.LOAD.get());
    }

    static boolean sameButStamp(ItemStack a, ItemStack b) {
        if (!ItemStack.isSameItem(a, b)) return false;
        ItemStack ca = a.copyWithCount(1);
        ItemStack cb = b.copyWithCount(1);
        ca.remove(ExileFood.STAMP.get());
        cb.remove(ExileFood.STAMP.get());
        ca.remove(ContaminationRegistry.LOAD.get());   // loads pool, averaged (#2798)
        cb.remove(ContaminationRegistry.LOAD.get());
        if (a.has(ExileFood.TOXINS.get()) && b.has(ExileFood.TOXINS.get())) {   // two tainted stacks merge; clean never takes taint
            ca.remove(ExileFood.TOXINS.get());
            cb.remove(ExileFood.TOXINS.get());
        }
        return ItemStack.isSameItemSameComponents(ca, cb);
    }
}
