package com.cybersicilian.exile_core.compat;

import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Where machine mods report a finished recipe to {@link MachineBuilding#firstRun} (#81). Their recipes no longer carry
 * their ids in 1.21.1 (a {@link RecipeHolder} does, and machines keep only the value), so the id is found by the
 * recipe's identity in the server's {@link RecipeManager}, indexed once per reload. Callers, all mixins under
 * {@code mixin/compat}: Create's processing recipes as they roll their results while a Create machine ticks
 * ({@code create.SmartTickerMixin}, {@code create.ProcessingOutputMixin}), AE2's inscriber and charger, and the Oritech
 * fork's {@code MachineBlockEntity.craftItem}. Server thread only.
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
    private static RecipeManager indexed;
    private static Map<Recipe<?>, ResourceLocation> ids = Map.of();

    private MachineRuns() {}

    /** Marks {@code be} as the machine ticking on this thread (null when its tick ends). */
    public static void ticking(@Nullable BlockEntity be) {
        TICKING.set(be);
    }

    /** A recipe rolled its results on this thread: credited to the machine ticking now, if any. */
    public static void rolled(Recipe<?> recipe) {
        BlockEntity be = TICKING.get();
        if (be != null) ran(be, recipe);
    }

    /** The machine {@code be} finished {@code recipe}: its owner's first run of it pays. */
    public static void ran(BlockEntity be, @Nullable Recipe<?> recipe) {
        if (recipe == null || !(be.getLevel() instanceof ServerLevel level)) return;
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
