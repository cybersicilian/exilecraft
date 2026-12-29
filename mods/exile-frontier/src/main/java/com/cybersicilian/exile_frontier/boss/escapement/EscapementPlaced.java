package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.LinkedHashSet;
import java.util.Set;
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
 * The Great Dial's placed-block rule (docs/bosses/16-escapement.md § Arena rule; #3453): "the stopped moment holds only
 * the clock's own parts". Every block a player places on the dial while the clock lives is noted, and when a lock
 * starts each one breaks and drops as an item, so a pillar or a wall lasts one cycle at most. The dial is the clock's
 * leash seen from above, from {@link #BELOW} under its floor to {@link #ABOVE} over it. The same class keeps the
 * dial's plate from being dug out while the clock lives ({@link #onBreak}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class EscapementPlaced {
    static final double BELOW = 16.0, ABOVE = 30.0, PLATE = 3.0;
    /** Most blocks it keeps count of: past this the oldest breaks at once, so the note never grows without end. */
    static final int MOST = 512;

    private EscapementPlaced() {
    }

    /** Whether a block at {@code pos} lies on the dial centred at {@code centre}. */
    static boolean onDial(Vec3 centre, BlockPos pos) {
        double dx = pos.getX() + 0.5 - centre.x, dz = pos.getZ() + 0.5 - centre.z, dy = pos.getY() - centre.y;
        return dx * dx + dz * dz <= EscapementEntity.LEASH * EscapementEntity.LEASH && dy >= -BELOW && dy <= ABOVE;
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        for (EscapementEntity clock : ArenaIndex.nearby(level, EscapementEntity.class,
                new AABB(pos).inflate(EscapementEntity.LEASH + 2.0, ABOVE, EscapementEntity.LEASH + 2.0),
                EscapementEntity::isAlive)) {
            if (onDial(clock.home(), pos)) clock.placed().note(level, pos.immutable());
        }
    }

    /** Whether the block at {@code pos} is the dial's own plate: its floor, down to {@link #PLATE} under the arbor's foot. */
    static boolean plate(Vec3 centre, BlockPos pos) {
        double dx = pos.getX() + 0.5 - centre.x, dz = pos.getZ() + 0.5 - centre.z, dy = pos.getY() - centre.y;
        return dx * dx + dz * dz <= EscapementEntity.LEASH * EscapementEntity.LEASH && dy < 0.0 && dy >= -PLATE;
    }

    /**
     * Digging in (§ Arena rule; #3459): clockwork plate does not break while the clock lives. A player in the fight
     * cannot dig the dial's floor out from under it; creative hands still can, and the mainspring's snap is the
     * clock's own.
     */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getPlayer().isCreative()) return;
        BlockPos pos = event.getPos();
        for (EscapementEntity clock : ArenaIndex.nearby(level, EscapementEntity.class,
                new AABB(pos).inflate(EscapementEntity.LEASH + 2.0, ABOVE, EscapementEntity.LEASH + 2.0),
                EscapementEntity::isAlive)) {
            if (plate(clock.home(), pos)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** One clock's note of what players have placed on its dial since it was wound. */
    static final class Note {
        private final Set<BlockPos> placed = new LinkedHashSet<>();

        void note(ServerLevel level, BlockPos pos) {
            placed.add(pos);
            if (placed.size() <= MOST) return;
            BlockPos oldest = placed.iterator().next();
            placed.remove(oldest);
            breakOne(level, oldest);
        }

        int size() {
            return placed.size();
        }

        /** A lock starts: every noted block still standing breaks and drops as an item. Returns how many broke. */
        int breakAll(ServerLevel level) {
            int broke = 0;
            for (BlockPos pos : placed) if (breakOne(level, pos)) broke++;
            placed.clear();
            return broke;
        }

        private static boolean breakOne(ServerLevel level, BlockPos pos) {
            if (!level.isLoaded(pos)) return false;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) return false;
            level.sendParticles(EscapementRig.fx(EscapementRig.P_DUST), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    6, 0.3, 0.3, 0.3, 0.02);
            return level.destroyBlock(pos, true);
        }

        void clear() {
            placed.clear();
        }

        void save(CompoundTag tag) {
            tag.putLongArray("DialPlaced", placed.stream().mapToLong(BlockPos::asLong).toArray());
        }

        void load(CompoundTag tag) {
            placed.clear();
            for (long at : tag.getLongArray("DialPlaced")) placed.add(BlockPos.of(at));
        }
    }
}
