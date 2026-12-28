package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Cranking the Slag Regent's dampers (docs/bosses/07-slag-regent.md, #3095). While a Regent breathes through a stack,
 * its damper is not flipped with a click: it is cranked shut by holding use on it. Each tick a player holds on adds one
 * crank-tick, so two on one damper shut it in half the time; {@link #needed} says how many it takes for the party. A hit
 * pauses the cranker (their hurt time), and what was cranked is kept until the damper shuts or is blown open. Whoever
 * cranks is not fighting, which is the choice the fight asks of every group.
 *
 * <p>The stand-in wheel is the damper itself, the crimson trapdoor on the stack ({@link RegentFlues#damper}); the
 * plan's damper wheel block is art owed. Anything else that stops the vent (a block, a sail, redstone on the
 * trapdoor) still chokes it at once: the lever is the condition, not the crank.
 */
final class RegentCrank {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    /** How near its damper a cranker must stay, blocks. */
    static final double REACH = 5.0;
    /** How near a living Regent a damper is cranked, not flipped (the event's search). */
    static final double NEAR = 48.0;
    /** A held use clicks every four ticks: a grip older than this has let go. */
    private static final int FRESH = 6;

    private record Grip(BlockPos vent, long at) {
    }

    private final SlagRegentEntity regent;
    private final Map<BlockPos, Integer> progress = new HashMap<>();
    private final Map<UUID, Grip> hands = new HashMap<>();

    RegentCrank(SlagRegentEntity regent) {
        this.regent = regent;
    }

    /** Crank-ticks a damper takes: 60 solo, 90 for two or three, 120 for four to six, 160 past that; half again in the Overpour. */
    static int needed(int players, boolean overpour) {
        int base = players <= 1 ? 60 : players <= 3 ? 90 : players <= 6 ? 120 : 160;
        return overpour ? base * 3 / 2 : base;
    }

    /** Whether the block at {@code pos} looks like a stack's damper: a trapdoor lying on forge pillar. Either side. */
    static boolean damper(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof TrapDoorBlock
                && level.getBlockState(pos.below()).is(FrontierRegistries.FORGE_PILLAR.get());
    }

    /** Server: {@code player} has a hand on the damper at {@code pos}. False if it is not one of this Regent's. */
    boolean use(ServerLevel level, Player player, BlockPos pos) {
        if (!regent.isAlive() || !regent.flues().vents().contains(pos)) return false;
        hands.put(player.getUUID(), new Grip(pos.immutable(), level.getGameTime()));
        return true;
    }

    /** Someone cranking now, for the ladle to aim at; null if nobody is. */
    @Nullable Player cranker(ServerLevel level) {
        long now = level.getGameTime();
        for (Map.Entry<UUID, Grip> e : hands.entrySet()) {
            Player p = level.getPlayerByUUID(e.getKey());
            if (p != null && p.isAlive() && now - e.getValue().at() <= FRESH) return p;
        }
        return null;
    }

    /** How far the damper at {@code vent} has been cranked, in crank-ticks, for a test. */
    int progress(BlockPos vent) {
        return progress.getOrDefault(vent, 0);
    }

    /** Server, each tick: every hand still on a damper turns it one crank-tick, and a damper cranked far enough shuts. */
    void tick(ServerLevel level) {
        if (hands.isEmpty() && progress.isEmpty()) return;
        long now = level.getGameTime();
        int need = needed(regent.fighters(), regent.phase() >= 3);
        Map<BlockPos, Integer> turning = new HashMap<>();
        Iterator<Map.Entry<UUID, Grip>> it = hands.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Grip> e = it.next();
            Grip grip = e.getValue();
            Player p = level.getPlayerByUUID(e.getKey());
            if (p == null || !p.isAlive() || now - grip.at() > FRESH
                    || p.distanceToSqr(Vec3.atCenterOf(grip.vent())) > REACH * REACH) {
                it.remove();
                continue;
            }
            if (p.hurtTime > 0) continue; // a hit pauses the crank; what was cranked is kept
            turning.merge(grip.vent(), 1, Integer::sum);
        }
        // What was cranked is kept only while the damper stands open: shut, or blown open again, it starts over.
        progress.keySet().removeIf(vent -> !open(level, vent));
        for (Map.Entry<BlockPos, Integer> e : turning.entrySet()) {
            BlockPos vent = e.getKey();
            if (!open(level, vent)) continue; // already shut: holding on does nothing
            int done = progress.merge(vent, e.getValue(), Integer::sum);
            if (done >= need) {
                shut(level, vent);
                progress.remove(vent);
            } else if (now % 4 == 0) {
                level.playSound(null, vent, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1.0F, 0.6F + 0.8F * done / need);
                level.sendParticles(FX.get("soot"), vent.getX() + 0.5, vent.getY() + 0.6, vent.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0.0);
            }
        }
        if (now % 4 == 0) {
            for (Map.Entry<UUID, Grip> e : hands.entrySet()) {
                Player p = level.getPlayerByUUID(e.getKey());
                if (p == null) continue;
                int done = open(level, e.getValue().vent()) ? progress.getOrDefault(e.getValue().vent(), 0) : need;
                if (p instanceof ServerPlayer operator)
                    Cue.glance(operator, e.getValue().vent(), Cue.Gauge.PROGRESS, done / (double) need);
            }
        }
    }

    private static boolean open(ServerLevel level, BlockPos vent) {
        BlockState state = level.getBlockState(vent);
        return state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN);
    }

    private static void shut(ServerLevel level, BlockPos vent) {
        BlockState state = level.getBlockState(vent);
        level.setBlock(vent, state.setValue(TrapDoorBlock.OPEN, false), Block.UPDATE_ALL);
        level.playSound(null, vent, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 3.0F, 0.5F);
        level.playSound(null, vent, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.0F, 0.6F);
        level.sendParticles(FX.get("soot"), vent.getX() + 0.5, vent.getY() + 0.8, vent.getZ() + 0.5, 16, 0.3, 0.4, 0.3, 0.02);
    }
}
