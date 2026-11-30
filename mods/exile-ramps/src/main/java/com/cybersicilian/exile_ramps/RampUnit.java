package com.cybersicilian.exile_ramps;

import com.cybersicilian.exile_ramps.RampShapes.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * The cells one placement lays, which go together when any one is broken. A straight ramp is
 * {@link RampBlock#LENGTH} cells in a line. A corner is a {@code LENGTH}-square where a ramp meets the side of one
 * crossing it (Ian: "ramps should be able to do corners between ramps too"): {@link Kind#OUTER} round the corner of
 * a raised platform, where the slope falls away two ways (a hip), and {@link Kind#INNER} into an inside corner, where
 * it climbs two ways (a valley).
 *
 * <p>Cell {@code (a, b)} sits {@code a} cells down the {@code uphill} slope from {@code origin} and {@code b} cells down
 * the {@code across} one. Its level is {@code LENGTH - max(a, b)} in a hip and {@code LENGTH - min(a, b)} in a valley,
 * so the corner's edges run on into the ramps beside it. Only the diagonal cells are corner-shaped; the rest are
 * ordinary straight cells climbing one way or the other.
 *
 * @param across for a straight ramp, unused (counter-clockwise of {@code uphill})
 */
public record RampUnit(BlockPos origin, Direction uphill, Direction across, Kind kind) {
    private static final int L = RampBlock.LENGTH;

    /** A straight ramp climbing {@code uphill} whose top cell is {@code top}. */
    public static RampUnit straight(BlockPos top, Direction uphill) {
        return new RampUnit(top, uphill, uphill.getCounterClockWise(), Kind.STRAIGHT);
    }

    /**
     * What placing a ramp climbing {@code uphill}, top cell at {@code top}, lays: a hip if the top runs into the side
     * of a crossing ramp, a valley if the foot does, else a straight ramp; each only if all its cells are
     * {@code free}, and null if none fits.
     */
    @Nullable
    public static RampUnit plan(BlockGetter level, BlockPos top, Direction uphill, Predicate<BlockPos> free) {
        RampUnit[] options = {
                corner(level, top.relative(uphill), uphill, Kind.OUTER),
                corner(level, top.relative(uphill, -L), uphill, Kind.INNER),
                straight(top, uphill)};
        for (RampUnit unit : options) {
            if (unit != null && unit.cells().stream().allMatch(free)) return unit;
        }
        return null;
    }

    /** The corner a ramp climbing {@code uphill} makes with the crossing ramp at {@code side}, if there is one. */
    @Nullable
    private static RampUnit corner(BlockGetter level, BlockPos side, Direction uphill, Kind kind) {
        BlockState crossing = level.getBlockState(side);
        if (!(crossing.getBlock() instanceof RampBlock) || crossing.getValue(RampBlock.SHAPE) != StairsShape.STRAIGHT) return null;
        Direction across = crossing.getValue(RampBlock.FACING);
        if (across.getAxis() == uphill.getAxis()) return null;
        BlockPos crossingTop = side.relative(across, L - crossing.getValue(RampBlock.PIECE));
        BlockPos origin = kind == Kind.OUTER ? crossingTop.relative(uphill, -1) : crossingTop.relative(uphill, L);
        return new RampUnit(origin, uphill, across, kind);
    }

    /** The unit the ramp cell at {@code pos} belongs to: as placed, or for a lone cell the straight ramp it is part of. */
    public static RampUnit at(BlockGetter level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof RampBlockEntity be && be.unit() != null && be.unit().contains(pos)) {
            return be.unit();
        }
        Direction facing = state.getValue(RampBlock.FACING);
        return straight(pos.relative(facing, L - state.getValue(RampBlock.PIECE)), facing);
    }

    public List<BlockPos> cells() {
        List<BlockPos> cells = new ArrayList<>();
        for (int a = 0; a < L; a++) {
            for (int b = 0; b < width(); b++) cells.add(cell(a, b));
        }
        return cells;
    }

    public boolean contains(BlockPos pos) {
        int a = down(pos, uphill), b = down(pos, across);
        return pos.getY() == origin.getY() && a >= 0 && a < L && b >= 0 && b < width();
    }

    /** Cell {@code pos}'s state: {@code base} with its facing, level and shape. */
    public BlockState stateAt(BlockState base, BlockPos pos) {
        int a = down(pos, uphill), b = kind == Kind.STRAIGHT ? 0 : down(pos, across);
        if (kind == Kind.STRAIGHT) return cell(base, uphill, L - a, StairsShape.STRAIGHT);
        int level = L - (kind == Kind.OUTER ? Math.max(a, b) : Math.min(a, b));
        if (a == b) {
            boolean left = across == uphill.getCounterClockWise();
            StairsShape shape = kind == Kind.OUTER ? (left ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT)
                    : (left ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT);
            return cell(base, uphill, level, shape);
        }
        boolean climbsUphill = kind == Kind.OUTER ? a > b : a < b;
        return cell(base, climbsUphill ? uphill : across, level, StairsShape.STRAIGHT);
    }

    private int width() {
        return kind == Kind.STRAIGHT ? 1 : L;
    }

    private BlockPos cell(int a, int b) {
        return origin.relative(uphill, -a).relative(across, -b);
    }

    /** How many cells {@code pos} lies from the origin, against {@code direction}. */
    private int down(BlockPos pos, Direction direction) {
        BlockPos d = pos.subtract(origin);
        return -(d.getX() * direction.getStepX() + d.getZ() * direction.getStepZ());
    }

    private static BlockState cell(BlockState base, Direction facing, int level, StairsShape shape) {
        return base.setValue(RampBlock.FACING, facing).setValue(RampBlock.PIECE, level).setValue(RampBlock.SHAPE, shape);
    }
}
