package com.cybersicilian.exile_portals.window;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One see-through window: a static, axis-aligned rectangle in {@code level} whose front faces {@code normal()} (the
 * side you enter from), showing {@code farLevel} round {@code farCenter}, turned by {@code turn}. No moving portals and
 * no local scaling: dimensions scale only where the far end is. {@code cells}, when not empty, cut a floor window to
 * those block columns (an irregular pool); width and height are then the bounding box.
 *
 * <p>The far image is the rigid motion {@code farCenter + turn(p - center)}; a window's far box lies on the side
 * {@code turn(-normal)} from {@code farCenter}.
 *
 * @param crosses whether entities that pass through the plane are carried (false: a window that only shows)
 * @param pair    the matching window in the far level, when one was opened with this
 */
public record Window(UUID id, ResourceKey<Level> level, Vec3 center, Vec3 axisW, Vec3 axisH, double width,
                     double height, List<BlockPos> cells, ResourceKey<Level> farLevel, Vec3 farCenter, Turn turn,
                     String tag, List<String> onArrive, boolean crosses, Optional<UUID> pair) {
    /** The largest window side, in blocks. */
    public static final int MAX_SIZE = 8;

    public static final Codec<Window> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Window::id),
            Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Window::level),
            Vec3.CODEC.fieldOf("center").forGetter(Window::center),
            Vec3.CODEC.fieldOf("axis_w").forGetter(Window::axisW),
            Vec3.CODEC.fieldOf("axis_h").forGetter(Window::axisH),
            Codec.DOUBLE.fieldOf("width").forGetter(Window::width),
            Codec.DOUBLE.fieldOf("height").forGetter(Window::height),
            BlockPos.CODEC.listOf().fieldOf("cells").forGetter(Window::cells),
            Level.RESOURCE_KEY_CODEC.fieldOf("far_level").forGetter(Window::farLevel),
            Vec3.CODEC.fieldOf("far_center").forGetter(Window::farCenter),
            Codec.STRING.xmap(Turn::valueOf, Turn::name).fieldOf("turn").forGetter(Window::turn),
            Codec.STRING.fieldOf("tag").forGetter(Window::tag),
            Codec.STRING.listOf().fieldOf("on_arrive").forGetter(Window::onArrive),
            Codec.BOOL.fieldOf("crosses").forGetter(Window::crosses),
            UUIDUtil.CODEC.optionalFieldOf("pair").forGetter(Window::pair)).apply(i, Window::new));

    public static final StreamCodec<ByteBuf, Window> STREAM = ByteBufCodecs.fromCodec(CODEC);

    public Window {
        cells = List.copyOf(cells);
        onArrive = List.copyOf(onArrive);
    }

    /** The window a {@link Link} asks for, or null when it is larger than {@link #MAX_SIZE}. */
    public static Window of(Link link, UUID id, Optional<UUID> pair) {
        Face f = link.face();
        if (f.width() > MAX_SIZE || f.height() > MAX_SIZE || f.width() <= 0 || f.height() <= 0) return null;
        List<BlockPos> cells = f.cells() == null ? List.of() : new ArrayList<>(f.cells());
        return new Window(id, link.from().dimension(), f.center(), f.axisW().normalize(), f.axisH().normalize(),
                f.width(), f.height(), cells, link.to(), link.destination(), link.turn(),
                link.tag() == null ? "" : link.tag(), link.onArrive(), true, pair);
    }

    /** The side you enter from. */
    public Vec3 normal() {
        return axisW.cross(axisH);
    }

    /** The direction you look through the window, as it is on the far side. */
    public Vec3 farView() {
        return TurnMath.apply(turn, normal().scale(-1));
    }

    /** Signed distance of {@code p} from the plane: positive on the front. */
    public double depth(Vec3 p) {
        return p.subtract(center).dot(normal());
    }

    /** Whether the plane point nearest {@code p} lies in the window, widened by {@code margin} (ignored with cells). */
    public boolean covers(Vec3 p, double margin) {
        Vec3 d = p.subtract(center);
        if (Math.abs(d.dot(axisW)) > width / 2 + margin || Math.abs(d.dot(axisH)) > height / 2 + margin) return false;
        if (cells.isEmpty()) return true;
        int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
        for (BlockPos c : cells) {
            if (c.getX() == x && c.getZ() == z) return true;
        }
        return false;
    }

    /** Whether a move from {@code a} to {@code b} passes front to back through the window. */
    public boolean passes(Vec3 a, Vec3 b, double margin) {
        double da = depth(a), db = depth(b);
        if (da <= 0 || db > 0) return false;
        return covers(a.lerp(b, da / (da - db)), margin);
    }

    /** The far-side point for a near-side point. */
    public Vec3 toFar(Vec3 p) {
        return farCenter.add(TurnMath.apply(turn, p.subtract(center)));
    }

    /** The near-side point for a far-side point. */
    public Vec3 toNear(Vec3 q) {
        return center.add(TurnMath.apply(TurnMath.inverse(turn), q.subtract(farCenter)));
    }

    /**
     * The matching window in the far level, entered from the far side and leading back here. A pool's way back is cut
     * to the same cells, carried to the far end ({@link #farCells}).
     */
    public Window reverse(UUID reverseId, boolean carries) {
        return new Window(reverseId, farLevel, farCenter, TurnMath.apply(turn, axisW).scale(-1),
                TurnMath.apply(turn, axisH), width, height, farCells(), level, center, TurnMath.inverse(turn), "",
                onArrive, carries, Optional.of(id));
    }

    /**
     * This window's cells as block columns at the far end: each cell's middle carried through {@link #toFar}. Every
     * turn keeps a level face level, so a column lands on a column; but only when the far end sits on the block grid
     * as the near end does. A far end that is off the grid cannot be cut to whole columns, so it gets none and the
     * way back stays the bounding rectangle.
     */
    public List<BlockPos> farCells() {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos c : cells) {
            Vec3 q = toFar(new Vec3(c.getX() + 0.5, center.y, c.getZ() + 0.5));
            if (Math.abs(q.x - Math.floor(q.x) - 0.5) > 1.0E-6 || Math.abs(q.z - Math.floor(q.z) - 0.5) > 1.0E-6) {
                return List.of();
            }
            BlockPos column = BlockPos.containing(q.x, farCenter.y, q.z);
            if (!out.contains(column)) out.add(column);
        }
        return out;
    }

    public Window withPair(UUID other) {
        return new Window(id, level, center, axisW, axisH, width, height, cells, farLevel, farCenter, turn, tag,
                onArrive, crosses, Optional.of(other));
    }

    /** The window's pieces as world-space corner quads (12 doubles each): one rectangle, or one per cell. */
    public List<double[]> quads() {
        List<double[]> out = new ArrayList<>();
        if (cells.isEmpty()) {
            Vec3 w = axisW.scale(width / 2), h = axisH.scale(height / 2);
            out.add(corners(center.subtract(w).subtract(h), center.add(w).subtract(h), center.add(w).add(h),
                    center.subtract(w).add(h)));
        } else {
            for (BlockPos c : cells) {
                double y = center.y;
                out.add(corners(new Vec3(c.getX(), y, c.getZ()), new Vec3(c.getX() + 1, y, c.getZ()),
                        new Vec3(c.getX() + 1, y, c.getZ() + 1), new Vec3(c.getX(), y, c.getZ() + 1)));
            }
        }
        return out;
    }

    private static double[] corners(Vec3... v) {
        double[] q = new double[12];
        for (int i = 0; i < 4; i++) {
            q[3 * i] = v[i].x;
            q[3 * i + 1] = v[i].y;
            q[3 * i + 2] = v[i].z;
        }
        return q;
    }

    /** Whether {@code other} is the same opening as this one (an idempotent re-open). */
    public boolean sameOpening(Window other) {
        return level.equals(other.level) && center.equals(other.center) && axisW.equals(other.axisW)
                && axisH.equals(other.axisH) && farLevel.equals(other.farLevel) && farCenter.equals(other.farCenter)
                && turn == other.turn && cells.equals(other.cells);
    }
}
