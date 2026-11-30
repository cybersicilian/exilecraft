package com.cybersicilian.exile_ramps;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The shapes of one ramp cell. A ramp climbs one block over {@link RampBlock#LENGTH} cells, so a cell at level
 * {@code p} (1 at the foot, {@code LENGTH} against the step) runs from {@code (p - 1) / LENGTH} to {@code p / LENGTH}
 * of a block high. A cell is one of three {@link Kind}s, each with a high side {@code D}: a straight cell is high along
 * D's edge, an outer corner (hip) only at the corner of D and its counter-clockwise neighbour, and an inner corner
 * (valley) along both of those edges.
 *
 * <p>Minecraft collides with boxes only, so each cell's slope is a staircase of risers one sixteenth of a block high:
 * anything that can step up a sixteenth (every mob, mount and player, and any vehicle entity with a step height) rides
 * up without a jolt. Each riser sits half a tread early, so the stepped surface stays within a thirty-second of the
 * drawn slope. The outline uses half as many risers, and the occlusion shape (face culling, light) stays wholly under
 * the drawn slope, so a ramp beside a wall never hides a sliver of the wall it doesn't cover.
 */
public final class RampShapes {
    private RampShapes() {}

    /** A cell's surface: one slope, a hip where two slopes fall away, or a valley where two climb. */
    public enum Kind { STRAIGHT, OUTER, INNER }

    private static final int SIXTEENTHS = 16;

    private static final VoxelShape[] COLLISION = build(1, 0.5, 1);
    private static final VoxelShape[] OUTLINE = build(2, 0.5, 1);
    /** Riser i starts at t = i / steps at the height the slope has there, so it never pokes above the slope. */
    private static final VoxelShape[] OCCLUSION = build(1, 0, 0);

    /** The fine stepped shape entities collide with. */
    public static VoxelShape collision(BlockState state) {
        return COLLISION[index(state)];
    }

    /** The coarser shape for the outline and clicks. */
    public static VoxelShape outline(BlockState state) {
        return OUTLINE[index(state)];
    }

    /** The shape that hides neighbours' faces and blocks light: never more than the drawn surface. */
    public static VoxelShape occlusion(BlockState state) {
        return OCCLUSION[index(state)];
    }

    public static Kind kind(StairsShape shape) {
        return switch (shape) {
            case STRAIGHT -> Kind.STRAIGHT;
            case OUTER_LEFT, OUTER_RIGHT -> Kind.OUTER;
            case INNER_LEFT, INNER_RIGHT -> Kind.INNER;
        };
    }

    /**
     * The high side D of a cell facing {@code facing}: for a corner, the high sides are D and D's counter-clockwise
     * neighbour, so a "left" corner (its other high side counter-clockwise of facing) has D = facing and a "right" one
     * D = facing turned clockwise.
     */
    public static Direction high(Direction facing, StairsShape shape) {
        return shape == StairsShape.OUTER_RIGHT || shape == StairsShape.INNER_RIGHT ? facing.getClockWise() : facing;
    }

    /** Height of a level-{@code piece} cell's low edge, in sixteenths of a block. */
    public static int low(int piece) {
        return (piece - 1) * SIXTEENTHS / RampBlock.LENGTH;
    }

    /** Height of the drawn slope across a level-{@code piece} cell at {@code t} (0 low, 1 high), in blocks. */
    public static double surface(int piece, double t) {
        return (low(piece) + rise() * t) / SIXTEENTHS;
    }

    private static int rise() {
        return SIXTEENTHS / RampBlock.LENGTH;
    }

    private static int index(BlockState state) {
        StairsShape shape = state.getValue(RampBlock.SHAPE);
        return index(kind(shape), state.getValue(RampBlock.PIECE), high(state.getValue(RampBlock.FACING), shape));
    }

    private static int index(Kind kind, int piece, Direction high) {
        return (kind.ordinal() * RampBlock.LENGTH + piece - 1) * 4 + high.get2DDataValue();
    }

    private static VoxelShape[] build(int sixteenthsPerRiser, double start, int reach) {
        VoxelShape[] all = new VoxelShape[Kind.values().length * RampBlock.LENGTH * 4];
        for (Kind kind : Kind.values()) {
            for (int piece = 1; piece <= RampBlock.LENGTH; piece++) {
                for (Direction high : Direction.Plane.HORIZONTAL) {
                    all[index(kind, piece, high)] = stepped(kind, piece, high, sixteenthsPerRiser, start, reach);
                }
            }
        }
        return all;
    }

    /**
     * Base slab at the low height, then one box per riser covering where the surface is at least that high. Riser
     * {@code i} of {@code steps} starts at {@code t = (i + start) / steps} and tops out at the slope's height at
     * {@code t = (i + reach) / steps}; how far it reaches from the high side, {@code s = 1 - t}, is a strip for a
     * straight cell, a square for a hip and an L for a valley.
     */
    private static VoxelShape stepped(Kind kind, int piece, Direction high, int sixteenthsPerRiser, double start, int reach) {
        int steps = Math.max(1, rise() / sixteenthsPerRiser);
        int low = low(piece);
        VoxelShape shape = low > 0 ? box(high, 0, 1, 0, 1, 0, low / (double) SIXTEENTHS) : Shapes.empty();
        for (int i = 0; i < steps; i++) {
            double s = 1 - (i + start) / steps;
            double top = surface(piece, (i + reach) / (double) steps);
            if (s <= 0 || top <= 0) continue;
            shape = Shapes.or(shape, switch (kind) {
                case STRAIGHT -> box(high, 0, s, 0, 1, 0, top);
                case OUTER -> box(high, 0, s, 0, s, 0, top);
                case INNER -> Shapes.or(box(high, 0, s, 0, 1, 0, top), box(high, 0, 1, 0, s, 0, top));
            });
        }
        return shape.optimize();
    }

    /**
     * A box in the cell's own frame, turned to the world: {@code u} runs from the high side D's edge, {@code v} from
     * the edge counter-clockwise of D, and {@code y} up.
     */
    private static VoxelShape box(Direction high, double u0, double u1, double v0, double v1, double y0, double y1) {
        return switch (high) {
            case NORTH -> Shapes.box(v0, y0, u0, v1, y1, u1);
            case EAST -> Shapes.box(1 - u1, y0, v0, 1 - u0, y1, v1);
            case SOUTH -> Shapes.box(1 - v1, y0, 1 - u1, 1 - v0, y1, 1 - u0);
            case WEST -> Shapes.box(u0, y0, 1 - v1, u1, y1, 1 - v0);
            default -> throw new IllegalArgumentException("A ramp faces a horizontal direction, not " + high);
        };
    }
}
