package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the Drink does to the island (docs/bosses/02-ooze-regent.md § The memorable moment, #2650), every change a
 * {@link FightBlocks} box, so it is all put back on a win, a reset or a discard, and after a reload:
 * <ul>
 *   <li><b>The pit.</b> As it goes down the pool drains a layer every {@link #DRAIN_EVERY} ticks, top first: its
 *   {@link #POOL_DEEP}-deep basin under the arena's centre ({@link #POOL_HALF} out each way, a little wider than
 *   Tinkers' 7 x 7 pools) loses its slime, layer by layer, and then its floor is gel film. Only the pool's fluid goes:
 *   the island's blocks round it stay. A Regent raised from an egg, with no pool, drains nothing.</li>
 *   <li><b>The crater.</b> Where it bursts up it leaves a {@link #CRATER_WIDE} x {@link #CRATER_WIDE} x
 *   {@link #CRATER_DEEP} crater, plain blocks only: nothing with a block entity (a chest, a furnace) and nothing
 *   unbreakable is taken.</li>
 * </ul>
 */
final class OozeTerrain {
    static final int POOL_DEEP = 3, POOL_HALF = 4, DRAIN_EVERY = 20, CRATER_WIDE = 5, CRATER_DEEP = 3;

    private final OozeRegentEntity regent;
    /** The pool's layers, top first; null until the Drink starts. */
    private final FightBlocks[] pool = new FightBlocks[POOL_DEEP];
    private @Nullable FightBlocks crater;

    OozeTerrain(OozeRegentEntity regent) {
        this.regent = regent;
    }

    /** The pool's layer {@code layer} (0 the top), noted as it stands now and drained of its slime. */
    void drain(ServerLevel level, int layer) {
        if (layer < 0 || layer >= POOL_DEEP) return;
        BlockPos c = BlockPos.containing(regent.centre());
        int y = c.getY() - 1 - layer;
        FightBlocks box = new FightBlocks(new BoundingBox(c.getX() - POOL_HALF, y, c.getZ() - POOL_HALF,
                c.getX() + POOL_HALF, y, c.getZ() + POOL_HALF));
        if (pool[layer] != null) pool[layer].restore(level); // drained again before it was put back: start from whole
        box.take(level);
        pool[layer] = box;
        int drained = 0;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(c.getX() - POOL_HALF, y, c.getZ() - POOL_HALF,
                c.getX() + POOL_HALF, y, c.getZ() + POOL_HALF)) {
            if (level.getFluidState(p).isEmpty()) continue;
            level.setBlock(p, air, Block.UPDATE_CLIENTS);
            drained++;
            if (drained % 6 == 0) {
                level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), p.getX() + 0.5, y + 0.6, p.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.02);
            }
        }
        if (drained > 0) OozeRig.sound(level, regent.centre(), "drink", 2.0F, 0.4F + 0.15F * layer);
        if (layer == POOL_DEEP - 1) floor(level);
    }

    /** The drained basin's floor becomes gel film, inside the pool's own boxes (so it goes back to slime with them). */
    private void floor(ServerLevel level) {
        BlockState film = OozeRegistry.GEL_FILM.get().defaultBlockState();
        for (FightBlocks box : pool) {
            if (box == null) continue;
            BoundingBox b = box.box();
            for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
                if (level.getBlockState(p).isAir() && film.canSurvive(level, p) && inPit(p)) {
                    level.setBlock(p, film, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The crater the eruption leaves, under {@code at}: taken away a block at a time where nothing would be lost. */
    void crater(ServerLevel level, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        int half = CRATER_WIDE / 2;
        if (crater != null) crater.restore(level);
        crater = new FightBlocks(new BoundingBox(c.getX() - half, c.getY() - CRATER_DEEP, c.getZ() - half,
                c.getX() + half, c.getY() - 1, c.getZ() + half));
        crater.take(level);
        BoundingBox b = crater.box();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || level.getBlockEntity(p) != null || s.getDestroySpeed(level, p) < 0.0F) continue;
            level.setBlock(p, air, Block.UPDATE_CLIENTS);
        }
        level.sendParticles(OozeRig.fx(OozeRig.P_CLOD), at.x, at.y - 1.0, at.z, 30, 1.5, 0.8, 1.5, 0.15);
    }

    /** Whether {@code pos} lies in the pit or the crater: the fight's own holes (the Seep leaves them alone). */
    boolean dug(BlockPos pos) {
        if (crater != null && crater.box().isInside(pos)) return true;
        return inPit(pos);
    }

    private boolean inPit(BlockPos pos) {
        for (FightBlocks box : pool) if (box != null && box.box().isInside(pos)) return true;
        return false;
    }

    /** Each film block on the drained pit's floor (the Pulse rings through them too). */
    void pitFilm(ServerLevel level, java.util.function.Consumer<BlockPos> each) {
        for (FightBlocks box : pool) {
            if (box == null) continue;
            BoundingBox b = box.box();
            for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
                if (level.getBlockState(p).is(OozeRegistry.GEL_FILM.get())) each.accept(p.immutable());
            }
        }
    }

    /** Whether the Drink has changed the island (its pit or crater still stand). */
    boolean changed() {
        if (crater != null) return true;
        for (FightBlocks box : pool) if (box != null) return true;
        return false;
    }

    /** Puts the pool and the ground back as they were (a win, a reset, a discard) and forgets them. */
    void restore(ServerLevel level) {
        if (crater != null) crater.restore(level); // the last taken first: a crater cut into the pit gives back the pit
        crater = null;
        for (int i = POOL_DEEP - 1; i >= 0; i--) { // the bottom first, so the slime settles as it stood
            if (pool[i] != null) pool[i].restore(level);
            pool[i] = null;
        }
    }

    void save(CompoundTag tag) {
        CompoundTag out = new CompoundTag();
        for (int i = 0; i < POOL_DEEP; i++) if (pool[i] != null) out.put("Pool" + i, boxTag(pool[i]));
        if (crater != null) out.put("Crater", boxTag(crater));
        tag.put("Terrain", out);
    }

    /** Reads what {@link #save} wrote: a reloaded fight still owes the island its pool and ground. */
    void load(CompoundTag tag) {
        CompoundTag in = tag.getCompound("Terrain");
        for (int i = 0; i < POOL_DEEP; i++) pool[i] = in.contains("Pool" + i) ? readBox(in.getCompound("Pool" + i)) : null;
        crater = in.contains("Crater") ? readBox(in.getCompound("Crater")) : null;
    }

    private static CompoundTag boxTag(FightBlocks box) {
        CompoundTag t = box.save();
        BoundingBox b = box.box();
        t.putIntArray("Box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
        return t;
    }

    private static @Nullable FightBlocks readBox(CompoundTag t) {
        int[] b = t.getIntArray("Box");
        if (b.length != 6) return null;
        FightBlocks box = new FightBlocks(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
        box.load(t, BuiltInRegistries.BLOCK.asLookup());
        return box.taken() ? box : null;
    }
}
