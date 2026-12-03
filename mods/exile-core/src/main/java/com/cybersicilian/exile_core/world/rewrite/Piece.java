package com.cybersicilian.exile_core.world.rewrite;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * One structure piece's processed blocks, for the rewrite. Positions are where the blocks land in the world, but a
 * processed block's state is still in the template's frame: placement mirrors and rotates it afterwards. So every
 * question here is asked in the world frame ({@link #world}), and a new state is handed back in the template frame
 * ({@link #set}), which placement turns into exactly the world state asked for, whether or not the block rotates.
 */
final class Piece {
    private final List<StructureBlockInfo> infos;
    private final Mirror mirror;
    private final Rotation rotation;
    private final Rotation back;
    private final Long2IntOpenHashMap at;
    private final BlockState[] state;
    private final BlockState[] world;
    private final BitSet changed = new BitSet();
    private final BitSet done = new BitSet();
    private final BitSet keep = new BitSet();

    Piece(List<StructureBlockInfo> infos, Mirror mirror, Rotation rotation) {
        this.infos = infos;
        this.mirror = mirror;
        this.rotation = rotation;
        this.back = switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
        this.at = new Long2IntOpenHashMap(infos.size() * 2);
        this.at.defaultReturnValue(-1);
        this.state = new BlockState[infos.size()];
        this.world = new BlockState[infos.size()];
        for (int i = 0; i < infos.size(); i++) {
            at.put(infos.get(i).pos().asLong(), i);
            state[i] = infos.get(i).state();
        }
    }

    int size() {
        return state.length;
    }

    BlockPos pos(int i) {
        return infos.get(i).pos();
    }

    /** The block at index {@code i} as it will stand in the world. */
    BlockState world(int i) {
        BlockState w = world[i];
        if (w == null) world[i] = w = state[i].mirror(mirror).rotate(rotation);
        return w;
    }

    boolean done(int i) {
        return done.get(i);
    }

    /**
     * Sets index {@code i} to the world state {@code to}. The old block's entity data goes with it, unless
     * {@code keepData} and the new block has an entity of its own: a cut mod's chest swapped for a chest keeps its
     * loot.
     */
    void set(int i, BlockState to, boolean keepData) {
        state[i] = to.rotate(back).mirror(mirror);
        world[i] = to;
        changed.set(i);
        keep.set(i, keepData);
    }

    /** Sets {@code i} and keeps later rules off it. */
    void claim(int i, BlockState to) {
        set(i, to, false);
        done.set(i);
    }

    /**
     * What the blocks around {@code centre} (a cube {@code radius} out) are made of, most common first: each block's
     * id is read by {@code name}, which gives null for blocks that say nothing.
     */
    List<String> around(BlockPos centre, int radius, Function<ResourceLocation, String> name) {
        Map<String, Integer> count = new HashMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int i = at.get(p.setWithOffset(centre, dx, dy, dz).asLong());
                    if (i < 0 || state[i].isAir()) continue;
                    String n = name.apply(BuiltInRegistries.BLOCK.getKey(state[i].getBlock()));
                    if (n != null) count.merge(n, 1, Integer::sum);
                }
            }
        }
        List<String> out = new ArrayList<>(count.keySet());
        out.sort((a, b) -> count.get(b) - count.get(a));
        return out;
    }

    /** Whether any block within {@code radius} of {@code centre} matches. */
    boolean near(BlockPos centre, int radius, BlockMatch match) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int i = at.get(p.setWithOffset(centre, dx, dy, dz).asLong());
                    if (i >= 0 && match.test(state[i])) return true;
                }
            }
        }
        return false;
    }

    /** The piece's blocks with the rewrites in; the same list when nothing changed. */
    List<StructureBlockInfo> result() {
        if (changed.isEmpty()) return infos;
        List<StructureBlockInfo> out = new ArrayList<>(infos);
        for (int i = changed.nextSetBit(0); i >= 0; i = changed.nextSetBit(i + 1)) {
            StructureBlockInfo old = infos.get(i);
            boolean same = state[i].getBlock() == old.state().getBlock();
            CompoundTag nbt = same || keep.get(i) && state[i].getBlock() instanceof EntityBlock ? old.nbt() : null;
            out.set(i, new StructureBlockInfo(old.pos(), state[i], nbt));
        }
        return out;
    }
}
