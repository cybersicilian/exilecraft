package com.cybersicilian.exile_core.food.larder;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Another mod's fermenting vessel on the cellar's board and courier (#2731): one adapter per mod ({@link BrewinKeg},
 * {@link VineryBarrel}), each live only while its mod is loaded. Nothing here names the mods' classes, so Exile Core
 * needs no compile dependency, as their mixins don't.
 *
 * <p>The vessel keeps its own time: the cellar only reads it. Its clock is read by name from the block entity's own
 * int fields (the names each adapter read off its mod's jar, #2739), else from its screen's {@link ContainerData}
 * (0 done, 1 whole, the order both mods use; Vinery's whole is only there); a clock that can't be read leaves the
 * row off until the ferment is ready. What is
 * finished is what its bottom face gives, as by hand ({@code HandFed}), so the courier takes only finished goods.
 *
 * <p>A vessel that has fermented once can be kept going ({@link #refill}, {@link #load}, #2739): the keg is; the
 * barrel is not yet.
 */
abstract class Ferment {
    /** Every adapter. */
    static final List<Ferment> ALL = List.of(new BrewinKeg(), new VineryBarrel());

    /** Ticks done and the whole ferment. */
    record Clock(int done, int whole) {
        int left() { return Math.max(0, whole - done); }
    }

    private static final Map<String, Optional<Field>> FIELDS = new ConcurrentHashMap<>();

    private final String mod;
    private final ResourceLocation type;
    private final List<String> doneFields, wholeFields;

    Ferment(String mod, String type, List<String> doneFields, List<String> wholeFields) {
        this.mod = mod;
        this.type = ResourceLocation.fromNamespaceAndPath(mod, type);
        this.doneFields = doneFields;
        this.wholeFields = wholeFields;
    }

    /** The adapter for {@code be}, if it is one of the vessels and its mod is loaded. */
    static Optional<Ferment> of(BlockEntity be) {
        for (Ferment f : ALL) if (f.is(be)) return Optional.of(f);
        return Optional.empty();
    }

    static boolean any(BlockEntity be) { return of(be).isPresent(); }

    boolean is(BlockEntity be) {
        return ModList.get().isLoaded(mod) && type.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()));
    }

    /** What it ferments, for the row: empty when it can't tell (the row shows the vessel). */
    abstract ItemStack brewing(ServerLevel level, BlockEntity be);

    /** Its finished goods, left in it: what its bottom face would give. */
    ItemStack ready(ServerLevel level, BlockPos at) {
        return take(level, at, true);
    }

    /** Takes its finished goods out (the courier). */
    ItemStack takeReady(ServerLevel level, BlockPos at) {
        return take(level, at, false);
    }

    private static ItemStack take(ServerLevel level, BlockPos at, boolean simulate) {
        IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.DOWN);
        if (out == null) return ItemStack.EMPTY;
        for (int slot = 0; slot < out.getSlots(); slot++) {
            ItemStack got = out.extractItem(slot, out.getStackInSlot(slot).getCount(), simulate);
            if (!got.isEmpty()) return got;
        }
        return ItemStack.EMPTY;
    }

    /**
     * What the vessel still lacks to ferment its last batch again (#2739, Ian 2026-12-11: the courier keeps a started
     * keg or barrel going, items and the keg's fluid): one test per load, in the order they go in. Empty while it
     * ferments, holds finished goods or a drink still to pour, has never been started, or lacks nothing. The courier
     * never starts a vessel: with no last batch there is nothing to refill. By default a vessel is not refilled.
     */
    List<Predicate<ItemStack>> refill(ServerLevel level, BlockEntity be) {
        return List.of();
    }

    /**
     * The courier sets one load into the vessel as a hand would: {@code item} shrinks by what went in. Returns what
     * comes back from it (an emptied bucket), else {@link ItemStack#EMPTY}.
     */
    ItemStack load(ServerLevel level, BlockPos at, ItemStack item) {
        return ItemStack.EMPTY;
    }

    /** Its clock while a ferment runs (some done, more to go), else null. */
    @Nullable Clock clock(BlockEntity be) {
        int done = read(be, doneFields), whole = read(be, wholeFields);
        if (done < 0 || whole <= 0) {
            ContainerData data = data(be);
            if (data == null || data.getCount() < 2) return null;
            done = data.get(0);
            whole = data.get(1);
        }
        return done > 0 && whole > 0 && done < whole ? new Clock(done, whole) : null;
    }

    /** The first of {@code names} that is an int field on the vessel, or -1. */
    private static int read(BlockEntity be, List<String> names) {
        for (String name : names) {
            Optional<Field> f = field(be.getClass(), name);
            if (f.isEmpty() || f.get().getType() != int.class) continue;
            try {
                return f.get().getInt(be);
            } catch (IllegalAccessException | RuntimeException e) {
                return -1;
            }
        }
        return -1;
    }

    private static @Nullable ContainerData data(BlockEntity be) {
        for (Class<?> c = be.getClass(); c != null && c != BlockEntity.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!ContainerData.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    return (ContainerData) f.get(be);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static Optional<Field> field(Class<?> owner, String name) {
        return FIELDS.computeIfAbsent(owner.getName() + "#" + name, k -> {
            for (Class<?> c = owner; c != null && c != BlockEntity.class; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return Optional.of(f);
                } catch (NoSuchFieldException | RuntimeException e) {
                    // up a class
                }
            }
            return Optional.empty();
        });
    }
}
