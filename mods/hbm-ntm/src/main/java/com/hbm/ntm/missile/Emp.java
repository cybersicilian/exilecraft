package com.hbm.ntm.missile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The EMP warhead's blackout (plan § 2.3, #2528): for two minutes every FE store in {@link #RADIUS} blocks of the burst
 * that gives energy up is drained, twice a second, so generators, batteries, wires and their machines stop; a machine
 * whose own store only takes energy in starves once its buffer runs out. {@link #stopped} answers for the pack's own
 * machines. Held in memory: a restart ends a blackout early.
 */
public final class Emp {
    /** Blocks from the burst that go dark. */
    public static final int RADIUS = 48;
    /** Ticks they stay dark: two minutes. */
    public static final int TICKS = 2400;

    private record Zone(BlockPos centre, long until) {}

    private static final Map<ServerLevel, List<Zone>> ZONES = new WeakHashMap<>();

    private Emp() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) tick(level);
        });
    }

    /** A burst at {@code at}: the blackout starts now. */
    public static void pulse(ServerLevel level, BlockPos at) {
        ZONES.computeIfAbsent(level, l -> new ArrayList<>()).add(new Zone(at.immutable(), level.getGameTime() + TICKS));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5, 200, RADIUS / 4.0, 4, RADIUS / 4.0, 0.5);
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 6f, 0.5f);
        drain(level, at);
    }

    /** Whether {@code pos} is inside a blackout now. */
    public static boolean stopped(ServerLevel level, BlockPos pos) {
        List<Zone> zones = ZONES.get(level);
        if (zones == null) return false;
        long now = level.getGameTime();
        for (Zone z : zones) {
            if (z.until > now && z.centre.distSqr(pos) <= (double) RADIUS * RADIUS) return true;
        }
        return false;
    }

    static void tick(ServerLevel level) {
        List<Zone> zones = ZONES.get(level);
        if (zones == null || zones.isEmpty()) return;
        long now = level.getGameTime();
        zones.removeIf(z -> z.until <= now);
        if (now % 10 != 0) return;
        for (Zone z : zones) drain(level, z.centre);
    }

    private static void drain(ServerLevel level, BlockPos centre) {
        double r2 = (double) RADIUS * RADIUS;
        int c0x = (centre.getX() - RADIUS) >> 4, c1x = (centre.getX() + RADIUS) >> 4;
        int c0z = (centre.getZ() - RADIUS) >> 4, c1z = (centre.getZ() + RADIUS) >> 4;
        for (int cx = c0x; cx <= c1x; cx++) {
            for (int cz = c0z; cz <= c1z; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos pos = be.getBlockPos();
                    if (pos.distSqr(centre) > r2) continue;
                    IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
                    if (store != null && store.canExtract() && store.getEnergyStored() > 0) {
                        store.extractEnergy(store.getEnergyStored(), false);
                    }
                }
            }
        }
    }
}
