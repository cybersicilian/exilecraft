package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * The Sounding Weight (docs/bosses/02-ooze-regent.md § Summon and arena): a cast copper plumb bob on a rope. Used on
 * the slime pool of a Tinkers earth or sky slime island, its line pays out, goes taut, tugs twice, the pool heaves,
 * and the Ooze Regent rises out of it ({@link OozeRegentEntity#sound}): its arena that island, its skin the island's.
 *
 * <p>It works only where the pool's island top leaves at least {@link #ROOM} blocks of standing room all round it, and
 * only one Regent to an island. Anywhere else the weight comes back up dry ({@link Cue#no}) and is not used up.
 */
public class SoundingWeightItem extends Item {
    /** Standing room the island top needs round the pool, in blocks. */
    static final int ROOM = 12;
    /** Rays cast out from the pool to find the island's edge; how many may be blocked (a tree, a notch) and still pass. */
    private static final int RAYS = 16, BLOCKED = 3;
    /** How far out a ray looks, and how far up or down it lets the island top step. */
    private static final int REACH = 26, STEP = 4;
    /** The most of a pool's surface it searches; how far from the pool another Regent rules it out. */
    private static final int POOL_MOST = 256;
    private static final double ONE_PER_ISLAND = 48.0;

    public SoundingWeightItem(Properties properties) {
        super(properties);
    }

    /** The island a pool sits on: which gel. */
    static @Nullable OozeRegentEntity.Variant gelOf(FluidState fluid) {
        if (fluid.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid.getType());
        if (!"tconstruct".equals(id.getNamespace())) return null;
        if (id.getPath().contains("sky_slime")) return OozeRegentEntity.Variant.SKY;
        if (id.getPath().contains("earth_slime")) return OozeRegentEntity.Variant.EARTH;
        return null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ServerPlayer player = context.getPlayer() instanceof ServerPlayer sp ? sp : null;
        BlockPos hit = context.getClickedPos();
        BlockPos start = gelOf(level.getFluidState(hit)) != null ? hit : hit.relative(context.getClickedFace());
        if (raise(level, start) == null) return dry(player);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }

    /**
     * Sounds the pool whose slime is at {@code start}: the Regent rises out of it, its arena that pool's island. Null
     * where it won't (no pool, too small an island, a Regent already here). The operators' {@code /exile boss
     * ooze_regent} calls it too, on the nearest pool ({@link #nearestGel}).
     */
    public static @Nullable OozeRegentEntity raise(ServerLevel level, BlockPos start) {
        OozeRegentEntity.Variant gel = gelOf(level.getFluidState(start));
        Pool pool = gel == null ? null : Pool.find(level, start);
        if (pool == null || !level.getEntitiesOfClass(OozeRegentEntity.class,
                new net.minecraft.world.phys.AABB(pool.centre).inflate(ONE_PER_ISLAND)).isEmpty()) {
            return null;
        }
        int island = islandRadius(level, pool);
        if (island < ROOM) return null;
        OozeRegentEntity regent = FrontierRegistries.OOZE_REGENT.get().create(level);
        if (regent == null) return null;
        regent.moveTo(pool.centre.getX() + 0.5, pool.centre.getY(), pool.centre.getZ() + 0.5, 0.0F, 0.0F);
        regent.sound(pool.centre, island - 2.0, gel);
        level.addFreshEntity(regent);
        return regent;
    }

    /** The nearest slime-island gel within {@code reach} blocks of {@code from} (8 up or down), or null. */
    public static @Nullable BlockPos nearestGel(ServerLevel level, BlockPos from, int reach) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-reach, -8, -reach), from.offset(reach, 8, reach))) {
            if (gelOf(level.getFluidState(p)) == null) continue;
            double d = p.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** The weight comes back up dry: wrong place, too small an island, or a Regent already here. Not used up. */
    private static InteractionResult dry(@Nullable ServerPlayer player) {
        if (player != null) Cue.no(player, Why.PLACE);
        return InteractionResult.FAIL;
    }

    /**
     * A pool's top layer of slime: its middle column ({@code centre}, at the surface's y) and its columns. Found by
     * walking the connected slime at the layer the weight touched, then climbing to the top layer.
     */
    record Pool(BlockPos centre, Set<BlockPos> columns) {
        static @Nullable Pool find(ServerLevel level, BlockPos start) {
            BlockPos top = start;
            while (gelOf(level.getFluidState(top.above())) != null && top.getY() < start.getY() + 8) top = top.above();
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(top));
            long sx = 0, sz = 0;
            while (!todo.isEmpty() && seen.size() < POOL_MOST) {
                BlockPos p = todo.poll();
                if (!seen.add(p)) continue;
                sx += p.getX();
                sz += p.getZ();
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos n = p.relative(d);
                    if (!seen.contains(n) && gelOf(level.getFluidState(n)) != null) todo.add(n);
                }
            }
            if (seen.isEmpty() || seen.size() >= POOL_MOST) return null; // not a pool: a sea of slime, or nothing
            BlockPos centre = new BlockPos((int) Math.floorDiv(sx, seen.size()), top.getY() + 1, (int) Math.floorDiv(sz, seen.size()));
            return new Pool(centre, seen);
        }
    }

    /**
     * The island top's radius round the pool: {@link #RAYS} rays out from its middle, each running while the column
     * under it has a floor within {@link #STEP} blocks of the last (the pool's own slime counts); the ray's length is
     * where the floor gives out. The {@link #BLOCKED}+1'th shortest is the answer, so a tree or a notch does not spoil it.
     */
    static int islandRadius(ServerLevel level, Pool pool) {
        int[] reach = new int[RAYS];
        for (int i = 0; i < RAYS; i++) {
            double a = 2.0 * Math.PI * i / RAYS;
            int y = pool.centre.getY();
            int r = 1;
            for (; r <= REACH; r++) {
                int x = pool.centre.getX() + (int) Math.round(Math.cos(a) * r);
                int z = pool.centre.getZ() + (int) Math.round(Math.sin(a) * r);
                Integer floor = floor(level, x, y, z);
                if (floor == null) break;
                y = floor;
            }
            reach[i] = r - 1;
        }
        Arrays.sort(reach);
        return reach[Math.min(BLOCKED, RAYS - 1)];
    }

    /** The y just above the floor in column (x, z) within {@link #STEP} of {@code near}, or null. */
    private static @Nullable Integer floor(ServerLevel level, int x, int near, int z) {
        for (int dy = STEP; dy >= -STEP; dy--) {
            BlockPos p = new BlockPos(x, near + dy, z);
            BlockPos below = p.below();
            boolean open = level.getBlockState(p).getCollisionShape(level, p).isEmpty();
            boolean ground = level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    || gelOf(level.getFluidState(below)) != null;
            if (open && ground) return p.getY();
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.sounding_weight.lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /**
     * Tick {@code t} of a weight's sounding at the pool's centre {@code c}: the line pays out (a creak every 10 ticks),
     * goes taut and tugs twice, then the pool heaves until the Regent rises ({@link OozeRegentEntity#LINE} +
     * {@link OozeRegentEntity#HEAVE} ticks in all).
     */
    static void sounding(ServerLevel level, net.minecraft.world.phys.Vec3 c, int t) {
        int line = OozeRegentEntity.LINE;
        if (t < line && t % 10 == 0) OozeRig.sound(level, c, "line", 1.0F, 0.8F + t / 200.0F);
        if (t == line - 10 || t == line) {
            OozeRig.sound(level, c, "tug", 1.4F, 0.7F);
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), c.x, c.y + 0.2, c.z, 12, 0.6, 0.1, 0.6, 0.08);
        }
        if (t >= line) {
            if (t % 8 == 0) OozeRig.sound(level, c, "gurgle", 1.6F, 0.6F);
            level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), c.x, c.y + 0.1, c.z, 4, 2.5, 0.1, 2.5, 0.02);
        }
    }
}
