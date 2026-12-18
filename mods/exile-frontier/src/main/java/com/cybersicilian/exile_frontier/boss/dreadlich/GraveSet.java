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
 * middle, eight blocks apart. A grave is a pit two deep in the floor with a <b>lid</b> in its mouth: the court's own
 * {@link GraveLidBlock}, which slides shut where you can see it, or whatever full block was set there in its place, so
 * a lid shut by hand or by any contraption is a closed lid (the plan's "creativity is allowed"). This is the group's
 * lever: in phase one he is ×0.5 while any lid is open, a dissolve re-forms him at the grave it settles on, and a shut
 * lid there leaves him Unmade.
 *
 * <p>In the Sepulchre the nine pits and lids are the court's, and this reads them (#3201). Called anywhere else (an
 * egg, the boss call) it digs the pits, sets a lid in each mouth, and fills them back as they were when he falls or
 * the fight resets. A lid he opens (the Roll Call, Borrowed Lids, a reset) slides back; a block set in its place is
 * broken out and dropped, and the lid returns.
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
    /** The graves are the Sepulchre's own: nothing was dug, and nothing is filled back. */
    private boolean adopted;

    boolean placed() {
        return placed;
    }

    /** The nine mouths, where a lid lies; empty until the graves are placed. */
    List<BlockPos> mouths() {
        return placed ? List.copyOf(mouths) : List.of();
    }

    /** Digs the nine pits round {@code centre} (its floor block's top), keeping what was there. */
    void dig(ServerLevel level, BlockPos centre) {
        if (placed) return;
        mouths.clear();
        dug.clear();
        adopted = true;
        for (int gx = -1; gx <= 1; gx++) {
            for (int gz = -1; gz <= 1; gz++) {
                BlockPos mouth = centre.offset(gx * SPACING, -1, gz * SPACING);
                mouths.add(mouth);
                adopted &= level.getBlockState(mouth).getBlock() instanceof GraveLidBlock;
            }
        }
        for (BlockPos mouth : mouths) {
            for (int d = 0; d < DEPTH; d++) {
                BlockPos at = mouth.below(d);
                BlockState was = level.getBlockState(at);
                dug.add(was);
                if (!adopted && was.getDestroySpeed(level, at) >= 0.0F) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            // The fight starts with every lid open: the court's own slide back, a dug pit gets one.
            if (adopted) GraveLidBlock.open(level, mouth, false);
            else if (level.getBlockState(mouth).isAir()) level.setBlock(mouth, lid(), 3);
        }
        placed = true;
        read(level, i -> {});
    }

    private static BlockState lid() {
        return DreadLichRegistry.GRAVE_LID.get().defaultBlockState();
    }

    /** He fell, or the court emptied: the Sepulchre's lids open; pits he dug are filled back as they were. */
    void fill(ServerLevel level) {
        if (!placed) return;
        placed = false;
        if (adopted) {
            for (int i = 0; i < mouths.size(); i++) unseal(level, i);
            return;
        }
        for (int i = 0; i < mouths.size(); i++) {
            for (int d = 0; d < DEPTH; d++) {
                BlockState was = dug.get(i * DEPTH + d);
                level.setBlock(mouths.get(i).below(d), was, 3);
            }
        }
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

    /** Opens a grave: its lid slides back; a block set in the mouth instead is broken out, dropped, and the lid returns. */
    void unseal(ServerLevel level, int grave) {
        if (grave < 0 || grave >= mouths.size()) return;
        BlockPos mouth = mouths.get(grave);
        BlockState state = level.getBlockState(mouth);
        if (state.getBlock() instanceof GraveLidBlock) {
            GraveLidBlock.open(level, mouth, true);
        } else {
            if (!state.isAir()) level.destroyBlock(mouth, true);
            level.setBlock(mouth, lid(), 3);
        }
        open[grave] = true;
    }

    /** A grave's mouth block, where its lid lies. */
    BlockPos mouth(int grave) {
        return mouths.get(grave);
    }

    /**
     * The floor beside a grave, a block toward the court's middle (the middle grave's: a block south): where he stands
     * when he re-forms from it, so an open mouth never holds him.
     */
    Vec3 beside(int grave) {
        BlockPos mouth = mouths.get(grave), mid = mouths.get(COUNT / 2);
        int dx = Integer.signum(mid.getX() - mouth.getX()), dz = Integer.signum(mid.getZ() - mouth.getZ());
        if (dx == 0 && dz == 0) dz = 1;
        return Vec3.atBottomCenterOf(mouth.offset(dx, 1, dz));
    }

    /** Whether {@code pos} lies in one of the pits (its mouth or under it). */
    boolean inPit(BlockPos pos) {
        for (BlockPos mouth : mouths) {
            if (pos.getX() == mouth.getX() && pos.getZ() == mouth.getZ() && pos.getY() <= mouth.getY() && pos.getY() > mouth.getY() - DEPTH) return true;
        }
        return false;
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
        tag.putBoolean("LichGravesAdopted", adopted);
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
        adopted = tag.getBoolean("LichGravesAdopted");
        placed = mouths.size() == COUNT && dug.size() == COUNT * DEPTH;
        if (placed) read(level, i -> {});
    }
}
