package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss does to the standing ground (Ian, 2026-12-07: "certain bosses, like the Slag Regent, should be more
 * destructive"): its blows crater the floor, its fists breach walls, it wades through what is in its way and its heat
 * scorches what it passes. {@code docs/bosses/wreck-and-passives.md} holds the rule; this is its one mechanism.
 *
 * <p>Every change goes through here and is noted with the block that stood there first, so the ground can be
 * {@link #mend mended}: all of it when the fight ends without a kill (a wipe, a reset, a discard), so a second try meets the
 * same ground; only the arena's own built stone ({@link #BUILT}) when the boss falls, so a won fight leaves its scars on
 * the wild ground round it. Nothing broken drops anything.</p>
 *
 * <p>What it never touches, whatever the blow: air and fluids, blocks with a block entity (chests, machines, the boss's
 * own devices), blocks no tool breaks, {@link #PROOF}, and whatever the boss spares ({@link #spare}, its levers: the
 * Regent's flues). Mob griefing off, it breaks nothing at all. A blow's {@link Grade} says how hard a block it breaks,
 * and which of its arena's own blocks it may crack besides: those go even when they are {@link #PROOF} (the forge's
 * stone is wither-immune, and the Regent's slam cuts it all the same).</p>
 */
public final class BossWreck {
    /** Blocks no boss breaks or scorches: the vanilla immune lists, the Thrummother's comb, anything a pack adds. */
    public static final TagKey<Block> PROOF = TagKey.create(Registries.BLOCK, ExileFrontier.id("boss_proof"));
    /** An arena's built stone (the Forge's foundry stone and kin): mended even after a win, so the next fight has its floor. */
    public static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, ExileFrontier.id("arena_built"));
    /** Most blocks one blow or step may change, so a wide crater costs one tick a bounded amount. */
    static final int CAP = 96;
    /** Most blocks a blow shows a break burst for; the rest go with the blow's own dust. */
    private static final int BURSTS = 10;

    /**
     * How hard a blow is: it breaks a block no harder to mine than {@code hardness} (stone is 1.5, deepslate 3, iron
     * block 5, obsidian 50), and any block in {@code also} (its own arena's floor) besides.
     */
    public record Grade(float hardness, @Nullable TagKey<Block> also) {
        public static Grade of(float hardness) {
            return new Grade(hardness, null);
        }
    }

    private final Entity boss;
    private Predicate<BlockPos> spare = p -> false;
    /** Each changed cell, oldest first: what stood there first and what the boss left. */
    private final Map<BlockPos, Change> was = new LinkedHashMap<>();

    private record Change(BlockState first, BlockState left) {
    }

    public BossWreck(Entity boss) {
        this.boss = boss;
    }

    /** Cells the boss never changes: its levers and devices. */
    public BossWreck spare(Predicate<BlockPos> spare) {
        this.spare = spare;
        return this;
    }

    /** Whether the boss may change the ground at all: mob griefing on (and no mod refusing it). Asked once a blow. */
    public boolean griefs(ServerLevel level) {
        return EventHooks.canEntityGrief(level, boss);
    }

    /** Whether a blow of {@code grade} may break the block at {@code pos} (griefing aside: see {@link #griefs}). */
    public boolean breaks(ServerLevel level, BlockPos pos, Grade grade) {
        BlockState state = level.getBlockState(pos);
        if (!standing(level, pos, state)) return false;
        // Its own arena's floor, named by the grade, goes whatever else protects it: the forge's stone is on the
        // wither- and dragon-immune lists (so on PROOF) and the Regent's slam still cuts it.
        if (grade.also() != null && state.is(grade.also())) return true;
        return !state.is(PROOF) && state.getDestroySpeed(level, pos) <= grade.hardness();
    }

    private boolean changeable(ServerLevel level, BlockPos pos, BlockState state) {
        return standing(level, pos, state) && !state.is(PROOF);
    }

    /** A block a boss could change at all: not air, a fluid, a block entity, unbreakable, or one of its levers. */
    private boolean standing(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && state.getDestroySpeed(level, pos) >= 0.0F && !spare.test(pos);
    }

    /** Breaks the block at {@code pos} if a blow of {@code grade} may: to air, no drops. True if it went. */
    public boolean smash(ServerLevel level, BlockPos pos, Grade grade) {
        return griefs(level) && breaks(level, pos, grade) && set(level, pos, Blocks.AIR.defaultBlockState(), true);
    }

    /**
     * Turns the block at {@code pos} into {@code to} (heat scorching grass to dirt, ice to water), noted like a break.
     * Any changeable block may be altered: the caller decides what turns into what. Griefing is the caller's to ask
     * ({@link #griefs}), once for a sweep of cells. True if it changed.
     */
    public boolean alter(ServerLevel level, BlockPos pos, BlockState to) {
        BlockState state = level.getBlockState(pos);
        return state != to && changeable(level, pos, state) && set(level, pos, to, false);
    }

    /**
     * Lays {@code to} in the open cell at {@code pos} (the Matriarch's shed clusters, #2717), noted like a break so a
     * mend takes it away again. Only into air, never where the boss spares. Griefing is the caller's to ask. True if laid.
     */
    public boolean lay(ServerLevel level, BlockPos pos, BlockState to) {
        return level.getBlockState(pos).isAir() && !spare.test(pos) && set(level, pos, to, false);
    }

    private boolean set(ServerLevel level, BlockPos pos, BlockState to, boolean burst) {
        BlockPos at = pos.immutable();
        BlockState from = level.getBlockState(at);
        if (burst) level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, at, Block.getId(from));
        Change before = was.get(at); // a cell changed twice still mends to what stood there first
        was.put(at, new Change(before != null ? before.first() : from, to));
        level.setBlock(at, to, Block.UPDATE_ALL);
        return true;
    }

    /**
     * A bowl dug into the floor round {@code centre} (the block the blow struck, on the floor's top): {@code depth}
     * deep at the middle and shallowing to nothing at {@code radius}, broken where the grade allows. The cells left open
     * on the bowl's floor are returned, so the boss can lay what its blow leaves there (the Regent's slag).
     */
    public List<BlockPos> crater(ServerLevel level, Vec3 centre, double radius, int depth, Grade grade) {
        List<BlockPos> floor = new ArrayList<>();
        if (!griefs(level)) return floor;
        BlockPos mid = BlockPos.containing(centre.x, centre.y - 0.5, centre.z);
        int r = Mth.ceil(radius);
        int changed = 0, shown = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / radius;
                if (d > 1.0) continue;
                int deep = (int) Math.round(depth * (1.0 - d * d));
                if (deep <= 0) continue;
                BlockPos top = surface(level, mid.offset(dx, 0, dz));
                if (top == null) continue;
                BlockPos open = null;
                for (int dy = 0; dy < deep && changed < CAP; dy++) {
                    BlockPos p = top.below(dy);
                    if (!breaks(level, p, grade)) break;
                    set(level, p, Blocks.AIR.defaultBlockState(), shown++ < BURSTS);
                    changed++;
                    open = p;
                }
                if (open != null) floor.add(open.immutable());
            }
        }
        return floor;
    }

    /** The highest solid block of the column at {@code pos}, from two above it to two below; null if there is none. */
    private static @Nullable BlockPos surface(ServerLevel level, BlockPos pos) {
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos p = pos.above(dy);
            if (!level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) return p;
        }
        return null;
    }

    /** Breaks everything in {@code box} a blow of {@code grade} may (a fist through a wall, a body wading through). */
    public int clear(ServerLevel level, AABB box, Grade grade) {
        if (!griefs(level)) return 0;
        int changed = 0, shown = 0;
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX - 1.0E-6), Mth.floor(box.maxY - 1.0E-6), Mth.floor(box.maxZ - 1.0E-6))) {
            if (changed >= CAP) break;
            if (!breaks(level, p, grade)) continue;
            set(level, p, Blocks.AIR.defaultBlockState(), shown++ < BURSTS);
            changed++;
        }
        return changed;
    }

    /** How many cells it has changed and not mended. */
    public int size() {
        return was.size();
    }

    /** Whether it changed the cell at {@code pos} and has not mended it. */
    public boolean changed(BlockPos pos) {
        return was.containsKey(pos);
    }

    /**
     * Mends what it changed, oldest first, in loaded chunks (the rest is forgotten): everything when {@code all}, or
     * only the arena's {@link #BUILT built stone} (a won fight). A cell is put back only while it still holds air, a
     * fluid, something replaceable or what the boss left there, so a block a player set in a crater is not swept away.
     */
    public void mend(ServerLevel level, boolean all) {
        for (Map.Entry<BlockPos, Change> e : was.entrySet()) {
            BlockPos p = e.getKey();
            Change c = e.getValue();
            if (!level.isLoaded(p) || (!all && !c.first().is(BUILT))) continue;
            BlockState now = level.getBlockState(p);
            if (now.isAir() || now.canBeReplaced() || !now.getFluidState().isEmpty() || now == c.left()) {
                level.setBlock(p, c.first(), Block.UPDATE_ALL);
            }
        }
        was.clear();
    }

    public void save(CompoundTag tag, String key) {
        Map<BlockState, Integer> index = new LinkedHashMap<>();
        ListTag palette = new ListTag();
        long[] cells = new long[was.size()];
        int[] firsts = new int[was.size()], lefts = new int[was.size()];
        int i = 0;
        for (Map.Entry<BlockPos, Change> e : was.entrySet()) {
            cells[i] = e.getKey().asLong();
            firsts[i] = indexOf(index, palette, e.getValue().first());
            lefts[i++] = indexOf(index, palette, e.getValue().left());
        }
        CompoundTag out = new CompoundTag();
        out.put("Palette", palette);
        out.putLongArray("Cells", cells);
        out.putIntArray("First", firsts);
        out.putIntArray("Left", lefts);
        tag.put(key, out);
    }

    private static int indexOf(Map<BlockState, Integer> index, ListTag palette, BlockState state) {
        return index.computeIfAbsent(state, s -> {
            palette.add(NbtUtils.writeBlockState(s));
            return palette.size() - 1;
        });
    }

    public void load(CompoundTag tag, String key, HolderGetter<Block> blocks) {
        was.clear();
        if (!tag.contains(key, Tag.TAG_COMPOUND)) return;
        CompoundTag in = tag.getCompound(key);
        List<BlockState> palette = new ArrayList<>();
        for (Tag t : in.getList("Palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        long[] cells = in.getLongArray("Cells");
        int[] firsts = in.getIntArray("First"), lefts = in.getIntArray("Left");
        int n = Math.min(cells.length, Math.min(firsts.length, lefts.length));
        for (int i = 0; i < n; i++) {
            if (firsts[i] < 0 || firsts[i] >= palette.size() || lefts[i] < 0 || lefts[i] >= palette.size()) continue;
            was.put(BlockPos.of(cells[i]), new Change(palette.get(firsts[i]), palette.get(lefts[i])));
        }
    }
}
