package com.cybersicilian.exile_wilderness.world.motif;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * One structure piece's blocks as they will stand in the world, for {@link Motif}s to read and rewrite. A piece's
 * processed block list holds world positions but template-facing states (the piece's mirror and rotation are applied
 * only as each block is set), so reads turn states to world facing and writes turn them back. A motif therefore
 * reasons in the world's own directions, and a replacement that does not rotate itself (a balcony's side flags, a
 * table's shape) still stands the right way: whatever a block's own {@code mirror} and {@code rotate} do, undoing the
 * rotation and then mirroring is exactly what the placement redoes.
 */
public final class PieceView {
    private final List<StructureBlockInfo> infos;
    private final Mirror mirror;
    private final Rotation rotation;
    private final Rotation undo;
    private final Long2IntOpenHashMap index;
    private final BlockState[] world;
    private final Long2ObjectOpenHashMap<BlockState> writes = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<CompoundTag> tags = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet judged = new LongOpenHashSet();

    PieceView(List<StructureBlockInfo> infos, Mirror mirror, Rotation rotation) {
        this.infos = infos;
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
            index.put(infos.get(i).pos().asLong(), i);
        }
        this.world = new BlockState[infos.size()];
    }

    /** The block that will stand at {@code pos}, in world facing; null outside the piece or in a structure void. */
    @Nullable
    public BlockState at(BlockPos pos) {
        int i = index.get(pos.asLong());
        if (i < 0) {
            return null;
        }
        BlockState state = world[i];
        if (state == null) {
            state = infos.get(i).state().mirror(mirror).rotate(rotation);
            world[i] = state;
        }
        return state;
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

    /** Whether a motif has already rewritten {@code pos}; motifs leave such blocks alone. */
    public boolean taken(BlockPos pos) {
        return writes.containsKey(pos.asLong());
    }

    /**
     * Whether a motif that judges blocks as a group (a floor) has already judged {@code pos} with its group, rewritten
     * or not, so a group is judged once however many of its blocks start the motif.
     */
    public boolean judged(BlockPos pos) {
        return judged.contains(pos.asLong());
    }

    /** Note {@code pos} as judged with its group; no block changes. */
    public void judge(BlockPos pos) {
        judged.add(pos.asLong());
    }

    /**
     * Stand {@code state} (in world facing) at {@code pos}; ignored where the piece places nothing, and for a null
     * state (a lookup that found no replacement), which would otherwise crash the piece's placement.
     */
    public void put(BlockPos pos, @Nullable BlockState state) {
        if (state != null && index.get(pos.asLong()) >= 0) {
            writes.put(pos.asLong(), state);
            tags.remove(pos.asLong()); // a block entity's data belongs to the block it was written with
        }
    }

    /**
     * Stand {@code state} with block-entity data {@code tag} (a flower box's flowers); as {@link #put(BlockPos,
     * BlockState)}, and a null tag sets none.
     */
    public void put(BlockPos pos, @Nullable BlockState state, @Nullable CompoundTag tag) {
        put(pos, state);
        if (state != null && tag != null && taken(pos)) {
            tags.put(pos.asLong(), tag);
        }
    }

    /** What a motif earlier in the order stood at {@code pos} (in world facing); null where none has. */
    @Nullable
    public BlockState written(BlockPos pos) {
        return writes.get(pos.asLong());
    }

    int size() {
        return infos.size();
    }

    StructureBlockInfo info(int i) {
        return infos.get(i);
    }

    /** The piece's blocks with every rewrite turned back to template facing; the same list when there are none. */
    List<StructureBlockInfo> result() {
        if (writes.isEmpty()) {
            return infos;
        }
        List<StructureBlockInfo> out = new ArrayList<>(infos);
        for (Long2ObjectMap.Entry<BlockState> e : writes.long2ObjectEntrySet()) {
            int i = index.get(e.getLongKey());
            BlockState template = e.getValue().rotate(undo).mirror(mirror);
            out.set(i, new StructureBlockInfo(infos.get(i).pos(), template, tags.get(e.getLongKey())));
        }
        return out;
    }

    /** {@code state} with the property called {@code name} set to {@code value}; unchanged if it has no such value. */
    public static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : set(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        Optional<T> parsed = property.getValue(value);
        return parsed.map(v -> state.setValue(property, v)).orElse(state);
    }
}
