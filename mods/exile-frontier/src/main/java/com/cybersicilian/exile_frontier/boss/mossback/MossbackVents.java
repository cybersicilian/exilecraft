package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The Vent Cycle, phase 2 on (docs/bosses/05-mossback-engine.md § Attacks): every {@link #EVERY} ticks the shrine's steam
 * vents burst one after another, clockwise, {@link #STEP} ticks apart, starting at the vent nearest the Engine. Each
 * grate rattles and gives off wisps {@link #TELL} ticks before it bursts ({@code vent_rattle}); the burst is a 2×2
 * column of steam {@link #HIGH} blocks high that takes 25% and lifts you a block (no fall damage), and the vines within
 * {@link #GROW} blocks of it grow in at once, grown, with no sprout stage (the vent's own rattle is their tell).
 * <p>The vents are the shrine's copper grates in the floor ({@link #VENTS}), found on the ring round the plinth when a
 * cycle starts, so the shrine's rotation never matters; an arena with no grates (a spawn egg's) has no cycle. Nothing
 * vents inside radius 13: the way out is the inner ring. It runs beside the Engine's other attacks, not instead of them.
 */
final class MossbackVents {
    static final int EVERY = 300, STEP = 10, TELL = 30, HIGH = 6, FIRST = 120;
    static final double RING = 16.0, RING_SPAN = 2.5, HALF = 1.25, GROW = 4.0;
    /** Weight of its attack damage (the burrow's 40% is 1): 25%. */
    static final float BURST = 0.625F;
    /** The shrine's vent grates. */
    static final TagKey<Block> VENTS = TagKey.create(Registries.BLOCK, ExileFrontier.id("mossback_vents"));

    private final MossbackEngineEntity engine;
    private int ventIn = FIRST, ticks = -1;
    private final List<Vec3> order = new ArrayList<>();

    MossbackVents(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    boolean running() {
        return ticks >= 0;
    }

    /** Each tick of the fight in phase 2 on, docked or not; it starts a cycle when its time comes. */
    void tick(ServerLevel level) {
        if (ticks < 0) {
            if (engine.phase() < 2 || engine.attacks().docking() || --ventIn > 0) return;
            ventIn = EVERY;
            start(level);
            return;
        }
        ticks++;
        for (int i = 0; i < order.size(); i++) {
            int since = ticks - i * STEP;
            Vec3 at = order.get(i);
            if (since >= 0 && since < TELL) rattle(level, at, since);
            else if (since == TELL) burst(level, at);
        }
        if (ticks > (order.size() - 1) * STEP + TELL) {
            ticks = -1;
            order.clear();
        }
    }

    /** Finds the vents and orders them clockwise from the one nearest the Engine. */
    void start(ServerLevel level) {
        List<Vec3> found = find(level);
        if (found.isEmpty()) return;
        Vec3 c = engine.centre();
        Vec3 first = found.stream().min(Comparator.comparingDouble(v -> v.distanceToSqr(engine.position()))).orElseThrow();
        double from = Math.atan2(first.z - c.z, first.x - c.x);
        found.sort(Comparator.comparingDouble(v -> Mth.positiveModulo(Math.atan2(v.z - c.z, v.x - c.x) - from, 2.0 * Math.PI)));
        order.clear();
        order.addAll(found);
        ticks = 0;
    }

    /** The middles of the grate patches in the floor on the vent ring. */
    List<Vec3> find(ServerLevel level) {
        Vec3 c = engine.centre();
        int floor = Mth.floor(c.y) - 1, r = Mth.ceil(RING + RING_SPAN);
        List<List<BlockPos>> patches = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx + 0.5, dz + 0.5);
                if (Math.abs(d - RING) > RING_SPAN) continue;
                BlockPos pos = BlockPos.containing(c.x + dx, floor, c.z + dz);
                if (!level.getBlockState(pos).is(VENTS)) continue;
                List<BlockPos> into = null;
                for (List<BlockPos> patch : patches) {
                    if (patch.stream().anyMatch(p -> p.distManhattan(pos) <= 2)) into = patch;
                }
                if (into == null) patches.add(into = new ArrayList<>());
                into.add(pos.immutable());
            }
        }
        List<Vec3> out = new ArrayList<>();
        for (List<BlockPos> patch : patches) {
            double x = 0.0, z = 0.0;
            for (BlockPos p : patch) {
                x += p.getX() + 0.5;
                z += p.getZ() + 0.5;
            }
            out.add(new Vec3(x / patch.size(), c.y, z / patch.size()));
        }
        return out;
    }

    private void rattle(ServerLevel level, Vec3 at, int since) {
        if (since % 3 == 0) {
            level.sendParticles(MossbackRig.fx(MossbackRig.P_STEAM), at.x, at.y + 0.2, at.z, 2 + since / 10, 0.6, 0.1, 0.6, 0.01);
        }
        if (since % 10 == 0) MossbackRig.sound(level, at, "vent_rattle", 1.2F, 0.8F + since / (float) TELL);
    }

    private void burst(ServerLevel level, Vec3 at) {
        for (int y = 0; y < HIGH; y++) {
            level.sendParticles(MossbackRig.fx(MossbackRig.P_JET), at.x, at.y + y + 0.5, at.z, 6, 0.6, 0.4, 0.6, 0.05);
        }
        MossbackRig.sound(level, at, "vent_burst", 2.0F, 1.0F);
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            if (Math.abs(p.getX() - at.x) > HALF + 0.3 || Math.abs(p.getZ() - at.z) > HALF + 0.3) continue;
            if (p.getY() < at.y - 0.5 || p.getY() > at.y + HIGH) continue;
            if (engine.strike(p, BURST, Vec3.ZERO, 0.0)) {
                p.push(0.0, 0.45, 0.0); // a block up
                p.hurtMarked = true;
                p.resetFallDistance();
            }
        }
        float share = engine.players(MossbackEngineEntity.PRESENT).size() <= 1 ? MossbackAttacks.STAMP_SOLO : MossbackAttacks.STAMP_GROUP;
        int r = Mth.ceil(GROW);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > GROW * GROW || engine.getRandom().nextFloat() > share) continue;
                engine.vines().grow(level, BlockPos.containing(at.x + dx, at.y, at.z + dz));
            }
        }
    }
}
