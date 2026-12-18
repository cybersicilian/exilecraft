package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Through the cloud layer (docs/welkin.md): anything that rises to {@link Welkin#CROSS_UP} in the overworld comes out in
 * the Welkin at the same x, y and z, and anything that falls below {@link Welkin#CROSS_DOWN} in the Welkin comes out in
 * the overworld the same way, keeping its speed, heading, fall distance and riders. Both lie inside the cloud, where
 * the two worlds hold the same terrain and the same building ({@link SkyBand}). A player on foot never crosses upward
 * in the middle of a jump: they cross once they land ({@link #midJump}). One who crosses standing on something the band
 * doesn't copy (a chest, a machine) finds its top 3x3 rebuilt in snow on the far side, where that side is air. Moves
 * wait for the end of the server tick. Entity types tagged {@code exile_wilderness:below_the_clouds} never cross.
 */
public final class SkyCrossing {
    public static final TagKey<EntityType<?>> BELOW_THE_CLOUDS =
            TagKey.create(Registries.ENTITY_TYPE, ExileWilderness.id("below_the_clouds"));
    /**
     * A scoreboard tag on a player aboard a ship near the deck: the ship carries them through (exile-compat's
     * {@code sable/ShipCrossing}, #1607), so they don't cross alone.
     */
    public static final String ABOARD = "exile_wilderness.aboard";
    /** The block a crossing pad is made of: the deck's own, worth nothing. */
    static final BlockState PAD = Blocks.SNOW_BLOCK.defaultBlockState();
    /** Holds the far side's chunks round a player near the deck; lapses soon after they leave it. */
    private static final TicketType<ChunkPos> READY =
            TicketType.create("exile_wilderness:deck", Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final int READY_EVERY = 10;
    private static final int READY_RADIUS = 3;
    private static final Map<UUID, Runnable> PENDING = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
    /** Players' speeds as they reach the deck, for the crossing at the end of the tick. */
    private static final Map<UUID, Vec3> SPEED = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
    /** Each player's position at their last tick: a player's speed is the client's, so it is read from this. */
    private static final Map<ServerPlayer, Vec3> LAST = new WeakHashMap<>();

    private SkyCrossing() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Vec3 before = LAST.put(player, player.position());
            if (before != null && destination(player.level().dimension(), player.getY()) != null) {
                SPEED.put(player.getUUID(), player.position().subtract(before));
            }
            check(player);
            if (player.tickCount % READY_EVERY == 0) {
                ready(player);
            }
        }
    }

    /** Near the deck, the far side's chunks round a player are made ready, so the crossing has nothing to wait for. */
    private static void ready(ServerPlayer player) {
        ResourceKey<Level> here = player.level().dimension();
        double y = player.getY();
        ResourceKey<Level> far = here == Level.OVERWORLD && y >= Welkin.FOG_BELOW ? Welkin.LEVEL
                : here == Welkin.LEVEL && y <= Welkin.FOG_ABOVE ? Level.OVERWORLD : null;
        ServerLevel to = far == null ? null : player.server.getLevel(far);
        if (to != null) {
            to.getChunkSource().addRegionTicket(READY, player.chunkPosition(), READY_RADIUS, player.chunkPosition());
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Player)) {
            check(event.getEntity());
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        Runnable[] moves;
        // Entities tick on several threads in the pack (the Async mod), so crossings are noted from any of them: an
        // unguarded map threw here mid-copy and stopped the server (2026-12-18, a sky city's first loading).
        synchronized (PENDING) {
            moves = PENDING.values().toArray(Runnable[]::new);
            PENDING.clear();
        }
        for (Runnable move : moves) {
            move.run();
        }
    }

    public static void onServerStopped() {
        PENDING.clear();
        SPEED.clear();
        LAST.clear();
    }

    /** Where an entity at this height in this dimension should go, or null to stay. */
    static @Nullable ResourceKey<Level> destination(ResourceKey<Level> dimension, double y) {
        if (dimension == Level.OVERWORLD && y >= Welkin.CROSS_UP) {
            return Welkin.LEVEL;
        }
        if (dimension == Welkin.LEVEL && y < Welkin.CROSS_DOWN) {
            return Level.OVERWORLD;
        }
        return null;
    }

    private static void check(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || entity.isPassenger() || entity.isRemoved()
                || entity.getTags().contains(ABOARD)) {
            return;
        }
        ResourceKey<Level> to = destination(level.dimension(), entity.getY());
        if (to != null && !entity.getType().is(BELOW_THE_CLOUDS) && !midJump(entity, to)) {
            PENDING.putIfAbsent(entity.getUUID(), () -> cross(entity, level, to));
        }
    }

    /**
     * Whether this is a player on foot in the air just over the way up: jumping to place a block under their feet, say.
     * They cross when they land, with that block already on both sides, or {@link Welkin#JUMP_ROOM} higher regardless.
     */
    private static boolean midJump(Entity entity, ResourceKey<Level> to) {
        return to == Welkin.LEVEL && entity instanceof ServerPlayer player && player.getY() < Welkin.CROSS_UP + Welkin.JUMP_ROOM
                && !player.onGround() && !player.onClimbable() && !player.isInWater() && !airborne(player);
    }

    /** Moves the entity (and its riders) through the deck; the entity on the far side, or null. */
    static @Nullable Entity cross(Entity entity, ServerLevel from, ResourceKey<Level> toKey) {
        ServerLevel to = from.getServer().getLevel(toKey);
        if (to == null || entity.isRemoved() || entity.level() != from) {
            return null;
        }
        Vec3 speed = speed(entity);
        float fall = entity.fallDistance;
        if (entity instanceof ServerPlayer player) {
            SkyBand.settle(from, to, player.blockPosition());
            if (!airborne(player)) {
                pad(from, to, player);
            }
        }
        Entity moved = entity.changeDimension(new DimensionTransition(to, entity.position(), speed, entity.getYRot(),
                entity.getXRot(), DimensionTransition.DO_NOTHING));
        if (moved == null) {
            return null;
        }
        moved.fallDistance = fall;
        if (moved instanceof ServerPlayer player) {
            player.setDeltaMovement(speed);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        return moved;
    }

    /** A player's speed is the client's: how far they moved since their last tick. Others carry their own. */
    private static Vec3 speed(Entity entity) {
        if (entity instanceof ServerPlayer p) {
            Vec3 v = SPEED.remove(p.getUUID());
            return v == null ? Vec3.ZERO : v;
        }
        return entity.getDeltaMovement();
    }

    private static boolean airborne(ServerPlayer player) {
        return player.isFallFlying() || player.getAbilities().flying;
    }

    /**
     * The top of what the player stands or jumps off (within two blocks under their feet), rebuilt in snow on
     * the far side wherever that side is air. Ground and most building are the same on both sides ({@link SkyBand}), so
     * this only stands in for what has no copy.
     */
    static void pad(ServerLevel from, ServerLevel to, Player player) {
        BlockPos feet = player.blockPosition();
        for (int down = 1; down <= 2; down++) {
            BlockPos support = feet.below(down);
            if (from.getBlockState(support).getCollisionShape(from, support).isEmpty()) {
                continue;
            }
            if (!to.isInWorldBounds(support)) {
                return;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos at = support.offset(dx, 0, dz);
                    if (!from.getBlockState(at).getCollisionShape(from, at).isEmpty() && to.getBlockState(at).isAir()) {
                        to.setBlock(at, PAD, Block.UPDATE_ALL);
                    }
                }
            }
            return;
        }
    }
}
