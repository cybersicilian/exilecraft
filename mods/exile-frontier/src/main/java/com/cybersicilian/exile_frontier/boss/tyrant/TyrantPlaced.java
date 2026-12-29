package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Ring Main's placed-block rule (docs/bosses/18-arc-tyrant.md § Arena rule and anti-cheese; #3459): a block a
 * player places inside the parapet while the wheel stands charges up. It crackles for {@link #CRACKLE} ticks, then
 * pops and drops as an item, so nobody builds a pillar, a wall or a bridge over a pool. The rule reaches from
 * {@link #BELOW} under the floor to {@link #ABOVE} over it, inside the wheel's own parapet (the plan's radius 30
 * against this wheel's ring). Fulgurium wire laid before the call was never noted, so it stays: that is the plan's
 * exemption. Wire laid once the fight runs pops like anything else.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class TyrantPlaced {
    static final int CRACKLE = 60;
    static final double BELOW = 2.0, ABOVE = 30.0;
    /** Most blocks it keeps count of: past this the oldest pops at once. */
    static final int MOST = 512;

    private TyrantPlaced() {
    }

    /** Whether a block at {@code pos} is inside the parapet of a wheel centred at {@code centre}. */
    static boolean inside(Vec3 centre, BlockPos pos) {
        double dx = pos.getX() + 0.5 - centre.x, dz = pos.getZ() + 0.5 - centre.z, dy = pos.getY() - centre.y;
        return dx * dx + dz * dz <= TyrantWheel.PARAPET * TyrantWheel.PARAPET && dy >= -BELOW && dy <= ABOVE;
    }

    /** Whether a block noted at {@code noted} has popped by {@code now}. */
    static boolean pops(long noted, long now) {
        return now - noted >= CRACKLE;
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        for (ArcTyrantEntity tyrant : ArenaIndex.nearby(level, ArcTyrantEntity.class,
                new AABB(pos).inflate(ArcTyrantEntity.PRESENT + 2.0, ABOVE + 2.0, ArcTyrantEntity.PRESENT + 2.0),
                ArcTyrantEntity::isAlive)) {
            if (tyrant.wheel().raised() && inside(tyrant.centre(), pos)) tyrant.placed().note(level, pos.immutable());
        }
    }

    /** One Tyrant's note of what players have placed inside its parapet, and when. */
    static final class Note {
        private final Map<BlockPos, Long> placed = new LinkedHashMap<>();

        void note(ServerLevel level, BlockPos pos) {
            placed.put(pos, level.getGameTime());
            if (placed.size() <= MOST) return;
            BlockPos oldest = placed.keySet().iterator().next();
            placed.remove(oldest);
            pop(level, oldest);
        }

        int size() {
            return placed.size();
        }

        /** One server tick: every noted block crackles, and the ones whose time is up pop. */
        void tick(ServerLevel level) {
            if (placed.isEmpty()) return;
            long now = level.getGameTime();
            for (Iterator<Map.Entry<BlockPos, Long>> it = placed.entrySet().iterator(); it.hasNext();) {
                Map.Entry<BlockPos, Long> e = it.next();
                BlockPos pos = e.getKey();
                if (pops(e.getValue(), now)) {
                    it.remove();
                    pop(level, pos);
                } else if (now % 4 == 0 && level.isLoaded(pos)) {
                    level.sendParticles(TyrantRig.ARC, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            2, 0.4, 0.4, 0.4, 0.0);
                    if ((now - e.getValue()) % 20 == 0) {
                        TyrantRig.sound(level, Vec3.atCenterOf(pos), TyrantRig.S_WIRE_BURN, 0.6F, 1.4F);
                    }
                }
            }
        }

        private static boolean pop(ServerLevel level, BlockPos pos) {
            if (!level.isLoaded(pos)) return false;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) return false;
            level.sendParticles(TyrantRig.ARC, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
            return level.destroyBlock(pos, true);
        }

        void clear() {
            placed.clear();
        }

        void save(CompoundTag tag) {
            tag.putLongArray("RingPlaced", placed.keySet().stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray("RingPlacedAt", placed.values().stream().mapToLong(Long::longValue).toArray());
        }

        void load(CompoundTag tag) {
            placed.clear();
            long[] at = tag.getLongArray("RingPlaced"), when = tag.getLongArray("RingPlacedAt");
            for (int i = 0; i < at.length && i < when.length; i++) placed.put(BlockPos.of(at[i]), when[i]);
        }
    }
}
