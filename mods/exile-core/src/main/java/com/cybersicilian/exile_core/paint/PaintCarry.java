package com.cybersicilian.exile_core.paint;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;

/**
 * Paint that moves with its block (docs/dyes.md § Paint, "Moving blocks"): a piston's push or pull, a falling block,
 * a Create contraption. The block leaves its place (its paint is cleared there) and comes back elsewhere, so each mover
 * picks the paint up first and puts it down where the block lands. The mixins in {@code mixin/paint} and
 * {@code mixin/compat/create} call these.
 */
public final class PaintCarry {
    private static final String NBT_POS = "exile_core:paint_pos", NBT_PAINT = "exile_core:paint";

    private PaintCarry() {}

    // ---- Pistons -----------------------------------------------------------------------------------------------

    /** The paint of each block a piston is about to move, by where it is now (read before any of them moves). */
    public static Long2IntMap pickUp(Level level, List<BlockPos> moving) {
        Long2IntOpenHashMap out = new Long2IntOpenHashMap();
        if (level.isClientSide()) return out;
        for (BlockPos p : moving) {
            int paint = Paints.get(level, p);
            if (paint != Paint.NONE) out.put(p.asLong(), paint);
        }
        return out;
    }

    /**
     * A moving piston was set at {@code to}. A moved block, coming from one step back along the move, takes its own
     * paint there (or none, clearing what was left); the piston's head ({@code head}) takes none. The paint stays
     * through the move ({@link Paints#blockChanged}).
     */
    public static void moving(Level level, Long2IntMap pickedUp, BlockPos to, Direction facing, boolean extending, boolean head) {
        if (level.isClientSide()) return;
        BlockPos from = to.relative(extending ? facing.getOpposite() : facing);
        Paints.set(level, to, head ? Paint.NONE : pickedUp.get(from.asLong()));
    }

    // ---- Falling blocks ----------------------------------------------------------------------------------------

    /** A block starts to fall: the entity takes its paint before the block leaves. */
    public static void fall(Level level, BlockPos from, FallingBlockEntity entity) {
        int paint = level.isClientSide() ? Paint.NONE : Paints.get(level, from);
        if (paint != Paint.NONE) entity.setData(Paints.FALLING.get(), paint);
    }

    /** The falling block was set down at {@code at}: its paint goes back on. */
    public static void landed(FallingBlockEntity entity, BlockPos at) {
        Integer paint = entity.getExistingDataOrNull(Paints.FALLING.get());
        if (paint != null && paint != Paint.NONE) Paints.set(entity.level(), at, paint);
    }

    // ---- Contraptions (and anything else that keeps blocks by a local position) --------------------------------

    /** Something that keeps blocks away from the level and their paint with them, by position in its own coordinates. */
    public interface Carrier {
        Long2IntMap exile$paint();
    }

    /** The paint at world {@code pos}, kept under {@code local} in {@code into}. */
    public static void pickUp(Level level, BlockPos pos, BlockPos local, Long2IntMap into) {
        int paint = level.isClientSide() ? Paint.NONE : Paints.get(level, pos);
        if (paint != Paint.NONE) into.put(local.asLong(), paint);
    }

    /** Puts {@code paint} back on the block at {@code at}. */
    public static void putDown(Level level, BlockPos at, int paint) { Paints.set(level, at, paint); }

    public static void write(Long2IntMap paints, CompoundTag tag) {
        if (paints.isEmpty()) return;
        long[] pos = new long[paints.size()];
        int[] paint = new int[paints.size()];
        int i = 0;
        for (Long2IntMap.Entry e : paints.long2IntEntrySet()) {
            pos[i] = e.getLongKey();
            paint[i++] = e.getIntValue();
        }
        tag.put(NBT_POS, new LongArrayTag(pos));
        tag.put(NBT_PAINT, new IntArrayTag(paint));
    }

    public static void read(CompoundTag tag, Long2IntMap into) {
        into.clear();
        long[] pos = tag.getLongArray(NBT_POS);
        int[] paint = tag.getIntArray(NBT_PAINT);
        for (int i = 0; i < Math.min(pos.length, paint.length); i++) into.put(pos[i], paint[i]);
    }
}
