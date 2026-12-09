package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Alchemy's <b>Fumigation</b> (#2421): a lingering cloud a holder made (one of our lingering draughts, or any lingering
 * potion they threw) is moved by the air.
 * <ul>
 *   <li>Under the open sky it drifts downwind with the weather engine's wind ({@link Sky#wind}), at
 *       {@link #SHARE} of its speed, and stops against a wall.</li>
 *   <li>Under a roof it spreads to fill the room: it widens by {@link #SPREAD} blocks every {@link #EVERY} ticks
 *       (outpacing its own thinning) while some side is still open within its reach, up to {@link #ROOM} blocks.</li>
 * </ul>
 */
public final class Fumigation {
    public static final String FUMIGATION = "alchemy.fumigation";
    /** Ticks between moves. */
    static final int EVERY = 10;
    /** The share of the wind's speed a cloud drifts at, per tick. */
    static final double SHARE = 0.25;
    /** The farthest a cloud drifts in one move, in blocks. */
    static final double MAX_STEP = 0.8;
    /** How much a roofed cloud widens each move, and the widest it fills, in blocks. */
    static final float SPREAD = 0.3f, ROOM = 6f;

    private Fumigation() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Fumigation::onTick);
    }

    private static void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof AreaEffectCloud cloud) || cloud.tickCount % EVERY != 0 || cloud.isWaiting()
                || !(cloud.level() instanceof ServerLevel level)) return;
        if (!(cloud.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, FUMIGATION)) return;
        BlockPos at = cloud.blockPosition();
        if (level.canSeeSky(at)) drift(level, cloud);
        else fill(level, cloud, at);
    }

    /** Downwind, unless a wall stands in the way. */
    static void drift(ServerLevel level, AreaEffectCloud cloud) {
        Vec3 wind = Sky.wind(level, cloud.blockPosition());
        Vec3 step = new Vec3(wind.x, 0, wind.z).scale(SHARE * EVERY);
        if (step.lengthSqr() < 1.0E-4) return;
        if (step.length() > MAX_STEP) step = step.normalize().scale(MAX_STEP);
        Vec3 to = cloud.position().add(step);
        BlockPos into = BlockPos.containing(to);
        if (level.getBlockState(into).isCollisionShapeFullBlock(level, into)) return;
        cloud.setPos(to);
    }

    /** Widens while the room still has an open side within reach. */
    static void fill(ServerLevel level, AreaEffectCloud cloud, BlockPos at) {
        float r = cloud.getRadius();
        if (r >= ROOM) return;
        int reach = (int) Math.ceil(r) + 1;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (open(level, at, d, reach)) {
                cloud.setRadius(Math.min(ROOM, r + SPREAD));
                return;
            }
        }
    }

    /** Whether no wall stands between {@code at} and {@code reach} blocks along {@code d}. */
    static boolean open(ServerLevel level, BlockPos at, Direction d, int reach) {
        for (int i = 1; i <= reach; i++) {
            BlockPos p = at.relative(d, i);
            if (level.getBlockState(p).isCollisionShapeFullBlock(level, p)) return false;
        }
        return true;
    }
}
