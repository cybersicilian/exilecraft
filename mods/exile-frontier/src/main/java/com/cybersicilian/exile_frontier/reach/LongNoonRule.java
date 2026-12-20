package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Long Noon's rule (#3300; docs/progression/acts/act-10-reaches.md § The four):
 * <ul>
 *   <li><b>Rule (soft):</b> power travels only as light — wire and off-rule power run at {@link #OFF_RULE_RATE} (1/4)
 *       in the Long Noon, never refused. Overhead fixed-noon light caught on mirrors, beacons, glass lenses or end rods
 *       delivers {@link #NOON_BEAM_FE} directly to adjacent or beam-aligned capacitors and machines
 *       ({@code Capabilities.EnergyStorage.BLOCK}).</li>
 *   <li><b>Hazard:</b> none.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class LongNoonRule {
    /** Soft gate: off-rule wire/machines in the Long Noon run at a quarter rate, never refused. */
    public static final double OFF_RULE_RATE = 0.25;
    /** Energy delivered per noon-beam pulse from an open-sky reflector/mirror to a beam-aligned receiver. */
    public static final int NOON_BEAM_FE = 40_000;
    private static final int TICK_INTERVAL = 40;
    private static final int SCAN_RADIUS = 16;
    private static final int BEAM_RANGE = 16;

    private LongNoonRule() {}

    /** Soft rate multiplier for off-rule wire/machines in {@code level}. */
    public static double machineRate(Level level) {
        return level != null && Reach.of(level).orElse(null) == Reach.LONG_NOON ? OFF_RULE_RATE : 1.0;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (Reach.of(level).orElse(null) != Reach.LONG_NOON) return;
        if (level.getGameTime() % TICK_INTERVAL != 0 || level.players().isEmpty()) return;

        Set<BlockPos> visited = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos center = player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(
                    center.offset(-SCAN_RADIUS, -4, -SCAN_RADIUS),
                    center.offset(SCAN_RADIUS, 8, SCAN_RADIUS))) {
                BlockState st = level.getBlockState(p);
                if (!isMirror(st) || !level.canSeeSky(p.above())) continue;
                BlockPos mirror = p.immutable();
                if (visited.add(mirror)) deliverNoonBeam(level, mirror);
            }
        }
    }

    /** Sends overhead noon light from {@code mirror} into adjacent or horizontally beam-aligned FE receivers. */
    public static int deliverNoonBeam(ServerLevel level, BlockPos mirror) {
        int delivered = 0;
        // Direct adjacent receivers (e.g., beam sink or capacitor directly touching the mirror)
        for (Direction dir : Direction.values()) {
            BlockPos target = mirror.relative(dir);
            delivered += pushFe(level, target, dir.getOpposite(), NOON_BEAM_FE - delivered);
            if (delivered >= NOON_BEAM_FE) break;
        }
        // Horizontal optical line-of-sight beams up to BEAM_RANGE blocks to the first receiver
        if (delivered < NOON_BEAM_FE) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                for (int step = 1; step <= BEAM_RANGE && delivered < NOON_BEAM_FE; step++) {
                    BlockPos cursor = mirror.relative(dir, step);
                    BlockState st = level.getBlockState(cursor);
                    if (st.isAir() || isMirror(st)) continue;
                    int sent = pushFe(level, cursor, dir.getOpposite(), NOON_BEAM_FE - delivered);
                    if (sent > 0) {
                        delivered += sent;
                        level.sendParticles(ParticleTypes.END_ROD,
                                cursor.getX() + 0.5, cursor.getY() + 0.5, cursor.getZ() + 0.5,
                                6, 0.2, 0.2, 0.2, 0.01);
                    }
                    break;
                }
            }
        }
        if (delivered > 0) {
            level.sendParticles(ParticleTypes.END_ROD,
                    mirror.getX() + 0.5, mirror.getY() + 0.9, mirror.getZ() + 0.5,
                    4, 0.15, 0.2, 0.15, 0.01);
        }
        return delivered;
    }

    private static int pushFe(ServerLevel level, BlockPos target, Direction face, int budget) {
        if (budget <= 0) return 0;
        IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, face);
        if (store == null) store = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, null);
        return (store != null && store.canReceive()) ? store.receiveEnergy(budget, false) : 0;
    }

    /** True for optical reflectors/mirrors that catch the Long Noon's sun: Prism mirrors, beacons, end rods, tinted/clear glass. */
    public static boolean isMirror(BlockState state) {
        if (state.is(Blocks.BEACON) || state.is(Blocks.END_ROD)) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) return false;
        String path = id.getPath();
        return path.contains("mirror") || path.contains("prism") || path.contains("laser");
    }
}
