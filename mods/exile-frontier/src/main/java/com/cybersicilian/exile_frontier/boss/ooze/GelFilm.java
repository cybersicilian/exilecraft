package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Regent's puddles of gel film (docs/bosses/02-ooze-regent.md § Attacks): a 3 x 3 where a Spit or Spray glob
 * splats or the Sky Slam's bulb lands, a 6 x 6 under each Double Settle. Each lies {@link #LIES} ticks and dries on its
 * own. <b>The film never covers more than {@link #CAP} of the arena</b>: a puddle that would push it past that dries the
 * oldest film first, so a group always has clear floor to fight on (at a 14-block rim, 246 of its 615 blocks at most).
 * Laid through {@link FightBlocks.Laid}, so it is all taken up on a win, a reset or a discard, and kept across a reload.
 */
final class GelFilm {
    /** How long a puddle lies, in ticks; in Dissonant phase three, once the nucleus wakes (#2650). */
    static final int LIES = 300, LIES_WOKE = 600;
    /** The most of the arena's floor the film may cover. */
    static final double CAP = 0.4;
    /** How far up and down from where it splats a puddle looks for the floor. */
    private static final int REACH_UP = 1, REACH_DOWN = 3;

    private final OozeRegentEntity regent;
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(OozeRegistry.GEL_FILM.get())) level.removeBlock(pos, false);
    });

    GelFilm(OozeRegentEntity regent) {
        this.regent = regent;
    }

    /** Film blocks the arena may hold at once ({@link #CAP} of the disc inside its rim). */
    int cap() {
        return (int) (Math.PI * regent.rim() * regent.rim() * CAP);
    }

    int size() {
        return laid.size();
    }

    /**
     * Lays a {@code width} x {@code width} puddle centred on {@code at}, on whatever floor is there (a column with no
     * floor near, or water, gets none), drying the oldest film first if this one would pass the cap. Returns how many
     * blocks it laid.
     */
    int puddle(ServerLevel level, Vec3 at, int width) {
        int lo = -(width / 2), hi = lo + width - 1;
        int cx = (int) Math.floor(at.x), cz = (int) Math.floor(at.z), y = (int) Math.floor(at.y + 0.1);
        BlockState film = OozeRegistry.GEL_FILM.get().defaultBlockState();
        java.util.List<BlockPos> spots = new java.util.ArrayList<>();
        for (int dx = lo; dx <= hi; dx++) {
            for (int dz = lo; dz <= hi; dz++) {
                BlockPos spot = floor(level, new BlockPos(cx + dx, y, cz + dz), film);
                if (spot != null) spots.add(spot);
            }
        }
        int over = laid.size() + spots.size() - cap();
        if (over > 0) laid.undoOldest(level, over);
        long until = level.getGameTime() + (regent.phase() >= 3 ? LIES_WOKE : LIES);
        for (BlockPos p : spots) {
            if (!level.getBlockState(p).is(film.getBlock())) level.setBlock(p, film, Block.UPDATE_ALL);
            laid.lay(p, until);
        }
        if (!spots.isEmpty()) {
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), at.x, at.y + 0.2, at.z, 6 + 2 * spots.size(),
                    width * 0.35, 0.1, width * 0.35, 0.05);
        }
        return spots.size();
    }

    /** The open block on the floor nearest {@code from} in its column (film already there counts), or null. */
    private static BlockPos floor(ServerLevel level, BlockPos from, BlockState film) {
        for (int dy = REACH_UP; dy >= -REACH_DOWN; dy--) {
            BlockPos p = from.offset(0, dy, 0);
            BlockState here = level.getBlockState(p);
            boolean open = here.is(film.getBlock()) || here.canBeReplaced() && level.getFluidState(p).isEmpty();
            if (!open) continue;
            BlockPos below = p.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && film.canSurvive(level, p)) return p;
        }
        return null;
    }

    /** The film it has laid, oldest first (read only). */
    java.util.Set<BlockPos> positions() {
        return laid.positions();
    }

    /** Whether {@code pos} is film the fight laid. */
    boolean holds(BlockPos pos) {
        return laid.has(pos);
    }

    void tick(ServerLevel level) {
        laid.tick(level);
    }

    /** Takes every puddle up (a win, a reset, a discard). */
    void clear(ServerLevel level) {
        laid.undoAll(level);
    }

    void save(CompoundTag tag) {
        laid.save(tag, "Film");
    }

    void load(CompoundTag tag) {
        laid.load(tag, "Film");
    }
}
