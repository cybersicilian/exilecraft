package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.Collections;
import java.util.IdentityHashMap;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
 *       in the Long Noon, never refused. Overhead fixed-noon light caught on tagged collectors (mirrors, Ritual Cairns and end rods)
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
    static final int TICK_INTERVAL = 40;
    private static final int SCAN_RADIUS = 16;
    private static final TagKey<Block> COLLECTORS = TagKey.create(Registries.BLOCK, ExileFrontier.id("noon_collectors"));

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

        Map<BlockPos, NoonBeam.Pulse> visited = new HashMap<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isRemoved() || !player.isAlive()) continue;
            BlockPos center = player.blockPosition();
            boolean shown = false;
            for (BlockPos p : BlockPos.betweenClosed(
                    center.offset(-SCAN_RADIUS, -4, -SCAN_RADIUS),
                    center.offset(SCAN_RADIUS, 8, SCAN_RADIUS))) {
                if (!LoadedBlockGrid.ready(level, p) || !isMirror(level.getBlockState(p))) continue;
                BlockPos mirror = p.immutable();
                once(level, visited, mirror);
                if (!shown && center.distSqr(mirror) <= 25) {
                    ExileHints.fire(player, "exile_frontier:reach_guide", "noon_reader",
                            HintTip.Where.of(level.getBlockState(mirror), mirror));
                    shown = true;
                }
            }
        }
        // Keep local order and one budget, even if several travellers follow the same distant collector.
        for (ServerPlayer player : level.players()) NoonWatch.tick(player, level, visited);
    }

    static NoonBeam.Pulse once(ServerLevel level, Map<BlockPos, NoonBeam.Pulse> visited, BlockPos source) {
        return visited.computeIfAbsent(source, key -> pulse(level, key));
    }

    /** Sends overhead noon light from {@code mirror} into adjacent or horizontally beam-aligned FE receivers. */
    public static int deliverNoonBeam(ServerLevel level, BlockPos mirror) {
        return pulse(level, mirror).sent();
    }

    private static NoonBeam.Pulse pulse(ServerLevel level, BlockPos mirror) {
        if (!LoadedBlockGrid.ready(level, mirror)) return new NoonBeam.Pulse(0, NoonBeam.Stop.UNLOADED, mirror);
        if (!level.canSeeSky(mirror.above())) return new NoonBeam.Pulse(0, NoonBeam.Stop.SHADE, mirror);
        Set<IEnergyStorage> served = Collections.newSetFromMap(new IdentityHashMap<>());
        var receipt = NoonBeam.trace(mirror, at -> readable(level, at),
                (at, face, budget) -> pushFe(level, at, face, budget, served));
        if (receipt.sent() > 0) glint(level, mirror);
        return receipt;
    }

    /** A loaded face may delegate to a controller in a sleeping neighbour chunk. Check before capability lookup. */
    static BlockState readable(ServerLevel level, BlockPos at) {
        if (!LoadedBlockGrid.ready(level, at)) return null;
        BlockState state = level.getBlockState(at);
        if (state.hasBlockEntity() && level.getBlockEntity(at) instanceof FormedPartBlockEntity part
                && !LoadedBlockGrid.ready(level, part.masterPos())) return null;
        return state;
    }

    private static void glint(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                4, 0.15, 0.2, 0.15, 0.01);
    }

    private static int pushFe(ServerLevel level, BlockPos target, Direction face, int budget, Set<IEnergyStorage> served) {
        if (budget <= 0 || readable(level, target) == null) return 0;
        var master = com.cybersicilian.exile_core.multiblock.form.FormedParts.loadedMaster(level, target).orElse(null);
        if (master != null && ReachWorks.VEIL.matches(master) && ReachWorks.VEIL.tier(master) > 0
                && Reach.of(level).orElse(null) == Reach.LONG_NOON) {
            int sent = ReachWorks.charge(master, budget);
            if (sent > 0) glint(level, target);
            return sent;
        }
        IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, face);
        if (store == null) {
            // A missing port may be a deliberate face rule. Only fall back for a wholly unsided device.
            for (Direction side : Direction.values()) {
                if (side != face && level.getCapability(Capabilities.EnergyStorage.BLOCK, target, side) != null) return 0;
            }
            store = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, null);
        }
        if (store == null || !store.canReceive() || served.contains(store)) return 0;
        int sent = Math.clamp(store.receiveEnergy(budget, false), 0, budget);
        if (sent > 0) {
            served.add(store);
            glint(level, target);
        }
        return sent;
    }

    /** The pack decides what collects a pulse. Ordinary prismarine and unrelated machinery are opaque. */
    public static boolean isMirror(BlockState state) {
        return state.is(COLLECTORS);
    }
}
