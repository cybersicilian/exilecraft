package com.cybersicilian.exile_core.keep;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block entity whose block keeps its state on the item (Ian, 29 Nov 2026: "this is a general property"). Breaking
 * the block, in survival or creative, drops the block's item carrying everything this block entity saves except
 * {@link #spilledKeys()}, and placing that item again restores it. See {@link KeptState} for the mechanism.
 *
 * <p>Contents spill instead of travelling: a block that drops its inventory when broken names those save keys in
 * {@link #spilledKeys()}, so the item never carries a second copy (no dupes, no portable chests). A block whose
 * item is only worth carrying when changed (a stump with no cells bought) needs nothing more: an item that would
 * carry the same state as a freshly placed block carries none, so plain items still stack.
 *
 * <p>Every block entity in our mods implements this or is marked {@link Exempt} with a reason;
 * {@code tools/audit/keeps_state.py} fails the build otherwise.
 */
public interface KeepsState {
    /** Save keys holding contents that spill on breaking; they never travel on the item. */
    default Set<String> spilledKeys() { return Set.of(); }

    /** True when the block drops its own item in code (not through its loot table), so no loot is touched. */
    default boolean dropsItselfInCode() { return false; }

    /** True when that code drop runs in creative too, so nothing is added there either (our own blocks do this). */
    default boolean dropsInCreative() { return dropsItselfInCode(); }

    /**
     * The state that travels, given everything the block entity saves minus {@link #spilledKeys()}; null keeps
     * nothing. A block whose contents live elsewhere (a part of a connected tank, whose fluid sits on the tank's
     * controller) builds its own share here instead of copying its save.
     */
    @Nullable
    default CompoundTag travelling(BlockEntity be, CompoundTag saved, HolderLookup.Provider registries) { return saved; }

    /**
     * True when the block's own removal rewrites the state before a player's survival loot reads it (Create's tanks
     * split their fluid in {@code onRemove}, which runs before {@code playerDestroy}), so the state is read at the
     * break event instead. Drops computed before removal (explosions, {@code destroyBlock}, drills) read it live.
     */
    default boolean changedByRemoval() { return false; }

    /** A block entity that keeps nothing on an item, for a stated reason (a worksite, an unbreakable fixture). */
    @Retention(RetentionPolicy.SOURCE)
    @Target(ElementType.TYPE)
    @interface Exempt {
        String value();
    }
}
