package com.cybersicilian.exile_core.compat.fd;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.compat.ByName;
import com.cybersicilian.exile_core.food.Vessels;
import com.cybersicilian.exile_core.food.kitchen.KitchenRecipes;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import java.lang.invoke.MethodHandle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Farmer's Delight's cooking pot for the kitchen hub (#3132; docs/process-command-centers.md § The kitchen): discovers
 * {@code farmersdelight:cooking} recipes, loads ingredients into the pot's top slots and container into its side slot
 * as a hand would, reads the pot's own cooking clock ({@code CookTime}/{@code CookTimeTotal}) and heat state, and
 * extracts the finished meal from its output slot. All Farmer's Delight access stays behind {@link #loaded()} and
 * vanilla/NeoForge capabilities plus {@link ByName}, so Exile Core needs no compile dependency on Farmer's Delight.
 */
public final class FarmersPot {
    public static final String MODID = "farmersdelight";
    public static final ResourceLocation BLOCK_ID = ResourceLocation.fromNamespaceAndPath(MODID, "cooking_pot");
    public static final ResourceLocation RECIPE_TYPE_ID = ResourceLocation.fromNamespaceAndPath(MODID, "cooking");
    private static final String RECIPE_CLASS = "vectorwing.farmersdelight.common.crafting.CookingPotRecipe";
    private static final String POT_BE_CLASS = "vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity";
    private static final int DEFAULT_COOK_TICKS = 200;
    private static final int INGREDIENT_SLOTS = 6, CONTAINER_SLOT = 7, OUTPUT_SLOT = 8;

    private static volatile boolean handlesResolved;
    @Nullable private static MethodHandle outputContainer;
    @Nullable private static MethodHandle recipeCookTime;
    @Nullable private static MethodHandle potGetMeal;

    private FarmersPot() {}

    /** A Farmer's Delight cooking-pot recipe adapted for the Cook's Table hub. */
    public record PotRecipe(WorkshopRecipes.Recipe recipe, int ingredientCount, ItemStack container, int cookTicks) {
        public boolean hasContainer() { return !container.isEmpty(); }
    }

    /** The real cooking pot's live state: its own tick clock, whether it has heat beneath it, and whether output is ready. */
    public record PotClock(int cookTime, int cookTimeTotal, boolean heated, boolean outputReady) {
        public int ticksLeft(int fallbackTotal) {
            int total = cookTimeTotal > 0 ? cookTimeTotal : Math.max(1, fallbackTotal);
            return Math.max(1, total - Math.max(0, cookTime));
        }
    }

    /** True when Farmer's Delight is on the runtime. */
    public static boolean loaded() { return ModList.get().isLoaded(MODID); }

    /** True when the block at {@code pos} is Farmer's Delight's cooking pot. */
    public static boolean isPot(@Nullable Level level, BlockPos pos) {
        if (!loaded() || level == null) return false;
        var block = level.getBlockState(pos).getBlock();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (BLOCK_ID.equals(id)) return true;
        // The plain fallback has no Farmer's Delight entity or sided handlers.
        if (!ResourceLocation.fromNamespaceAndPath("exile_core", "clay_cooking_pot").equals(id)
                || !(block instanceof net.minecraft.world.level.block.EntityBlock)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.getClass().getName().equals(POT_BE_CLASS)
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP) != null
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH) != null
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN) != null;
    }

    /** True when {@code pos} is a Farmer's Delight cooking pot over a lit heat source (or conductor). */
    public static boolean heated(@Nullable Level level, BlockPos pos) {
        return isPot(level, pos) && Vessels.stirs(level, pos);
    }

    /** True when the scanned kitchen layout holds at least one Farmer's Delight cooking pot. */
    public static boolean hasPot(@Nullable Level level, Workshop.Layout kitchen) {
        if (!loaded() || level == null) return false;
        for (Pos p : kitchen.blocks().keySet()) {
            if (isPot(level, new BlockPos(p.x(), p.y(), p.z()))) return true;
        }
        return false;
    }

    /** True when {@code pos} is an FD cooking pot whose input, meal, container and output slots are all empty. */
    public static boolean isEmpty(Level level, BlockPos pos) {
        if (!isPot(level, pos)) return false;
        if (!allEmpty(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP))) return false;
        if (!allEmpty(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH))) return false;
        if (!allEmpty(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN))) return false;
        return mealOf(level.getBlockEntity(pos)).isEmpty();
    }

    /** Every Farmer's Delight cooking-pot recipe adapted as a {@link WorkshopRecipes.Recipe}, sorted by id. */
    public static List<WorkshopRecipes.Recipe> recipes(@Nullable Level level) {
        if (!loaded() || level == null) return List.of();
        RecipeType<?> type = BuiltInRegistries.RECIPE_TYPE.get(RECIPE_TYPE_ID);
        if (type == null) return List.of();
        List<WorkshopRecipes.Recipe> out = new ArrayList<>();
        for (RecipeHolder<?> h : level.getRecipeManager().getRecipes()) {
            if (h.value().getType() != type) continue;
            if (KitchenRecipes.INSTANCE.get(h.id()) != null) continue;   // kitchen's own recipe takes precedence
            PotRecipe adapted = adapt(level, h);
            if (adapted != null) out.add(adapted.recipe());
        }
        out.sort(Comparator.comparing(r -> r.id().toString()));
        return out;
    }

    /** Looks up one Farmer's Delight cooking-pot recipe by its recipe id, or empty if not one. */
    public static Optional<PotRecipe> lookup(@Nullable Level level, @Nullable ResourceLocation id) {
        if (!loaded() || level == null || id == null) return Optional.empty();
        RecipeType<?> type = BuiltInRegistries.RECIPE_TYPE.get(RECIPE_TYPE_ID);
        if (type == null) return Optional.empty();
        return level.getRecipeManager().byKey(id)
                .filter(h -> h.value().getType() == type)
                .map(h -> adapt(level, h));
    }

    /**
     * Loads {@code ingredients} into the pot's top slots (0..5) and {@code container} (if any) into its side container
     * slot, exactly as a hand/hopper does. Returns true when every item landed cleanly.
     */
    public static boolean load(ServerLevel level, BlockPos pos, List<ItemStack> ingredients, ItemStack container) {
        if (!isEmpty(level, pos)) return false;
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (top == null) return false;
        IItemHandler side = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH);
        if (ingredients.size() > INGREDIENT_SLOTS || top.getSlots() < INGREDIENT_SLOTS
                || (!container.isEmpty() && (side == null || side.getSlots() <= CONTAINER_SLOT))) return false;
        // Each recipe ingredient occupies a separate slot, including repeated identical items.
        for (int i = 0; i < ingredients.size(); i++)
            if (!top.insertItem(i, ingredients.get(i).copy(), true).isEmpty()) return false;
        if (!container.isEmpty() && !side.insertItem(CONTAINER_SLOT, container.copy(), true).isEmpty()) return false;
        for (int i = 0; i < ingredients.size(); i++) top.insertItem(i, ingredients.get(i).copy(), false);
        if (!container.isEmpty()) side.insertItem(CONTAINER_SLOT, container.copy(), false);
        return true;
    }

    /** Reads the pot's real cooking progress, heat state, and whether a finished meal waits in its output slot. */
    public static PotClock clock(ServerLevel level, BlockPos pos) {
        if (!isPot(level, pos)) return new PotClock(0, 0, false, false);
        BlockEntity be = level.getBlockEntity(pos);
        int cookTime = 0, cookTotal = 0;
        if (be != null) {
            CompoundTag nbt = be.saveWithoutMetadata(level.registryAccess());
            cookTime = nbt.getInt("CookTime");
            cookTotal = nbt.getInt("CookTimeTotal");
        }
        boolean ready = !peekOutput(level, pos).isEmpty();
        return new PotClock(cookTime, cookTotal, heated(level, pos), ready);
    }

    /** Extracts the finished meal stack from the pot's bottom output handler (or empty if none is ready). */
    public static ItemStack takeOutput(ServerLevel level, BlockPos pos) {
        IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        if (out == null) return ItemStack.EMPTY;
        for (int i = 0; i < out.getSlots(); i++) {
            ItemStack s = out.getStackInSlot(i);
            if (!s.isEmpty()) {
                ItemStack got = out.extractItem(i, s.getCount(), false);
                if (!got.isEmpty()) return got;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Drains any leftover crafting remainders (e.g. empty buckets) from the pot's ingredient slots after cooking. */
    public static List<ItemStack> drainRemainders(ServerLevel level, BlockPos pos) {
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (top == null) return List.of();
        List<ItemStack> left = new ArrayList<>();
        for (int i = 0; i < top.getSlots(); i++) {
            ItemStack s = top.getStackInSlot(i);
            if (!s.isEmpty()) {
                ItemStack got = top.extractItem(i, s.getCount(), false);
                if (!got.isEmpty()) left.add(got);
            }
        }
        return left;
    }

    private static ItemStack peekOutput(ServerLevel level, BlockPos pos) {
        IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        if (out == null) return ItemStack.EMPTY;
        return out.getSlots() > OUTPUT_SLOT ? out.getStackInSlot(OUTPUT_SLOT) : ItemStack.EMPTY;
    }

    @Nullable
    private static PotRecipe adapt(Level level, RecipeHolder<?> holder) {
        Recipe<?> r = holder.value();
        ItemStack result = r.getResultItem(level.registryAccess());
        if (result.isEmpty()) return null;
        List<WorkshopRecipes.Ingredient> ings = new ArrayList<>();
        for (Ingredient ing : r.getIngredients()) {
            if (ing.isEmpty()) continue;
            ItemStack[] items = ing.getItems();
            if (items.length == 0) return null;
            Item first = items[0].getItem();
            ings.add(new WorkshopRecipes.Ingredient(first.getDescriptionId(), ing::test, 1, first, null));
        }
        if (ings.isEmpty()) return null;
        int ingredientCount = ings.size();
        ItemStack container = containerOf(r, result);
        if (!container.isEmpty()) {
            Item cItem = container.getItem();
            ings.add(new WorkshopRecipes.Ingredient(cItem.getDescriptionId(), s -> s.is(cItem), 1, cItem, null));
        }
        int cookTicks = cookTimeOf(r);
        WorkshopRecipes.Recipe adapted = new WorkshopRecipes.Recipe("kitchen", holder.id(), result.getItem(),
                Math.max(1, result.getCount()), List.of(), List.copyOf(ings), List.of("pot"), 3,
                cookTicks / 20.0, 15.0, null, List.of(), 0.0, 0.0, Map.of());
        return new PotRecipe(adapted, ingredientCount, container.copyWithCount(1), cookTicks);
    }

    private static ItemStack containerOf(Recipe<?> r, ItemStack result) {
        resolveHandles();
        if (outputContainer != null) {
            try {
                Object got = outputContainer.invoke(r);
                if (got instanceof ItemStack s && !s.isEmpty()) return s.copyWithCount(1);
            } catch (Throwable ignored) {}
        }
        return result.hasCraftingRemainingItem() ? result.getCraftingRemainingItem().copyWithCount(1) : ItemStack.EMPTY;
    }

    private static int cookTimeOf(Recipe<?> r) {
        resolveHandles();
        if (recipeCookTime != null) {
            try {
                int t = (int) recipeCookTime.invoke(r);
                if (t > 0) return t;
            } catch (Throwable ignored) {}
        }
        return DEFAULT_COOK_TICKS;
    }

    private static ItemStack mealOf(@Nullable BlockEntity be) {
        if (be == null) return ItemStack.EMPTY;
        resolveHandles();
        if (potGetMeal != null && be.getClass().getName().equals(POT_BE_CLASS)) {
            try {
                Object got = potGetMeal.invoke(be);
                if (got instanceof ItemStack s) return s;
            } catch (Throwable ignored) {}
        }
        return ItemStack.EMPTY;
    }

    private static boolean allEmpty(@Nullable IItemHandler handler) {
        if (handler == null) return true;
        for (int i = 0; i < handler.getSlots(); i++) {
            if (!handler.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    private static void resolveHandles() {
        if (handlesResolved) return;
        handlesResolved = true;
        outputContainer = ByName.method(RECIPE_CLASS, "getOutputContainer", false, ItemStack.class);
        recipeCookTime = ByName.method(RECIPE_CLASS, "getCookTime", false, int.class);
        potGetMeal = ByName.method(POT_BE_CLASS, "getMeal", false, ItemStack.class);
    }
}
