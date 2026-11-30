package com.cybersicilian.exile_core.client.motion;

import com.cybersicilian.exile.rules.motion.Hinge;
import com.cybersicilian.exile.rules.motion.SwingTiming;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The panels swinging on this client. A swing starts when the client sees a door, trapdoor or fence gate change its
 * {@code open} state ({@code SwingStartMixin}, on every block change the level renderer hears of: the player's own
 * predicted click, a neighbour's redstone, another player). Chunk meshing threads ask {@link #hides} while they build,
 * so the map is concurrent.
 *
 * <p>Any {@link DoorBlock}, {@link TrapDoorBlock} or {@link FenceGateBlock} swings, modded ones included, unless it has
 * a block entity (it animates itself, like Create's sliding doors) or is in {@code #exile_core:no_swing}.
 */
public final class Swings {
    public static final TagKey<Block> NO_SWING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "no_swing"));
    /** Ticks a landed swing is still drawn at rest while its section rebuilds. */
    static final double GRACE_TICKS = 2;
    /** More than this many at once (a redstone wall of trapdoors) and the rest snap. */
    static final int MAX_SWINGS = 64;
    private static final double PX = 1 / 16.0;

    private static final Map<Long, Swing> ACTIVE = new ConcurrentHashMap<>();

    private Swings() {}

    /** True when the mesh should leave the block at {@code pos} out because it is being drawn swinging. */
    public static boolean hides(BlockPos pos, BlockState state) {
        if (ACTIVE.isEmpty()) return false;
        Swing s = ACTIVE.get(pos.asLong());
        return s != null && s.hidden() && s.to() == state;
    }

    static Collection<Swing> active() {
        return ACTIVE.values();
    }

    static boolean isEmpty() {
        return ACTIVE.isEmpty();
    }

    static void clear() {
        ACTIVE.clear();
    }

    /**
     * Called before the level renderer marks {@code pos} dirty. Starts a swing when the change is a panel opening or
     * shutting near the camera, and returns whether one started (the caller then rebuilds the section at once so the
     * still block and the swinging one never both show).
     */
    public static boolean onBlockChanged(BlockPos pos, BlockState from, BlockState to) {
        if (from == to) return false;
        long key = pos.asLong();
        Swing previous = ACTIVE.remove(key);
        if (!MotionConfig.swing() || ACTIVE.size() >= MAX_SWINGS) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        double reach = MotionConfig.swingDistance();
        if (cam.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > reach * reach) return false;
        Swing.Motion motion = motionFor(from, to);
        if (motion == null) return false;
        double now = now();
        double start = previous != null && previous.to() == from ? SwingTiming.reversed(previous.progress(now)) : 0;
        ACTIVE.put(key, new Swing(pos.immutable(), from, to, motion, now, start, MotionConfig.swingTicks(), true));
        return true;
    }

    /** Each client tick: release landed swings so the mesh shows the block again, and drop them after the grace. */
    static void tick() {
        if (ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        double now = now();
        for (Swing s : ACTIVE.values()) {
            double left = s.remaining(now);
            BlockState current = mc.level.getBlockState(s.pos());
            boolean stale = current != s.to();
            if (s.hidden() && (left <= 0 || stale)) {
                ACTIVE.put(s.pos().asLong(), s.released());
                mc.levelRenderer.blockChanged(mc.level, s.pos(), current, current, 8); // rebuild on this thread now
            } else if (!s.hidden() && (left <= -GRACE_TICKS || stale)) {
                ACTIVE.remove(s.pos().asLong(), s);
            }
        }
    }

    /** Game time in ticks with the partial tick, so swings pause with the game. */
    static double now() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        return mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
    }

    static Swing.Motion motionFor(BlockState from, BlockState to) {
        Block block = to.getBlock();
        if (from.getBlock() != block || !HiddenWhileSwinging.canSwing(block) || to.is(NO_SWING)) return null;
        if (!to.hasProperty(BlockStateProperties.OPEN) || !from.hasProperty(BlockStateProperties.OPEN)) return null;
        boolean opening = to.getValue(BlockStateProperties.OPEN);
        if (from.getValue(BlockStateProperties.OPEN) == opening) return null;
        if (block instanceof FenceGateBlock) return leaves(opening ? to : from, opening);
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock) {
            Hinge.Box a = box(from), b = box(to);
            Hinge hinge = a == null || b == null ? null : Hinge.solve(a, b);
            return hinge == null ? null : new Swing.Whole(hinge);
        }
        return null;
    }

    /**
     * Vanilla's gate: posts at 0-2 and 14-16 px along the gate, leaves between, each opening a quarter about its post
     * towards the gate's {@code facing} (the open model's leaves point that way).
     */
    private static Swing.Leaves leaves(BlockState open, boolean opening) {
        Direction facing = open.getValue(FenceGateBlock.FACING);
        boolean alongX = facing.getAxis() == Direction.Axis.Z;
        int left = leafSign(alongX, PX, facing);
        int right = leafSign(alongX, 1 - PX, facing);
        return new Swing.Leaves(open.setValue(FenceGateBlock.OPEN, false), alongX, left, right, opening);
    }

    private static int leafSign(boolean alongX, double postAt, Direction facing) {
        double reach = Math.abs(0.5 - postAt);
        double[] pivot = alongX ? new double[] {postAt, 0.5, 0.5} : new double[] {0.5, 0.5, postAt};
        double[] tip = {0.5, 0.5, 0.5};
        double[] open = {pivot[0] + facing.getStepX() * reach, 0.5, pivot[2] + facing.getStepZ() * reach};
        return Hinge.pickSign(Hinge.Axis.Y, pivot, tip, open);
    }

    private static Hinge.Box box(BlockState state) {
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) return null;
        AABB b = shape.bounds();
        return new Hinge.Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }
}
