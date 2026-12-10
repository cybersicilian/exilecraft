package com.cybersicilian.exile_frontier.boss.dreadlich;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Sepulchre's nine graves (docs/bosses/28-dread-lich.md § Summon and arena), three by three round the court's
 * middle, eight blocks apart. A grave is a pit two deep in the floor; its <b>lid</b> is whatever full block lies over
 * the pit's mouth, so a lid shut by hand, by a piston or by any contraption is a closed lid (the plan's "creativity is
 * allowed"). This is the group's lever: in phase one he is ×0.5 while any lid is open, a dissolve re-forms him at the
 * grave it settles on, and a shut lid there leaves him Unmade.
 *
 * <p>Slice 1 (#3106) digs the pits where he is called and fills them back as they were when he falls or the fight
 * resets; the Sepulchre's own lids replace the digging when the structure lands. Lids he opens (the Roll Call, a
 * reset) are broken out of the mouth with their block dropped.
 */
final class GraveSet {
    static final int COUNT = 9;
    /** Blocks between graves, centre to centre. */
    static final int SPACING = 8;
    /** How deep a pit is. */
    static final int DEPTH = 2;

    private final List<BlockPos> mouths = new ArrayList<>(COUNT);
    /** What each pit held before it was dug, top to bottom, to fill it back. */
    private final List<BlockState> dug = new ArrayList<>(COUNT * DEPTH);
    private final boolean[] open = new boolean[COUNT];
    private boolean placed;

    boolean placed() {
        return placed;
    }

    /** Digs the nine pits round {@code centre} (its floor block's top), keeping what was there. */
    void dig(ServerLevel level, BlockPos centre) {
        if (placed) return;
        mouths.clear();
        dug.clear();
        for (int gx = -1; gx <= 1; gx++) {
            for (int gz = -1; gz <= 1; gz++) {
                BlockPos mouth = centre.offset(gx * SPACING, -1, gz * SPACING);
                mouths.add(mouth);
                for (int d = 0; d < DEPTH; d++) {
                    BlockPos at = mouth.below(d);
                    BlockState was = level.getBlockState(at);
                    dug.add(was);
                    if (was.getDestroySpeed(level, at) >= 0.0F) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        placed = true;
        read(level, i -> {});
    }

    /** Fills every pit back as it was (he fell, or the court emptied). */
    void fill(ServerLevel level) {
        if (!placed) return;
        for (int i = 0; i < mouths.size(); i++) {
            for (int d = 0; d < DEPTH; d++) {
                BlockState was = dug.get(i * DEPTH + d);
                if (!was.isAir()) level.setBlock(mouths.get(i).below(d), was, 3);
            }
        }
        placed = false;
    }

    /** Reads every lid; {@code shut} hears each grave that went from open to shut since the last read. */
    void read(ServerLevel level, IntConsumer shut) {
        for (int i = 0; i < mouths.size(); i++) {
            BlockPos mouth = mouths.get(i);
            boolean nowOpen = !level.getBlockState(mouth).isCollisionShapeFullBlock(level, mouth);
            if (open[i] && !nowOpen) shut.accept(i);
            open[i] = nowOpen;
        }
    }

    boolean open(int grave) {
        return grave >= 0 && grave < mouths.size() && open[grave];
    }

    boolean anyOpen() {
        for (int i = 0; i < mouths.size(); i++) if (open[i]) return true;
        return false;
    }

    int closedCount() {
        int n = 0;
        for (int i = 0; i < mouths.size(); i++) if (!open[i]) n++;
        return n;
    }

    /** Breaks a lid out of a grave's mouth, its block dropped: the grave is open again. */
    void unseal(ServerLevel level, int grave) {
        if (grave < 0 || grave >= mouths.size()) return;
        BlockPos mouth = mouths.get(grave);
        if (!level.getBlockState(mouth).isAir()) level.destroyBlock(mouth, true);
        open[grave] = true;
    }

    /** A grave's mouth, the middle of its top face: where ghost fire burns and where he re-forms. */
    Vec3 at(int grave) {
        return Vec3.atBottomCenterOf(mouths.get(grave).above());
    }

    int size() {
        return mouths.size();
    }

    /** The grave whose mouth is nearest {@code to}, or -1 with none placed. */
    int nearest(Vec3 to) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < mouths.size(); i++) {
            double d = at(i).distanceToSqr(to);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    void save(CompoundTag tag) {
        if (!placed) return;
        ListTag list = new ListTag();
        for (int i = 0; i < mouths.size(); i++) {
            CompoundTag g = new CompoundTag();
            g.put("Pos", NbtUtils.writeBlockPos(mouths.get(i)));
            for (int d = 0; d < DEPTH; d++) g.put("Was" + d, NbtUtils.writeBlockState(dug.get(i * DEPTH + d)));
            list.add(g);
        }
        tag.put("LichGraves", list);
    }

    void load(ServerLevel level, CompoundTag tag) {
        mouths.clear();
        dug.clear();
        placed = false;
        if (!tag.contains("LichGraves", Tag.TAG_LIST)) return;
        ListTag list = tag.getList("LichGraves", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag g = list.getCompound(i);
            NbtUtils.readBlockPos(g, "Pos").ifPresent(mouths::add);
            for (int d = 0; d < DEPTH; d++) {
                dug.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), g.getCompound("Was" + d)));
            }
        }
        placed = mouths.size() == COUNT && dug.size() == COUNT * DEPTH;
        if (placed) read(level, i -> {});
    }
}
