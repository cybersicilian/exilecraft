package com.cybersicilian.exile_core.wiring;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Actuators (#3388, wiring S2 of #2498; design document, "Wiring instead of redstone"): Terraria's actuator, a part set
 * into any plain block beside a signal wire. While a signal tile beside it gives out toward it (a lit colour on a side
 * that gives out, {@link WireBundleBlockEntity#signalOut}), the block steps aside: it becomes an
 * {@link ActuatedBlock} holding its state, passable and see-through; when the wire goes dark it comes back.
 *
 * <p>The level keeps the actuated positions (this saved data), so the block itself stays the vanilla block while it is
 * solid. Only signal wires work an actuator, not loose redstone: wires are what replace redstone. Blocks with a block
 * entity, unbreakable blocks and wire tiles take no actuator. The wire cutters take one out; breaking the block drops it.
 */
public final class Actuators extends SavedData {
    static final String NAME = "exile_core_actuators";

    private final LongSet at = new LongOpenHashSet();

    public static Actuators get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Actuators::new, Actuators::load, null), NAME);
    }

    public boolean has(BlockPos pos) { return at.contains(pos.asLong()); }

    public boolean isEmpty() { return at.isEmpty(); }

    /** Sets an actuator into {@code pos}; false when one is there already. */
    public boolean add(BlockPos pos) {
        boolean added = at.add(pos.asLong());
        if (added) setDirty();
        return added;
    }

    /** Takes the actuator out of {@code pos}; false when there was none. */
    public boolean remove(BlockPos pos) {
        boolean removed = at.remove(pos.asLong());
        if (removed) setDirty();
        return removed;
    }

    /** Whether {@code state} can take an actuator: a plain, breakable block that is not a wire tile or a ghost. */
    public static boolean fits(BlockState state, Level level, BlockPos pos) {
        return !state.isAir() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0
                && !(state.getBlock() instanceof WireBundleBlock) && !(state.getBlock() instanceof ActuatedBlock)
                && state.getFluidState().isEmpty();
    }

    /** Whether a signal tile beside {@code pos} gives a lit signal toward it. */
    public static boolean litToward(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.isLoaded(n) && level.getBlockEntity(n) instanceof WireBundleBlockEntity be && be.isSignal()
                    && be.signalOut(d.getOpposite()) > 0) {
                return true;
            }
        }
        return false;
    }

    /** A signal tile at {@code tile} flipped: settle each actuated block beside it. */
    static void around(ServerLevel level, BlockPos tile) {
        Actuators a = get(level);
        if (a.isEmpty()) return;
        for (Direction d : Direction.values()) {
            BlockPos n = tile.relative(d);
            if (a.has(n)) settle(level, n);
        }
    }

    /**
     * Brings the actuated block at {@code pos} in step with its wires: a ghost while a wire beside it is lit, its own
     * block otherwise. Does nothing where no actuator is set.
     */
    public static void settle(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !get(level).has(pos)) return;
        boolean lit = litToward(level, pos);
        BlockState here = level.getBlockState(pos);
        if (here.getBlock() instanceof ActuatedBlock) {
            if (!lit && level.getBlockEntity(pos) instanceof ActuatedBlockEntity ghost) {
                level.setBlock(pos, ghost.held(), Block.UPDATE_ALL);
            }
        } else if (lit && fits(here, level, pos)) {
            level.setBlock(pos, Wiring.ACTUATED.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof ActuatedBlockEntity ghost) ghost.hold(here);
        }
    }

    /** Breaking an actuated block drops its actuator with it. */
    static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        if (get(level).remove(pos) && !e.getPlayer().getAbilities().instabuild) {
            Block.popResource(level, pos, new ItemStack(Wiring.ACTUATOR.get()));
        }
    }

    static Actuators load(CompoundTag tag, HolderLookup.Provider provider) {
        Actuators a = new Actuators();
        for (long p : tag.getLongArray("at")) a.at.add(p);
        return a;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putLongArray("at", at.toLongArray());
        return tag;
    }
}
