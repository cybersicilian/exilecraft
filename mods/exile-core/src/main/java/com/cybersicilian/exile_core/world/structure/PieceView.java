package com.cybersicilian.exile_core.world.structure;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * One structure piece's blocks as they will stand in the world, read and rewritten by every {@link PieceStage} in turn
 * (Exile Core's structure rewrites, then Exile Wilderness's decor motifs; #1869). A piece's processed block list holds
 * world positions but template-facing states (the piece's mirror and rotation are applied only as each block is set),
 * so reads turn states to world facing and writes turn them back. A stage therefore reasons in the world's own
 * directions, and a replacement that does not rotate itself (a balcony's side flags, a table's shape) still stands the
 * right way: whatever a block's own {@code mirror} and {@code rotate} do, undoing the rotation and then mirroring is
 * exactly what the placement redoes.
 *
 * <p>Each stage works on the piece as the stages before it left it. Two reads serve the two kinds of stage:
 * {@link #at} is the block as this stage found it (a motif judges the building, not its own half-done work), and
 * {@link #world(int)} / {@link #worldAt} include what this stage has already written (a rule after a swap sees the
 * swap). {@link #settle} folds a stage's writes into the piece; {@link #discard} drops them (a stage that failed).
 */
public final class PieceView {
    /** How a rewritten block's entity data is carried into the piece. */
    private enum Data { KEEP_IF_SAME, KEEP_FOR_ENTITY, GIVEN }

    /** A block written this stage, in world facing, with how its entity data is settled. */
    private record Write(BlockState world, Data data, @Nullable CompoundTag tag) {
        @Nullable
        CompoundTag nbt(StructureBlockInfo old, BlockState template) {
            boolean same = template.getBlock() == old.state().getBlock();
            return switch (data) {
                case GIVEN -> tag;
                case KEEP_IF_SAME -> same ? old.nbt() : null;
                case KEEP_FOR_ENTITY -> same || template.getBlock() instanceof EntityBlock ? old.nbt() : null;
            };
        }
    }

    private final Mirror mirror;
    private final Rotation rotation;
    private final Rotation undo;
    private final Long2IntOpenHashMap index;
    private final int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
    /** The piece as the stages so far left it, template facing. */
    private List<StructureBlockInfo> base;
    /** {@link #base}'s states in world facing, filled on first read. */
    private BlockState[] world;
    private final Int2ObjectOpenHashMap<Write> writes = new Int2ObjectOpenHashMap<>();
    private final BitSet claimed = new BitSet();
    /** Blocks put where the piece had none (structure void inside its box), world facing, this stage. */
    private final Map<BlockPos, BlockState> added = new LinkedHashMap<>();
    private final LongOpenHashSet judged = new LongOpenHashSet();

    PieceView(List<StructureBlockInfo> infos, Mirror mirror, Rotation rotation) {
        this.base = infos;
        this.mirror = mirror;
        this.rotation = rotation;
        this.undo = switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
        this.index = new Long2IntOpenHashMap(infos.size() * 2);
        this.index.defaultReturnValue(-1);
        for (int i = 0; i < infos.size(); i++) {
            enter(infos.get(i).pos(), i);
        }
        this.world = new BlockState[infos.size()];
    }

    // ---- The piece's blocks, by index ----

    public int size() {
        return base.size();
    }

    /** The block at index {@code i} as this stage found it: template-facing state, position and entity data. */
    public StructureBlockInfo info(int i) {
        return base.get(i);
    }

    public BlockPos pos(int i) {
        return base.get(i).pos();
    }

    /** The index of the block the piece places at {@code pos}, or -1 (structure void or outside the piece). */
    public int index(BlockPos pos) {
        return index.get(pos.asLong());
    }

    /** Whether {@code pos} lies inside the box the piece's blocks span. */
    public boolean inside(BlockPos pos) {
        return pos.getX() >= box[0] && pos.getY() >= box[1] && pos.getZ() >= box[2]
                && pos.getX() <= box[3] && pos.getY() <= box[4] && pos.getZ() <= box[5];
    }

    /** The block at index {@code i} as it will stand in the world, with this stage's writes in. */
    public BlockState world(int i) {
        Write w = writes.get(i);
        return w != null ? w.world() : found(i);
    }

    /** Whether this stage has claimed index {@code i}: later work in the stage leaves it alone. */
    public boolean done(int i) {
        return claimed.get(i);
    }

    // ---- Reads by position ----

    /** The block that stands at {@code pos} as this stage found it, world facing; null outside the piece or in a void. */
    @Nullable
    public BlockState at(BlockPos pos) {
        int i = index(pos);
        return i < 0 ? null : found(i);
    }

    /** The world state at {@code pos} with this stage's writes in: the piece's block, one added, or null for void. */
    @Nullable
    public BlockState worldAt(BlockPos pos) {
        int i = index(pos);
        return i >= 0 ? world(i) : added.get(pos);
    }

    /** Air the piece itself places (not merely space outside it). */
    public boolean isAir(BlockPos pos) {
        BlockState state = at(pos);
        return state != null && state.isAir();
    }

    /** Something the piece places there, not air. */
    public boolean isSet(BlockPos pos) {
        BlockState state = at(pos);
        return state != null && !state.isAir();
    }

    /** A full-cube block (a wall, a floor): its collision shape fills the block. */
    public boolean isSolid(BlockPos pos) {
        BlockState state = at(pos);
        if (state == null || state.isAir()) {
            return false;
        }
        try {
            return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } catch (RuntimeException e) {
            return false; // a modded shape that needs a real level: not a wall we can vouch for
        }
    }

    /** Whether this stage has already claimed {@code pos}; work that claims leaves such blocks alone. */
    public boolean taken(BlockPos pos) {
        int i = index(pos);
        return i >= 0 && claimed.get(i);
    }

    /** What this stage stood at {@code pos} (world facing); null where it has written nothing. */
    @Nullable
    public BlockState written(BlockPos pos) {
        int i = index(pos);
        Write w = i < 0 ? null : writes.get(i);
        return w == null ? null : w.world();
    }

    /**
     * Whether work that judges blocks as a group (a floor) has already judged {@code pos} with its group, rewritten or
     * not, so a group is judged once however many of its blocks start it.
     */
    public boolean judged(BlockPos pos) {
        return judged.contains(pos.asLong());
    }

    /** Note {@code pos} as judged with its group; no block changes. */
    public void judge(BlockPos pos) {
        judged.add(pos.asLong());
    }

    /**
     * What the blocks around {@code centre} (a cube {@code radius} out) are made of, most common first: each block's
     * id is read by {@code name}, which gives null for blocks that say nothing.
     */
    public List<String> around(BlockPos centre, int radius, Function<ResourceLocation, String> name) {
        Map<String, Integer> count = new HashMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int i = index(p.setWithOffset(centre, dx, dy, dz));
                    if (i < 0 || world(i).isAir()) continue;
                    String n = name.apply(BuiltInRegistries.BLOCK.getKey(world(i).getBlock()));
                    if (n != null) count.merge(n, 1, Integer::sum);
                }
            }
        }
        List<String> out = new ArrayList<>(count.keySet());
        out.sort((a, b) -> count.get(b) - count.get(a));
        return out;
    }

    /** Whether any block within {@code radius} of {@code centre} matches. */
    public boolean near(BlockPos centre, int radius, Predicate<BlockState> match) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int i = index(p.setWithOffset(centre, dx, dy, dz));
                    if (i >= 0 && match.test(world(i))) return true;
                }
            }
        }
        return false;
    }

    // ---- Writes, in world facing ----

    /**
     * Stand {@code state} at {@code pos} and claim it; ignored where the piece places nothing, and for a null state (a
     * lookup that found no replacement), which would otherwise crash the piece's placement. The block keeps no entity
     * data.
     */
    public void put(BlockPos pos, @Nullable BlockState state) {
        put(pos, state, null);
    }

    /** As {@link #put(BlockPos, BlockState)}, with block-entity data {@code tag} (a flower box's flowers); null sets none. */
    public void put(BlockPos pos, @Nullable BlockState state, @Nullable CompoundTag tag) {
        int i = index(pos);
        if (state != null && i >= 0) {
            writes.put(i, new Write(state, Data.GIVEN, tag));
            claimed.set(i);
        }
    }

    /** Stand {@code state} at {@code pos} and claim it: over the piece's block, or added into a void cell. */
    public void fill(BlockPos pos, BlockState state) {
        int i = index(pos);
        if (i >= 0) claim(i, state);
        else added.put(pos.immutable(), state);
    }

    /**
     * Sets index {@code i} to {@code state}, unclaimed. The old block's entity data goes with it, unless the block is
     * the same, or {@code keepData} and the new block has an entity of its own: a cut mod's chest swapped for a chest
     * keeps its loot.
     */
    public void set(int i, BlockState state, boolean keepData) {
        writes.put(i, new Write(state, keepData ? Data.KEEP_FOR_ENTITY : Data.KEEP_IF_SAME, null));
    }

    /**
     * Sets index {@code i} to {@code state} with block-entity data {@code tag}, unclaimed: a later rule that replaces
     * the block drops the data with it (a fixture's mark on a station the rules rebuild).
     */
    public void setData(int i, BlockState state, @Nullable CompoundTag tag) {
        writes.put(i, new Write(state, Data.GIVEN, tag));
    }

    /** Sets {@code i} (keeping entity data only for the same block) and claims it. */
    public void claim(int i, BlockState state) {
        set(i, state, false);
        claimed.set(i);
    }

    // ---- Stages ----

    /**
     * Folds this stage's writes into the piece and opens the next stage; the piece's blocks in template facing, the
     * same list when the stage changed nothing.
     */
    List<StructureBlockInfo> settle() {
        if (writes.isEmpty() && added.isEmpty()) {
            discard();
            return base;
        }
        List<StructureBlockInfo> out = new ArrayList<>(base.size() + added.size());
        out.addAll(base);
        for (Int2ObjectMap.Entry<Write> e : writes.int2ObjectEntrySet()) {
            StructureBlockInfo old = base.get(e.getIntKey());
            BlockState template = e.getValue().world().rotate(undo).mirror(mirror);
            out.set(e.getIntKey(), new StructureBlockInfo(old.pos(), template, e.getValue().nbt(old, template)));
        }
        added.forEach((pos, w) -> out.add(new StructureBlockInfo(pos, w.rotate(undo).mirror(mirror), null)));
        BlockState[] grown = Arrays.copyOf(world, out.size());
        for (int i : writes.keySet()) {
            grown[i] = null; // read again from the template state, as the next stage's own list would be
        }
        for (int i = base.size(); i < out.size(); i++) {
            enter(out.get(i).pos(), i);
        }
        base = out;
        world = grown;
        discard();
        return out;
    }

    /** Drops this stage's writes, claims and judgements (a stage that failed); the piece stays as the stages before left it. */
    public void discard() {
        writes.clear();
        claimed.clear();
        added.clear();
        judged.clear();
    }

    private BlockState found(int i) {
        BlockState state = world[i];
        if (state == null) {
            state = base.get(i).state().mirror(mirror).rotate(rotation);
            world[i] = state;
        }
        return state;
    }

    private void enter(BlockPos p, int i) {
        index.put(p.asLong(), i);
        box[0] = Math.min(box[0], p.getX()); box[1] = Math.min(box[1], p.getY()); box[2] = Math.min(box[2], p.getZ());
        box[3] = Math.max(box[3], p.getX()); box[4] = Math.max(box[4], p.getY()); box[5] = Math.max(box[5], p.getZ());
    }

    // ---- State helpers ----

    /** {@code state} with the property called {@code name} set to {@code value}; unchanged if it has no such value. */
    public static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : set(state, property, value);
    }

    /** {@code state} with {@code property} set to the value named {@code value}; unchanged if it has no such value. */
    public static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        Optional<T> parsed = property.getValue(value);
        return parsed.map(v -> state.setValue(property, v)).orElse(state);
    }
}
