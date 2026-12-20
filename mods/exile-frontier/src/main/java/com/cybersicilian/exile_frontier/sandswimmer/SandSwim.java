package com.cybersicilian.exile_frontier.sandswimmer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The sand-swimmer's verb (#2183): <b>make it surface</b>. Buried, it hears footfall: a player within {@link #SENSE}
 * who moves. It swims to them under the sand, leaving a furrow of puffs (its tell from afar), and where it reaches
 * them a ring trembles for {@link #TREMBLE} ticks before it bursts up through it, as the Mare Lurker does; then it
 * fights {@link #UP} ticks and sinks. It swims only under loose sand ({@code #minecraft:sand}), so three things make it
 * breach where it can't follow, and a breach strands it on the surface {@link #STRANDED} ticks with its maw open:
 * <ul>
 *   <li><b>stone underfoot</b>: its quarry stands off the sand within {@link #REACH} of the edge; it lunges from the
 *   edge;</li>
 *   <li><b>a thumper</b> or <b>a struck drum</b> ({@link SandLures}): it swims to the thump and comes up under it, and
 *   a lure always wins over footfall.</li>
 * </ul>
 */
final class SandSwim {
    static final int TREMBLE = 20, UP = 100, SINK = 20, STRANDED = 120;
    static final double SENSE = 16.0, STIR = 0.08, SWIM = 0.22, RING = 1.4, ARRIVE = 1.5, REACH = 4.0, BURST = 1.5, TOSS = 0.6;

    private enum Phase { SWIM, TREMBLE, UP, SINK, STRANDED }

    private final SandSwimmerEntity swimmer;
    private Phase phase = Phase.SWIM;
    private int ticks;
    private Vec3 spot = Vec3.ZERO;
    /** The breach under way strands it (a lure, or a quarry off the sand). */
    private boolean strands;
    private @Nullable UUID quarry;
    private final Map<UUID, Vec3> last = new HashMap<>();

    SandSwim(SandSwimmerEntity swimmer) {
        this.swimmer = swimmer;
    }

    /** Resume a surfaced swimmer after loading; transient tell and lure state are not saved. */
    void restoreSurface() {
        phase = Phase.UP;
        ticks = UP;
    }

    /** Whether its melee may run: up, not stranded or sinking. */
    boolean fighting() {
        return phase == Phase.UP;
    }

    void tick(ServerLevel level) {
        switch (phase) {
            case SWIM -> swim(level);
            case TREMBLE -> {
                ringTell(level);
                if (--ticks <= 0) burst(level);
            }
            case UP -> {
                if (--ticks <= 0) {
                    if (onSand(level, swimmer.blockPosition())) sink();
                    else ticks = 20; // off the sand it can't go under: it fights on till it is back on it
                }
            }
            case STRANDED -> {
                swimmer.getNavigation().stop();
                swimmer.setDeltaMovement(0, swimmer.getDeltaMovement().y, 0);
                if (ticks % 10 == 0) level.sendParticles(dust(), swimmer.getX(), swimmer.getY() + 0.3, swimmer.getZ(), 3, 0.4, 0.1, 0.4, 0.02);
                if (--ticks <= 0) {
                    if (onSand(level, swimmer.blockPosition())) sink();
                    else phase = Phase.UP; // breached on stone: it fights there until it is back on sand
                }
            }
            case SINK -> {
                level.sendParticles(dust(), swimmer.getX(), swimmer.getY() + 0.2, swimmer.getZ(), 6, 0.5, 0.1, 0.5, 0.02);
                if (--ticks <= 0) bury();
            }
        }
    }

    // ---- buried ----

    private void swim(ServerLevel level) {
        Vec3 here = swimmer.position();
        Vec3 lure = SandLures.nearest(level, here);
        Player prey = lure == null ? hear(level) : null;
        Vec3 goal = lure != null ? lure : prey != null ? prey.position() : null;
        if (goal == null) return;
        double dx = goal.x - here.x, dz = goal.z - here.z, d = Math.hypot(dx, dz);
        boolean preyOnSand = prey != null && onSand(level, prey.blockPosition());
        if (d <= ARRIVE) {
            if (lure != null) SandLures.spend(level, lure);
            tremble(goal, lure != null || !preyOnSand);
            return;
        }
        double step = Math.min(SWIM, d);
        double nx = here.x + dx / d * step, nz = here.z + dz / d * step;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(nx), (int) Math.floor(nz));
        BlockPos next = BlockPos.containing(nx, y, nz);
        if (!onSand(level, next) || Math.abs(y - here.y) > 2) {
            // The sand ends here: within reach of its quarry or its lure it breaches at the edge and lunges; else it waits.
            if (d <= REACH) {
                if (lure != null) SandLures.spend(level, lure);
                tremble(here, true);
            }
            return;
        }
        swimmer.moveTo(nx, y, nz, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F, 0F);
        if (swimmer.tickCount % 4 == 0) {
            level.sendParticles(dust(), nx, y + 0.1, nz, 2, 0.2, 0.05, 0.2, 0.01); // the furrow: its tell from afar
        }
        if (swimmer.tickCount % 20 == 0) level.playSound(null, next, SoundEvents.SAND_STEP, swimmer.getSoundSource(), 0.6F, 0.6F);
    }

    /** The nearest player within {@link #SENSE} whose feet it heard: one who moved since the last tick it listened. */
    private @Nullable Player hear(ServerLevel level) {
        Player best = null;
        double bestD = SENSE * SENSE;
        Map<UUID, Vec3> seen = new HashMap<>();
        for (Player p : level.getEntitiesOfClass(Player.class, swimmer.getBoundingBox().inflate(SENSE, 6.0, SENSE),
                p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable)) {
            Vec3 was = last.get(p.getUUID());
            seen.put(p.getUUID(), p.position());
            boolean stirred = was != null && Math.hypot(p.getX() - was.x, p.getZ() - was.z) > STIR;
            boolean kept = p.getUUID().equals(quarry); // once hunting, it keeps to its quarry while it is near
            double d = p.distanceToSqr(swimmer);
            if ((stirred || kept) && d <= bestD) {
                best = p;
                bestD = d;
            }
        }
        last.clear();
        last.putAll(seen);
        quarry = best == null ? null : best.getUUID();
        return best;
    }

    // ---- the breach ----

    /** The tell: a ring trembles at {@code at}; a breach that {@code strands} leaves it on the surface. Also the GameTests' way in. */
    void tremble(Vec3 at, boolean strands) {
        spot = at;
        this.strands = strands;
        phase = Phase.TREMBLE;
        ticks = TREMBLE;
        swimmer.tell();
        swimmer.level().playSound(null, BlockPos.containing(at), SoundEvents.WARDEN_DIG, swimmer.getSoundSource(), 0.8F, 1.1F);
    }

    private void ringTell(ServerLevel level) {
        int points = 10;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0 * (i + ticks * 0.3) / points;
            level.sendParticles(dust(), spot.x + Math.cos(a) * RING, spot.y + 0.05, spot.z + Math.sin(a) * RING, 1, 0.05, 0.05, 0.05, 0.02);
        }
    }

    private void burst(ServerLevel level) {
        swimmer.moveTo(spot.x, spot.y, spot.z, swimmer.getYRot(), 0F);
        swimmer.setBuried(false);
        swimmer.act();
        swimmer.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 1.3F);
        level.sendParticles(dust(), spot.x, spot.y + 0.5, spot.z, 30, RING * 0.6, 0.5, RING * 0.6, 0.12);
        // A lunge from the edge reaches a little further than the ring.
        double reach = strands ? RING + 1.5 : RING;
        float weight = (float) (swimmer.parts().broken(SandSwimmers.MAW) ? BURST / 2.0 : BURST);
        for (Player p : level.getEntitiesOfClass(Player.class, swimmer.getBoundingBox().inflate(reach, 1.0, reach),
                p -> p.isAlive() && !p.isSpectator() && Math.hypot(p.getX() - spot.x, p.getZ() - spot.z) <= reach)) {
            if (!swimmer.strike(p, weight)) continue;
            p.setDeltaMovement(p.getDeltaMovement().x, TOSS, p.getDeltaMovement().z);
            p.hasImpulse = true;
            p.hurtMarked = true;
        }
        phase = strands ? Phase.STRANDED : Phase.UP;
        ticks = strands ? STRANDED : UP;
        if (strands) swimmer.playSound(SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.6F); // flopping on the surface
    }

    private void sink() {
        phase = Phase.SINK;
        ticks = SINK;
        swimmer.tell();
        swimmer.playSound(SoundEvents.WARDEN_DIG, 0.8F, 1.2F);
    }

    private void bury() {
        swimmer.setBuried(true);
        swimmer.setTarget(null);
        swimmer.getNavigation().stop();
        quarry = null;
        last.clear();
        phase = Phase.SWIM;
    }

    /** Loose sand under a spot (the block a mob at {@code feet} stands on). */
    static boolean onSand(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).is(BlockTags.SAND) || level.getBlockState(feet).is(BlockTags.SAND);
    }

    private static BlockParticleOption dust() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
    }

    /** GameTests: what it is doing. */
    boolean trembling() {
        return phase == Phase.TREMBLE;
    }

    boolean stranded() {
        return phase == Phase.STRANDED;
    }

    boolean up() {
        return phase == Phase.UP;
    }
}
