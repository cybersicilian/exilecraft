package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile_core.pottery.PitKilnBlock;
import com.cybersicilian.exile_core.pottery.PitKilnBlockEntity;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Filling and lighting a pit kiln, animated on the client (Ian, 2026-11-29: skeuomorphic actions are animated). The
 * kiln's logic is being reworked elsewhere, so these effects read only what the client already has (the pieces, the
 * fill count, the STAGE and LIT block state) and touch no kiln code: a piece laid in drops onto its spot with a
 * little bounce; each piece, grass, stick or fuel going in throws a few bits of it; and the moment the kiln catches, a
 * ring of flame and a gout of smoke. The hand swing comes from the block's use result. Every client that draws the
 * kiln makes its own copy, so all players nearby see them; a kiln off screen for a while catches up silently.
 */
final class KilnEffects {
    private static final float DROP_TICKS = 5f;

    private static final class Memory {
        final boolean[] had = new boolean[PitKilnBlockEntity.SLOTS];
        final long[] dropped = new long[PitKilnBlockEntity.SLOTS];
        int fills, stage;
        boolean lit;
        long seen;
    }

    private final Map<PitKilnBlockEntity, Memory> memory = new WeakHashMap<>();

    /** Call once per frame before drawing: diffs against last frame and throws the particles. */
    void update(PitKilnBlockEntity be, float now) {
        Level level = be.getLevel();
        if (level == null) return;
        int stage = be.getBlockState().getValue(PitKilnBlock.STAGE);
        boolean lit = be.getBlockState().getValue(PitKilnBlock.LIT);
        Memory mem = memory.get(be);
        boolean fresh = mem != null && now - mem.seen <= 3;
        if (mem == null) {
            mem = new Memory();
            Arrays.fill(mem.dropped, -1);
            memory.put(be, mem);
        }
        BlockPos pos = be.getBlockPos();
        int slots = Math.min(PitKilnBlockEntity.SLOTS, be.pieces().size());
        for (int i = 0; i < slots; i++) {
            ItemStack s = be.pieces().get(i);
            boolean has = !s.isEmpty();
            if (fresh && has && !mem.had[i]) {
                mem.dropped[i] = (long) now;
                float[] spot = PotteryRenderers.Kiln.spot(i);
                bits(level, pos, new ItemParticleOption(ParticleTypes.ITEM, s.copyWithCount(1)), spot[0], spot[1], 4);
            }
            mem.had[i] = has;
        }
        // every accepted item raises one or the other (energy is capped at the need, kindling is not)
        int fills = be.energy() + be.kindling();
        if (fresh && (fills > mem.fills || stage > mem.stage) && stage > PitKilnBlock.PIECES && stage <= PitKilnBlock.FUELLED) {
            // what went in, by the layer it is building: grass, then sticks, then fuel
            ItemStack bit = new ItemStack(stage == PitKilnBlock.GRASS ? Items.SHORT_GRASS
                    : stage == PitKilnBlock.STICKS ? Items.STICK : Items.CHARCOAL);
            bits(level, pos, new ItemParticleOption(ParticleTypes.ITEM, bit), 0.5f, 0.5f, 6);
        }
        if (fresh && lit && !mem.lit) ignite(level, pos);
        mem.fills = fills;
        mem.stage = stage;
        mem.lit = lit;
        mem.seen = (long) now;
    }

    /** Extra height for slot i's piece while it drops in (0 once it has landed). */
    float drop(PitKilnBlockEntity be, int i, float now) {
        Memory mem = memory.get(be);
        if (mem == null || mem.dropped[i] < 0) return 0f;
        float t = (now - mem.dropped[i]) / DROP_TICKS;
        if (t >= 1f) {
            mem.dropped[i] = -1;
            return 0f;
        }
        // falls in from a hand's height, then a small bounce
        if (t < 0.7f) {
            float k = t / 0.7f;
            return 0.3f * (1f - k * k);
        }
        return 0.03f * (float) Math.sin((t - 0.7f) / 0.3f * Math.PI);
    }

    /** A few bits of what went in, tossed up from (x, z) in the block. */
    private static void bits(Level level, BlockPos pos, ParticleOptions particle, float x, float z, int n) {
        RandomSource r = level.random;
        double top = pos.getY() + level.getBlockState(pos).getShape(level, pos).max(Direction.Axis.Y);
        for (int i = 0; i < n; i++) {
            level.addParticle(particle, pos.getX() + x + (r.nextDouble() - 0.5) * 0.2, top + 0.05,
                    pos.getZ() + z + (r.nextDouble() - 0.5) * 0.2,
                    (r.nextDouble() - 0.5) * 0.08, 0.1 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.08);
        }
    }

    /** The kiln catching: a ring of flame licking up through the fuel, and a gout of smoke. */
    private static void ignite(Level level, BlockPos pos) {
        RandomSource r = level.random;
        for (int i = 0; i < 12; i++) {
            double a = i / 12.0 * Math.PI * 2;
            level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.5 + Math.cos(a) * 0.35, pos.getY() + 0.6,
                    pos.getZ() + 0.5 + Math.sin(a) * 0.35, 0, 0.04 + r.nextDouble() * 0.04, 0);
        }
        for (int i = 0; i < 6; i++) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.6, pos.getY() + 0.9,
                    pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.6, 0, 0.06, 0);
        }
        level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 0, 0, 0);
    }
}
