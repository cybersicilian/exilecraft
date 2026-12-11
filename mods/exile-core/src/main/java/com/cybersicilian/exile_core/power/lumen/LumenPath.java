package com.cybersicilian.exile_core.power.lumen;

import com.cybersicilian.exile.rules.belt.Lumen;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * The cells a lumen runs through (#2419), from its lens outward: straight, through air, glass and anything with no
 * collision, turned 90 degrees by a Laser Mirror ({@code #oritech:laser_mirrors}, by tag and state property names, so
 * Core needs no compile dependency on the fork), and stopped by any other solid block, which is its {@link #end}.
 *
 * <p>Distance along it is in blocks from the lens's centre: cell {@code i}'s centre is at {@code i + 1}, and the far end
 * at {@link #length()}. Cells that are solid but passed (glass, panes, mirrors) are {@link #solid}: items and fluids go
 * through them; a creature is moved across them to the next open cell.
 */
public final class LumenPath {
    /** Oritech's mirrors; the Laser Mirror turns the beam out of its FACING (or its switched face while powered). */
    static final TagKey<Block> MIRRORS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("oritech", "laser_mirrors"));

    private final BlockPos lens;
    private final List<BlockPos> cells;
    private final BitSet solid;
    private final @Nullable BlockPos end;
    private final @Nullable Direction endFace;
    private final Map<BlockPos, Integer> index = new HashMap<>();
    private final @Nullable AABB bounds;

    LumenPath(BlockPos lens, List<BlockPos> cells, BitSet solid, @Nullable BlockPos end, @Nullable Direction endFace) {
        this.lens = lens.immutable();
        this.cells = List.copyOf(cells);
        this.solid = solid;
        this.end = end;
        this.endFace = endFace;
        AABB box = null;
        for (int i = 0; i < this.cells.size(); i++) {
            BlockPos c = this.cells.get(i);
            index.put(c, i);
            box = box == null ? new AABB(c) : box.minmax(new AABB(c));
        }
        this.bounds = box;
    }

    static LumenPath empty(BlockPos lens) {
        return new LumenPath(lens, List.of(), new BitSet(), null, null);
    }

    /** A path rebuilt on the client from the cells the server sent; it knows no end block and no solid cells. */
    static LumenPath ofCells(BlockPos lens, List<BlockPos> cells) {
        return new LumenPath(lens, cells, new BitSet(), null, null);
    }

    /** Traces the lumen of the lens at {@code lens} facing {@code facing}, through loaded blocks only. */
    static LumenPath trace(Level level, BlockPos lens, Direction facing) {
        List<BlockPos> cells = new ArrayList<>();
        BitSet solid = new BitSet();
        BlockPos at = lens;
        Direction dir = facing;
        int left = Lumen.REACH;
        int turns = 0;
        while (left > 0) {
            BlockPos next = at.relative(dir);
            if (!level.isLoaded(next)) break;
            BlockState s = level.getBlockState(next);
            boolean mirror = s.is(MIRRORS);
            if (!mirror && !passes(level, next, s)) return new LumenPath(lens, cells, solid, next.immutable(), dir.getOpposite());
            if (!s.getCollisionShape(level, next).isEmpty()) solid.set(cells.size());
            cells.add(next.immutable());
            left--;
            at = next;
            if (mirror) {
                Direction out = mirrorOut(s);
                if (out == null || out == dir.getOpposite() || ++turns > Lumen.MAX_TURNS) break;
                dir = out;
                left = Lumen.afterTurn(left);
            }
        }
        return new LumenPath(lens, cells, solid, null, null);
    }

    /** Light passes air, glass, panes and anything a creature walks through (grass, torches, water). */
    private static boolean passes(Level level, BlockPos at, BlockState s) {
        return s.isAir() || s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES) || s.getCollisionShape(level, at).isEmpty();
    }

    /** The side a mirror sends the lumen out of: its switched face while powered (#1346), else its FACING. */
    private static @Nullable Direction mirrorOut(BlockState s) {
        if (s.getBlock().getStateDefinition().getProperty("switched") instanceof DirectionProperty switched
                && s.getOptionalValue(BlockStateProperties.POWERED).orElse(false)) {
            return s.getValue(switched);
        }
        return s.getOptionalValue(BlockStateProperties.FACING).orElse(null);
    }

    public List<BlockPos> cells() {
        return cells;
    }

    /** The far end in blocks from the lens's centre. */
    public double length() {
        return cells.size();
    }

    /** How many times a mirror turns the lumen (the engine's {@code hops}, #3178). */
    public int turns() {
        int n = 0;
        for (int i = 1; i < cells.size(); i++) if (dir(i) != dir(i - 1)) n++;
        return n;
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    /** The block the lumen stops at, which it delivers into; null when it ends in the open. */
    public @Nullable BlockPos end() {
        return end;
    }

    /** The face of {@link #end} the lumen meets. */
    public @Nullable Direction endFace() {
        return endFace;
    }

    public boolean solid(int i) {
        return solid.get(i);
    }

    /** The cell's place along the lumen, or null when {@code at} is not one of its cells. */
    public @Nullable Integer index(BlockPos at) {
        return index.get(at);
    }

    /** A box round every cell, for the one sweep a tick; null when there are none. */
    public @Nullable AABB bounds() {
        return bounds;
    }

    /** The way the lumen runs into cell {@code i} (from the cell before, or from the lens). */
    public Direction dir(int i) {
        BlockPos from = i == 0 ? lens : cells.get(i - 1);
        BlockPos to = cells.get(i);
        Direction d = Direction.fromDelta(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
        return d == null ? Direction.NORTH : d;
    }

    /** The point {@code d} blocks along the lumen, in world space. */
    public Vec3 point(double d) {
        if (cells.isEmpty() || d <= 0) return Vec3.atCenterOf(lens);
        if (d >= cells.size()) return Vec3.atCenterOf(cells.get(cells.size() - 1));
        int k = (int) Math.floor(d);
        Vec3 a = Vec3.atCenterOf(k == 0 ? lens : cells.get(k - 1));
        Vec3 b = Vec3.atCenterOf(cells.get(k));
        return a.lerp(b, d - k);
    }

    /** Whether {@code other} runs through the same cells to the same end. */
    boolean same(LumenPath other) {
        return cells.equals(other.cells) && solid.equals(other.solid) && java.util.Objects.equals(end, other.end)
                && endFace == other.endFace;
    }
}
