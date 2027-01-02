package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Where each colour's strand runs inside a tile, in pixels (0 to 16). The four cores sit on the corners of a
 * tetrahedron around the centre, so seen down any axis the four strands are four separate squares and never touch; an
 * arm runs straight from its core to the face, so it meets the same colour's arm in the next tile. Shared by the
 * block's shapes, the wrench's aim and the client model.
 */
public final class WireGeometry {
    /** Half a strand's thickness (a strand is 3 px square). */
    static final float HALF = 1.5f;
    /** Half a socket plate's width, where an arm meets a block, and of the narrower plate stepped beside it. */
    static final float PLATE = 2.5f, NECK = 2f;
    private static final float SPREAD = 2.5f;
    private static final int[][] CORNER = {{-1, -1, -1}, {1, 1, -1}, {1, -1, 1}, {-1, 1, 1}};
    private static final Map<WireLook, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private WireGeometry() {}

    /** A box in pixels: {x0, y0, z0, x1, y1, z1}. */
    public record Box(float[] at) {
        public boolean contains(Vec3 px, float slack) {
            return px.x >= at[0] - slack && px.x <= at[3] + slack && px.y >= at[1] - slack && px.y <= at[4] + slack
                    && px.z >= at[2] - slack && px.z <= at[5] + slack;
        }

        VoxelShape shape() { return Block.box(at[0], at[1], at[2], at[3], at[4], at[5]); }
    }

    /** One colour's piece of the tile: its core ({@code side} null), an arm, or a socket plate ({@code socket}: its mode). */
    public record Part(WireColour colour, @Nullable Direction side, @Nullable WireMode socket, Box box) {}

    static float centre(WireColour c, Direction.Axis axis) {
        return 8 + CORNER[c.ordinal()][axis.ordinal()] * SPREAD;
    }

    public static Box core(WireColour c) {
        float[] a = new float[6];
        for (Direction.Axis ax : Direction.Axis.values()) {
            a[ax.ordinal()] = centre(c, ax) - HALF;
            a[ax.ordinal() + 3] = centre(c, ax) + HALF;
        }
        return new Box(a);
    }

    /** The arm from the core to face {@code d}; {@code inset} stops it short of the face (for the socket plate). */
    public static Box arm(WireColour c, Direction d, float inset) {
        float[] a = core(c).at().clone();
        int i = d.getAxis().ordinal();
        if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            a[i] = a[i + 3];
            a[i + 3] = 16 - inset;
        } else {
            a[i + 3] = a[i];
            a[i] = inset;
        }
        return new Box(a);
    }

    /**
     * The socket where an arm meets a block, as 1 px plates stepped like an arrowhead along the energy's way (#1301):
     * {@link WireMode#INSERT} narrow at the block and wide behind (pointing in), {@link WireMode#EXTRACT} wide at the
     * block and narrow behind (pointing out), {@link WireMode#BOTH} a bead, narrow, wide, narrow (pointing both ways).
     */
    public static List<Box> socket(WireColour c, Direction d, WireMode m) {
        return switch (m) {
            case INSERT -> List.of(plate(c, d, NECK, 0), plate(c, d, PLATE, 1));
            case EXTRACT -> List.of(plate(c, d, PLATE, 0), plate(c, d, NECK, 1));
            default -> List.of(plate(c, d, NECK, 0), plate(c, d, PLATE, 1), plate(c, d, NECK, 2));
        };
    }

    /** A 1 px square plate across the arm toward face {@code d}, {@code half} px either side of the strand's centre, {@code depth} px in from the face. */
    static Box plate(WireColour c, Direction d, float half, int depth) {
        float[] a = new float[6];
        for (Direction.Axis ax : Direction.Axis.values()) {
            a[ax.ordinal()] = centre(c, ax) - half;
            a[ax.ordinal() + 3] = centre(c, ax) + half;
        }
        int i = d.getAxis().ordinal();
        boolean pos = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        a[i] = pos ? 15 - depth : depth;
        a[i + 3] = pos ? 16 - depth : depth + 1;
        return new Box(a);
    }

    /** Every piece the look shows, cores first. */
    public static List<Part> parts(WireLook look) {
        List<Part> out = new ArrayList<>();
        for (WireColour c : WireColour.values()) {
            if (!look.has(c)) continue;
            out.add(new Part(c, null, null, core(c)));
            for (Direction d : Direction.values()) {
                if (look.toBlock(c, d)) {
                    WireMode m = look.socket(c, d);
                    out.add(new Part(c, d, null, arm(c, d, 1)));
                    for (Box b : socket(c, d, m)) out.add(new Part(c, d, m, b));
                } else if (look.toWire(c, d)) {
                    out.add(new Part(c, d, null, arm(c, d, 0)));
                }
            }
        }
        return out;
    }

    /** The wires' outline and collision shape, cached by colours, links and socket modes. */
    public static VoxelShape shape(WireLook look) {
        return SHAPES.computeIfAbsent(look.strands(), k -> {
            VoxelShape s = Shapes.empty();
            for (Part p : parts(look)) s = Shapes.or(s, p.box().shape());
            return s.isEmpty() ? Block.box(6, 6, 6, 10, 10, 10) : s.optimize();
        });
    }

    /** The piece under {@code px} (a hit point in pixels inside the tile), or null. */
    public static @Nullable Part aimed(WireLook look, Vec3 px) {
        return aimed(look, px, 0.05F);
    }

    static @Nullable Part aimed(WireLook look, Vec3 px, float tolerance) {
        Part best = null;
        for (Part p : parts(look)) {
            if (p.box().contains(px, tolerance) && (best == null || best.side() == null)) best = p;
        }
        return best;
    }
}
