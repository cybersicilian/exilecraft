package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.OperatorCredit;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.crafting.rules.LargeGridRecipes;
import com.cybersicilian.exile_core.recipes.Patterns;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Where machine mods report a finished recipe to {@link MachineBuilding#firstRun} (#81). Their recipes no longer carry
 * their ids in 1.21.1 (a {@link RecipeHolder} does, and machines keep only the value), so the id is found by the
 * recipe's identity in the server's {@link RecipeManager}, indexed once per reload. Callers, all mixins under
 * {@code mixin/compat}: Create's processing recipes as they roll their results while a Create machine ticks
 * ({@code create.SmartTickerMixin}, {@code create.ProcessingOutputMixin}), AE2's inscriber and charger, and the Oritech
 * fork's {@code MachineBlockEntity.craftItem} and particle accelerator. Create's mechanical crafter hands over the
 * matched {@link RecipeHolder} itself ({@link #tryCrafterRun}). Machines with no recipes (Create's arm, blaze
 * burner, water wheels, steam engine, schematicannon; Oritech's particle collector and reactor) pay once, the first
 * time they do their job, under the pseudo recipe {@code exile_core:first_run/<namespace>/<block>} ({@link #worked},
 * #1378). Server thread only.
 */
public final class MachineRuns {
    private static final ThreadLocal<BlockEntity> TICKING = new ThreadLocal<>();
    private static final ResourceLocation CRUSHER = ResourceLocation.fromNamespaceAndPath("create", "crushing_wheel_controller");
    private static final ClassValue<Method> CURRENT_RECIPE = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("getCurrentRecipe");
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    };
    /**
     * Machine recipe types that make by their own recipe what the grid makes, and so need the hand recipe's pattern
     * (#2575): Oritech's assembler ({@code late-tech.csv}: "kept recipes run the grid's recipe faster").
     */
    private static final Set<ResourceLocation> GRID_MIRRORS = Set.of(ResourceLocation.fromNamespaceAndPath("oritech", "assembler"));
    private static final ClassValue<Method> RESULTS = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("getResults");
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    };
    private static RecipeManager indexed;
    private static Map<Recipe<?>, ResourceLocation> ids = Map.of();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            indexed = null;
            ids = Map.of();
            TICKING.remove();
        });
    }

    private MachineRuns() {}

    /** Read the host's actual connected set at completion. Adjacent loose addons don't count. */
    public static void processed(BlockEntity be) {
        if (!OperatorCredit.attended(be) || !(be.getLevel() instanceof ServerLevel level)) return;
        var subjects = new java.util.LinkedHashSet<String>();
        String host = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString();
        subjects.add(host);
        if (EndgameMachines.call(be, "getConnectedAddons") instanceof List<?> addons) {
            for (Object entry : addons) {
                if (!(entry instanceof BlockPos pos) || !level.hasChunkAt(pos)) continue;
                String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
                switch (id) {
                    case "oritech:machine_speed_addon", "oritech:machine_efficiency_addon",
                         "oritech:machine_yield_addon" -> subjects.add(id);
                }
            }
        }
        if (host.equals("oritech:refinery_block")
                && EndgameMachines.call(be, "getModuleCount") instanceof Number n && n.intValue() > 0)
            subjects.add("oritech:refinery_module_block");
        OperatorCredit.finish(be, subjects.toArray(String[]::new));
    }

    /** Marks {@code be} as the machine ticking on this thread (null when its tick ends). */
    public static void ticking(@Nullable BlockEntity be) {
        TICKING.set(be);
    }

    /** The crafter matched a recipe and actually assembled a nonempty result. */
    public static void assembled(ItemStack result) {
        BlockEntity be = TICKING.get();
        if (be != null && result != null && !result.isEmpty()) OperatorCredit.completed(be);
    }

    /** A recipe rolled its results on this thread: credited to the machine ticking now, if any. */
    public static void rolled(Recipe<?> recipe) {
        BlockEntity be = TICKING.get();
        if (be != null) ran(be, recipe);
    }

    /** An optional part maker gets the finishing crafter and its awake owner, never a client preview. */
    @FunctionalInterface
    public interface PartMaker {
        @Nullable ItemStack make(ServerLevel level, BlockPos pos, UUID owner, net.minecraft.world.item.crafting.CraftingInput input);
    }

    private static volatile PartMaker partMaker;

    public static void partMaker(PartMaker maker) { partMaker = maker; }

    @Nullable
    public static ItemStack precisionPart(net.minecraft.world.item.crafting.CraftingInput input) {
        var maker = partMaker;
        BlockEntity be = TICKING.get();
        if (maker == null || be == null || !(be.getLevel() instanceof ServerLevel level)) return null;
        UUID id = owner(level, be);
        if (id == null) return null;
        var player = Characters.awake(level.getServer(), id);
        if (player == null || !com.cybersicilian.exile_core.skills.ExileSkills.has(player,
                com.cybersicilian.exile_core.skills.EngineeringWavePerks.TOLERANCES)) return null;
        return maker.make(level, be.getBlockPos(), id, input);
    }

    /**
     * Create tries mechanical crafting even when the regular match was refused. Both attempts must
     * use the same learned pattern and first-run ID. A removed hand recipe cannot unlock its copy.
     */
    public static boolean tryCrafterRun(RecipeHolder<?> holder) {
        BlockEntity be = TICKING.get();
        if (be == null || !(be.getLevel() instanceof ServerLevel level)) return true;
        String id = holder.id().toString();
        String hand = LargeGridRecipes.handId(id);
        if (!hand.equals(id)) {
            holder = level.getRecipeManager().byKey(ResourceLocation.parse(hand)).orElse(null);
            if (holder == null || !(holder.value() instanceof GridShapedRecipe)) return false;
        }
        if (!mayRun(be, holder)) return false;
        ranHolder(be, holder);
        return true;
    }

    /**
     * Whether the machine {@code be} may run {@code holder} (#2570, #2575; AE2's molecular assembler names itself): a
     * crafting recipe only once its owner knows the pattern. A client: yes.
     */
    public static boolean mayRun(BlockEntity be, RecipeHolder<?> holder) {
        if (!(be.getLevel() instanceof ServerLevel level)) return true;
        return Patterns.machineMay(level, be.getBlockPos(), owner(level, be), holder);
    }

    /**
     * Whether the machine {@code be} may run its own {@code recipe} (#2575): only a recipe type that mirrors the grid
     * ({@link #GRID_MIRRORS}) asks, and then {@link Patterns#machineMayMake} for what it makes. Anything else, or a
     * client: yes.
     */
    public static boolean mayMake(BlockEntity be, Recipe<?> recipe) {
        if (!(be.getLevel() instanceof ServerLevel level)) return true;
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        if (type == null || !GRID_MIRRORS.contains(type)) return true;
        return Patterns.machineMayMake(level, be.getBlockPos(), owner(level, be), made(level, recipe));
    }

    /** What {@code recipe} makes first: the Oritech fork's {@code getResults()} (its result item is empty), else vanilla's. */
    private static ItemStack made(ServerLevel level, Recipe<?> recipe) {
        Method m = RESULTS.get(recipe.getClass());
        if (m != null) {
            try {
                if (m.invoke(recipe) instanceof List<?> results && !results.isEmpty()
                        && results.get(0) instanceof ItemStack first) return first;
            } catch (ReflectiveOperationException ignored) {
                // a fork change: fall back to the vanilla result
            }
        }
        return recipe.getResultItem(level.registryAccess());
    }

    @Nullable
    private static UUID owner(ServerLevel level, BlockEntity be) {
        BlockEntity owned = owned(level, be);
        return owned == null ? null : owned.getData(CompatAttachments.MACHINE_OWNER);
    }

    /** The machine {@code be} finished the recipe {@code holder} names: its owner's first run of it pays. */
    public static void ranHolder(BlockEntity be, @Nullable RecipeHolder<?> holder) {
        if (holder == null || !(be.getLevel() instanceof ServerLevel level)) return;
        com.cybersicilian.exile_core.multiblock.form.Fittings.completed(level, be);
        BlockEntity owned = owned(level, be);
        if (owned != null) MachineBuilding.firstRun(level, owned.getBlockPos(), holder.id());
    }

    /**
     * A machine with no recipes did its job (#1378): its owner's one first run of it pays, under
     * {@code exile_core:first_run/<namespace>/<block>}. Returns whether nothing is left to try on this block entity
     * (paid, owned by nobody, or not a server machine), so a hook on a ticking path can stop calling; false while the
     * owner is offline or asleep.
     */
    public static boolean worked(BlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) return true;
        BlockEntity owned = owned(level, be);
        if (owned == null) return true;
        if (Characters.awake(level.getServer(), owned.getData(CompatAttachments.MACHINE_OWNER)) == null) return false;
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(owned.getBlockState().getBlock());
        MachineBuilding.firstRun(level, owned.getBlockPos(), ResourceLocation.fromNamespaceAndPath(
                ExileCore.MODID, "first_run/" + block.getNamespace() + "/" + block.getPath()));
        return true;
    }

    /** The machine {@code be} finished {@code recipe}: its owner's first run of it pays. */
    public static void ran(BlockEntity be, @Nullable Recipe<?> recipe) {
        if (recipe == null || !(be.getLevel() instanceof ServerLevel level)) return;
        com.cybersicilian.exile_core.multiblock.form.Fittings.completed(level, be);
        BlockEntity owned = owned(level, be);
        if (owned == null) return;
        ResourceLocation id = id(level, recipe);
        if (id != null) MachineBuilding.firstRun(level, owned.getBlockPos(), id);
    }

    /** The Oritech fork's machines name their running recipe {@code getCurrentRecipe()}; found without its classes. */
    public static void ranCurrent(BlockEntity be) {
        Method m = CURRENT_RECIPE.get(be.getClass());
        if (m == null) return;
        try {
            if (m.invoke(be) instanceof Recipe<?> recipe) ran(be, recipe);
        } catch (ReflectiveOperationException ignored) {
            // a fork change: the first run goes unpaid, nothing else breaks
        }
    }

    /**
     * The block entity whose placer owns the machine: {@code be} itself, or for Create's crushing wheels (whose work
     * happens in the controller between them, a block nobody places) a wheel beside it.
     */
    @Nullable
    private static BlockEntity owned(ServerLevel level, BlockEntity be) {
        if (be.hasData(CompatAttachments.MACHINE_OWNER)) return be;
        if (!CRUSHER.equals(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()))) return null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = be.getBlockPos().relative(d);
            BlockEntity wheel = level.getBlockEntity(at);
            if (wheel != null && wheel.hasData(CompatAttachments.MACHINE_OWNER)) return wheel;
        }
        return null;
    }

    @Nullable
    private static ResourceLocation id(ServerLevel level, Recipe<?> recipe) {
        RecipeManager manager = level.getRecipeManager();
        if (manager != indexed) {
            Map<Recipe<?>, ResourceLocation> byValue = new IdentityHashMap<>();
            for (RecipeHolder<?> h : manager.getRecipes()) byValue.put(h.value(), h.id());
            ids = byValue;
            indexed = manager;
        }
        return ids.get(recipe);
    }
}
