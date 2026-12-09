package com.cybersicilian.exile_wilderness.world.globe;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Crossing between the globe's layers on plain teleports (docs/globe.md, #1574, #1575). Anything that falls through a
 * layer's floor comes out under the next layer's roof at half the coordinates; a player who breaks the top block of a
 * roof from below climbs into the layer above at twice them; anything that falls through the Core's floor comes up on
 * its far side, turned over ({@link GlobeMap}). Each arrival is a walled hollow with a lantern, carved once and found
 * again by the lantern, so a crossing never lands in lava or over a drop. Moves wait for the end of the server tick,
 * never mid-iteration. Exile Portals (#1572) will make the holes see-through; this stays as its fallback.
 */
public final class LayerCrossing {
    /** Crossings waiting for the end of the tick, by entity. */
    private static final Map<UUID, Runnable> PENDING = new LinkedHashMap<>();

    private LayerCrossing() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            checkFloor(player);
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Player)) {
            checkFloor(event.getEntity());
        }
    }

    /** A player breaking the top block of a seamed roof from below climbs through it. */
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = event.getPos();
        GlobeLayers.Layer above = GlobeLayers.above(level.dimension());
        if (above == null || pos.getY() != GlobeLayers.roofTop(level)
                || player.getY() >= pos.getY() || !event.getState().is(above.floor().seam().get())) {
            return;
        }
        PENDING.put(player.getUUID(), () -> climb(player, level, above));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        Runnable[] moves = PENDING.values().toArray(Runnable[]::new);
        PENDING.clear();
        for (Runnable move : moves) {
            move.run();
        }
    }

    public static void onServerStopped() {
        PENDING.clear();
    }

    /** Queues a move for the end of this server tick, once per entity (a burrow's crossing, {@link BurrowCrossing}). */
    static void later(Entity entity, Runnable move) {
        PENDING.putIfAbsent(entity.getUUID(), move);
    }

    private static void checkFloor(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || entity.isPassenger() || entity.isRemoved()
                || entity.getY() >= level.getMinBuildHeight() - 1) {
            return;
        }
        GlobeLayers.Layer layer = GlobeLayers.of(level.dimension());
        if (layer != null) {
            PENDING.putIfAbsent(entity.getUUID(), () -> fall(entity, level, layer));
        }
    }

    /** Down through a floor: to the layer below's roof, or through the centre to the far side. */
    static void fall(Entity entity, ServerLevel from, GlobeLayers.Layer layer) {
        if (entity.isRemoved() || entity.level() != from) {
            return;
        }
        Arrival arrival = below(from.getServer(), layer, entity.getX(), entity.getZ(), entity.getYRot());
        if (arrival != null) {
            entity.ejectPassengers();
            send(entity, arrival);
        }
    }

    /** Up through a roof, to the layer above, just over its floor. */
    static void climb(ServerPlayer player, ServerLevel from, GlobeLayers.Layer above) {
        if (player.isRemoved() || player.level() != from) {
            return;
        }
        Arrival arrival = up(from.getServer(), above, player.getX(), player.getZ(), player.getYRot());
        if (arrival != null) {
            player.stopRiding();
            send(player, arrival);
        }
    }

    /** Where falling through this layer's floor at (x, z) comes out, with its hollow carved; null if not loaded. */
    static @Nullable Arrival below(MinecraftServer server, GlobeLayers.Layer layer, double x, double z, float yaw) {
        GlobeLayers.Floor floor = layer.floor();
        ServerLevel to = server.getLevel(floor.below());
        if (to == null) {
            return null;
        }
        if (floor.throughCentre()) {
            double[] far = GlobeMap.antipode(x, z, GlobeLayers.coreRadius());
            return new Arrival(to, hollow(to, far[0], far[1], false, layer.shell().get()), GlobeMap.flipYaw(yaw));
        }
        GlobeLayers.Layer next = GlobeLayers.of(floor.below());
        BlockState shell = next == null ? Blocks.STONE.defaultBlockState() : next.shell().get();
        return new Arrival(to, hollow(to, x * floor.scale(), z * floor.scale(), true, shell), yaw);
    }

    /** Where climbing through the roof under {@code above} at (x, z) comes out; null if that layer isn't loaded. */
    static @Nullable Arrival up(MinecraftServer server, GlobeLayers.Layer above, double x, double z, float yaw) {
        ServerLevel to = server.getLevel(above.dimension());
        if (to == null) {
            return null;
        }
        double scale = above.floor().scale();
        return new Arrival(to, hollow(to, x / scale, z / scale, false, above.shell().get()), yaw);
    }

    /**
     * A walled 3x3x3 hollow at (x, z): just under the roof's seam band, or just over the floor's. The lantern in its
     * corner marks it, so a second crossing here reuses it instead of carving through what a player built.
     */
    static Vec3 hollow(ServerLevel level, double x, double z, boolean underRoof, BlockState shell) {
        int cx = (int) Math.floor(x);
        int cz = (int) Math.floor(z);
        int base = underRoof
                ? GlobeLayers.roofTop(level) - GlobeLayers.BAND - 4
                : level.getMinBuildHeight() + GlobeLayers.BAND;
        BlockPos lantern = new BlockPos(cx + 1, base + 1, cz + 1);
        if (!level.getBlockState(lantern).is(Blocks.LANTERN)) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = 0; dy <= 4; dy++) {
                        boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2 || dy == 0 || dy == 4;
                        level.setBlock(new BlockPos(cx + dx, base + dy, cz + dz),
                                wall ? shell : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
            level.setBlock(lantern, Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        }
        return new Vec3(cx + 0.5, base + 1, cz + 0.5);
    }

    /**
     * Moves an entity to an arrival, with a crumble of rock and a puff of dust. A mod that guards travel into its own
     * dimension (MineTorio's biter world) never refuses it ({@link DeliberateTravel}).
     */
    static void send(Entity entity, Arrival arrival) {
        Vec3 at = arrival.at();
        entity.resetFallDistance();
        DeliberateTravel.run(() -> {
            if (entity instanceof ServerPlayer player) {
                player.teleportTo(arrival.level(), at.x, at.y, at.z, arrival.yaw(), player.getXRot());
                player.resetFallDistance();
            } else {
                entity.teleportTo(arrival.level(), at.x, at.y, at.z, Set.of(), arrival.yaw(), entity.getXRot());
            }
        });
        arrival.level().playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0F, 0.5F);
        arrival.level().sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 20, 0.4, 0.6, 0.4, 0.01);
    }

    /** Where a crossing comes out: the level, the spot in its hollow, and the yaw to face. */
    record Arrival(ServerLevel level, Vec3 at, float yaw) {
    }
}
