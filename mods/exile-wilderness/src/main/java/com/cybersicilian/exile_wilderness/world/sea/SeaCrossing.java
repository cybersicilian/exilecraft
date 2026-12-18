package com.cybersicilian.exile_wilderness.world.sea;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Through the dark water (docs/fathom.md, "The seam"): anything in the overworld's sea that sinks below
 * {@link Fathom#CROSS_DOWN} over the abyss comes out in the Fathom at the same x, y and z, and anything that rises to
 * {@link Fathom#CROSS_UP} in the Fathom comes out in the overworld the same way, keeping its speed, heading, air and
 * riders. Both lie where the two worlds hold the same terrain. Only the sea crosses: a column the abyss doesn't open
 * under, or a dry cave, crosses nothing. Moves wait for the end of the server tick. The Welkin's SkyCrossing is the
 * same idea through cloud.
 */
public final class SeaCrossing {
    /** Holds the far side's chunks round a player near the seam; lapses soon after they leave it. */
    private static final TicketType<ChunkPos> READY =
            TicketType.create("exile_wilderness:seam", Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final int READY_EVERY = 10;
    private static final int READY_RADIUS = 3;
    /** How far from the seam the far side is made ready. */
    private static final int NEAR = 28;
    /** Creatures are looked at this often, in ticks; players every tick. */
    private static final int CREATURES_EVERY = 4;
    private static final Map<UUID, Runnable> PENDING = Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Map<UUID, Vec3> SPEED = Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Map<ServerPlayer, Vec3> LAST = new WeakHashMap<>();

    private SeaCrossing() {
    }

    /** Where something at this height should go, or null to stay ({@link Seam#move}). */
    static @Nullable ResourceKey<Level> destination(ResourceKey<Level> dimension, double y, boolean inWater,
            DoubleSupplier share) {
        boolean fathom = dimension == Fathom.LEVEL;
        if (!fathom && dimension != Level.OVERWORLD) {
            return null;
        }
        // The column is only looked up where the height could call for a crossing at all.
        boolean ask = fathom ? y >= Fathom.BAND_BLEND && y < Fathom.CROSS_UP : y < Fathom.CROSS_DOWN && inWater;
        return switch (Seam.move(fathom, y, inWater, ask ? share.getAsDouble() : 1)) {
            case DOWN -> Fathom.LEVEL;
            case UP -> Level.OVERWORLD;
            case STAY -> null;
        };
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SeaDeeps.fathomOpen()) {
            return;
        }
        ResourceKey<Level> here = player.level().dimension();
        if (here != Level.OVERWORLD && here != Fathom.LEVEL) {
            return;
        }
        Vec3 before = LAST.put(player, player.position());
        boolean near = Math.abs(player.getY() - Fathom.CROSS_DOWN) <= NEAR;
        if (before != null && near) {
            SPEED.put(player.getUUID(), player.position().subtract(before));
        }
        check(player);
        if (near && player.tickCount % READY_EVERY == 0) {
            ServerLevel to = player.server.getLevel(here == Level.OVERWORLD ? Fathom.LEVEL : Level.OVERWORLD);
            if (to != null && (here == Fathom.LEVEL || SeaDeeps.share(player.getBlockX(), player.getBlockZ()) > 0)) {
                to.getChunkSource().addRegionTicket(READY, player.chunkPosition(), READY_RADIUS, player.chunkPosition());
            }
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player) && entity.tickCount % CREATURES_EVERY == 0 && SeaDeeps.fathomOpen()) {
            check(entity);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        Runnable[] moves;
        // Entities tick on several threads in the pack (the Async mod), so crossings are noted from any of them.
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

    private static void check(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || entity.isPassenger() || entity.isRemoved()) {
            return;
        }
        ResourceKey<Level> to = destination(level.dimension(), entity.getY(), entity.isInWater(),
                () -> SeaDeeps.share(entity.getBlockX(), entity.getBlockZ()));
        if (to != null) {
            PENDING.putIfAbsent(entity.getUUID(), () -> cross(entity, level, to));
        }
    }

    /** Moves the entity (and its riders) through the seam; the entity on the far side, or null. */
    static @Nullable Entity cross(Entity entity, ServerLevel from, ResourceKey<Level> toKey) {
        ServerLevel to = from.getServer().getLevel(toKey);
        if (to == null || entity.isRemoved() || entity.level() != from) {
            return null;
        }
        Vec3 speed = entity instanceof ServerPlayer p ? SPEED.getOrDefault(p.getUUID(), Vec3.ZERO) : entity.getDeltaMovement();
        SPEED.remove(entity.getUUID());
        int air = entity.getAirSupply();
        Entity moved = entity.changeDimension(new DimensionTransition(to, entity.position(), speed, entity.getYRot(),
                entity.getXRot(), DimensionTransition.DO_NOTHING));
        if (moved == null) {
            return null;
        }
        moved.setAirSupply(air);
        if (moved instanceof ServerPlayer player) {
            player.setDeltaMovement(speed);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        return moved;
    }
}
