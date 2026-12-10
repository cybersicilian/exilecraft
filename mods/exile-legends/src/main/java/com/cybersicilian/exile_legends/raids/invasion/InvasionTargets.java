package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.RaidTarget;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import java.util.ArrayList;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The targets that move (#2978; docs/invasions-and-defense.md, "Target"): the town's stores (the Gleaning), the loudest
 * block heard in town (the Hush) and the players (Storm Night, the Eclipse). The first goal is picked when the invasion
 * begins; each check of the fight then moves it (the next stocked store, the latest loudest block) and each invader's
 * with it, and with {@code players} each invader goes for the player nearest it. Block sounds are heard only while an
 * invasion that listens is under way. Create's machines make their noise on the client, so the server never hears them
 * as sounds: instead each check of a listening invasion looks over the town's loaded chunks for turning kinetic blocks
 * and hears each chunk's machines as one sound, louder the faster and the more of them turn ({@link #hum}, #3039).
 */
public final class InvasionTargets {
    /** A block sound counts as the loudest for this many ticks (ten seconds), unless a louder one is heard. */
    static final long LOUD_WINDOW = 200;
    /** A block sound is heard by the invasion within this many blocks of the town's centre. */
    static final double HEARD_REACH = RaidManager.AIR_RADIUS * 16;
    /** An invader within this many blocks of a player it can see sets on them. */
    static final double SET_ON = 16;
    /** A chunk's turning machines are heard this loud for every so many RPM they turn, summed: one shaft at 64 RPM is 1. */
    static final double RPM_PER_VOLUME = 64;

    /** The loudest block sound heard at the listening town: its place, volume and tick. */
    record Heard(long pos, double volume, long tick) {
    }

    @Nullable
    private static String listenDimension;
    @Nullable
    private static BlockPos listenCenter;
    @Nullable
    private static Heard loudest;

    private InvasionTargets() {
    }

    /** Where the waves first march: the moving targets' first pick, else the centre or the polluter. */
    static BlockPos first(ServerLevel level, BlockPos center, RaidTarget target) {
        return switch (target) {
            case STORES -> store(level, center).orElse(center);
            case LOUDEST -> loud(level.getGameTime()).or(() -> hum(level, center).map(h -> BlockPos.of(h.pos()))).orElse(center);
            case PLAYERS -> nearest(level, center, Vec3.atCenterOf(center)).map(ServerPlayer::blockPosition).orElse(center);
            default -> RaidManager.marchTarget(level, center, target);
        };
    }

    /**
     * One check of the fight: moves the goal of a stores or loudest invasion (and listens for the loudest), saving it
     * on {@code a}. Returns the goal to march on.
     */
    static BlockPos aim(ServerLevel level, InvasionData.Active a, RaidTarget target, BlockPos center, BlockPos goal) {
        listen(target == RaidTarget.LOUDEST ? level : null, center);
        if (target == RaidTarget.LOUDEST) hearMachines(level, center);
        BlockPos next = switch (target) {
            case STORES -> stocked(level, goal) ? goal : store(level, center).orElse(goal);
            case LOUDEST -> loud(level.getGameTime()).orElse(goal);
            default -> goal;
        };
        a.targetX = next.getX();
        a.targetY = next.getY();
        a.targetZ = next.getZ();
        return next;
    }

    /** One invader's share of the check: it follows a moved goal, or with {@code players} the player nearest it. */
    static void steer(ServerLevel level, Mob m, RaidTarget target, BlockPos goal, BlockPos center) {
        if (target == RaidTarget.STORES || target == RaidTarget.LOUDEST) {
            RaiderRoles.retarget(m, goal);
            return;
        }
        if (target != RaidTarget.PLAYERS) return;
        Optional<ServerPlayer> p = nearest(level, center, m.position());
        if (p.isEmpty()) return;
        RaiderRoles.retarget(m, p.get().blockPosition());
        if (m.getTarget() == null && m.distanceToSqr(p.get()) <= SET_ON * SET_ON && m.hasLineOfSight(p.get())) m.setTarget(p.get());
    }

    /** Starts listening for block sounds round {@code center} in {@code level}, or stops with none. */
    static void listen(@Nullable ServerLevel level, BlockPos center) {
        String dim = level == null ? null : level.dimension().location().toString();
        if (dim == null || !dim.equals(listenDimension) || !center.equals(listenCenter)) loudest = null;
        listenDimension = dim;
        listenCenter = dim == null ? null : center;
    }

    /** A block sound near the listening town: it becomes the loudest if louder than the one heard, or that one is stale. */
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (listenDimension == null || listenCenter == null || event.getSound() == null) return;
        if (!(event.getLevel() instanceof ServerLevel level) || !listenDimension.equals(level.dimension().location().toString())) return;
        heard(BlockPos.containing(event.getPosition()), event.getOriginalVolume(), level.getGameTime());
    }

    /** One block sound heard at {@code pos}, {@code volume} loud, at {@code tick}. */
    static void heard(BlockPos pos, double volume, long tick) {
        if (listenCenter == null || pos.distSqr(listenCenter) > HEARD_REACH * HEARD_REACH) return;
        Heard was = loudest;
        if (was == null || tick - was.tick() > LOUD_WINDOW || volume >= was.volume()) loudest = new Heard(pos.asLong(), volume, tick);
    }

    /** The town's running machines heard as one sound, at this tick, by the listening invasion (#3039). */
    static void hearMachines(ServerLevel level, BlockPos center) {
        hum(level, center).ifPresent(h -> heard(BlockPos.of(h.pos()), h.volume(), h.tick()));
    }

    /**
     * The loudest chunk of turning Create machines within {@link RaidManager#AIR_RADIUS} loaded chunks of {@code center}:
     * its kinetic blocks' RPM summed over {@link #RPM_PER_VOLUME}, heard at the fastest of them. Empty when nothing turns
     * (and always without Create, as {@link KineticSpeed} reads zero).
     */
    static Optional<Heard> hum(ServerLevel level, BlockPos center) {
        Heard best = null;
        long tick = level.getGameTime();
        int cx = center.getX() >> 4, cz = center.getZ() >> 4, r = RaidManager.AIR_RADIUS;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                double sum = 0;
                float top = 0;
                BlockPos at = null;
                for (BlockPos p : new ArrayList<>(chunk.getBlockEntities().keySet())) {
                    float rpm = KineticSpeed.at(level, p);
                    if (rpm <= 0) continue;
                    sum += rpm;
                    if (rpm > top) {
                        top = rpm;
                        at = p;
                    }
                }
                double volume = sum / RPM_PER_VOLUME;
                if (at != null && (best == null || volume > best.volume())) best = new Heard(at.asLong(), volume, tick);
            }
        }
        return Optional.ofNullable(best);
    }

    /** The loudest block heard in the last {@link #LOUD_WINDOW} ticks, if any. */
    static Optional<BlockPos> loud(long now) {
        Heard h = loudest;
        return h == null || now - h.tick() > LOUD_WINDOW ? Optional.empty() : Optional.of(BlockPos.of(h.pos()));
    }

    /** The nearest player watching the town (not a spectator or creative) to {@code from}. */
    static Optional<ServerPlayer> nearest(ServerLevel level, BlockPos center, Vec3 from) {
        ServerPlayer best = null;
        for (ServerPlayer p : InvasionManager.watchers(level, center)) {
            if (p.isCreative() || !p.isAlive()) continue;
            if (best == null || p.distanceToSqr(from) < best.distanceToSqr(from)) best = p;
        }
        return Optional.ofNullable(best);
    }

    /**
     * The nearest store to {@code center} within {@link RaidManager#AIR_RADIUS} loaded chunks with anything in it that
     * isn't a strongbox (the thief's own rule, {@link RaiderRoles#STRONGBOXES}).
     */
    static Optional<BlockPos> store(ServerLevel level, BlockPos center) {
        BlockPos best = null;
        int cx = center.getX() >> 4, cz = center.getZ() >> 4, r = RaidManager.AIR_RADIUS;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos p : new ArrayList<>(chunk.getBlockEntities().keySet())) {
                    if (best != null && p.distSqr(center) >= best.distSqr(center)) continue;
                    if (stocked(level, p)) best = p.immutable();
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean stocked(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p) || level.getBlockState(p).is(RaiderRoles.STRONGBOXES)) return false;
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (h == null) return false;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }
}
