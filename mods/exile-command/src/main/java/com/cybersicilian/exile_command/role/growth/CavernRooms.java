package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_core.house.OthersBeds;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A cavern town's cut rooms as its buildings (#2784, docs/cavern-towns.md § The kit as built): the kit's wall rooms
 * ({@link CavernKitPlan.Part#ROOMS}) are kept on the town ({@link TownBuilds.Town#kit}), their floor rooms' beds settled
 * at founding ({@link #homes}); the ledge rooms are left for the bunkhouse to let. While the town is short of beds its
 * growth reopens a derelict cut room (its bed gone or its door blocked) or digs a new room bay from the next free face of
 * its walls ({@link Walls}), in its lead people's dressing; either is laid by the town's builders as any stage is
 * ({@link BuildWork#advance}), the rock taken down into the stores. A face with water or lava behind it is passed over.
 */
final class CavernRooms {
    /** A town digs at most this many times its size's room bays ({@link CavernKitPlan#counts}). */
    static final int GROW_TIMES = 2;
    /** Wet faces passed over in one choice before it waits for the next. */
    static final int TRIES = 8;

    private CavernRooms() {
    }

    /**
     * Where a town's rooms are dug: its chamber's box and floor, its hub's hall where it has one, and the boxes to keep
     * clear of (the buildings, the mouth, the lift, and a hub's chamber), as generation planned the kit.
     */
    record Walls(BoundingBox chamber, int floor, Optional<HubHollow> hall, List<BoundingBox> keep) {
        /** A planned hollow's walls; empty without a chamber. */
        static Optional<Walls> of(List<CavernPiece> hollow, List<SettlementPiece> buildings) {
            CavernPiece chamber = null, hall = null;
            List<BoundingBox> keep = new ArrayList<>();
            for (SettlementPiece b : buildings) keep.add(b.getBoundingBox());
            for (CavernPiece p : hollow) {
                switch (p.kind) {
                    case CHAMBER -> chamber = p;
                    case HALL -> hall = p;
                    case MOUTH, LIFT -> keep.add(p.getBoundingBox());
                }
            }
            if (chamber == null) return Optional.empty();
            if (hall != null) keep.add(chamber.getBoundingBox());
            return Optional.of(new Walls(chamber.getBoundingBox(), chamber.floor, Optional.ofNullable(hall).map(CavernPiece::shape), keep));
        }

        /** The first free face for a room bay, clear of what it keeps and of {@code taken}; null when none is left. */
        CavernKitPlan.Bay next(List<BoundingBox> taken) {
            List<BoundingBox> all = new ArrayList<>(keep);
            all.addAll(taken);
            return hall.map(h -> CavernKitPlan.onHall(h, CavernKitPlan.Part.ROOMS, all, CavernKitPlan.GROW_LATS))
                    .orElseGet(() -> CavernKitPlan.onChamber(chamber, floor, CavernKitPlan.Part.ROOMS, all));
        }

        CompoundTag save() {
            CompoundTag c = new CompoundTag();
            c.put("chamber", box(chamber));
            c.putInt("floor", floor);
            hall.ifPresent(h -> c.putIntArray("hall", new int[] {h.x(), h.floor(), h.z()}));
            hall.ifPresent(h -> c.putLong("hall_seed", h.seed()));
            ListTag k = new ListTag();
            for (BoundingBox b : keep) k.add(box(b));
            c.put("keep", k);
            return c;
        }

        static Walls load(CompoundTag c) {
            int[] h = c.getIntArray("hall");
            Optional<HubHollow> hall = h.length == 3 ? Optional.of(new HubHollow(h[0], h[1], h[2], c.getLong("hall_seed"))) : Optional.empty();
            List<BoundingBox> keep = new ArrayList<>();
            for (Tag t : c.getList("keep", Tag.TAG_INT_ARRAY)) keep.add(box(((IntArrayTag) t).getAsIntArray()));
            return new Walls(box(c.getIntArray("chamber")), c.getInt("floor"), hall, keep);
        }

        private static IntArrayTag box(BoundingBox b) {
            return new IntArrayTag(new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
        }

        private static BoundingBox box(int[] a) {
            return a.length == 6 ? new BoundingBox(a[0], a[1], a[2], a[3], a[4], a[5]) : new BoundingBox(0, 0, 0, 0, 0, 0);
        }
    }

    /** The beds settlers start at: each room bay's floor room, not its ledge room, which is the bunk. */
    static List<BlockPos> homes(List<CavernKitPiece.Cut> kit) {
        List<BlockPos> out = new ArrayList<>();
        for (CavernKitPiece.Cut c : kit) {
            if (c.bay().part() != CavernKitPlan.Part.ROOMS) continue;
            for (CavernKitPlan.Cell bed : c.bay().beds()) if (bed.y() < CavernKitPlan.LEDGE) out.add(c.bay().at(bed));
        }
        return out;
    }

    /** One pass over the room being cut; true when anything changed. */
    static boolean work(ServerLevel level, TownBuilds.Town t) {
        TownBuilds.Work w = t.cutting;
        if (w == null) return false;
        if (t.cuttingAt < 0 || t.cuttingAt >= t.kit.size()) {
            t.cutting = null;
            return true;
        }
        CavernKitPiece.Cut cut = t.kit.get(t.cuttingAt);
        if (!level.isLoaded(cut.bay().at(0, 0, 0))) return false;
        int before = w.cursor, out = w.outstanding.size();
        if (BuildWork.advance(level, w, cut.steps(level.dimension().location().toString()))) {
            townsBeds(level, cut);
            t.cutting = null;
            t.cuttingAt = -1;
            return true;
        }
        return w.cursor != before || w.outstanding.size() != out;
    }

    /**
     * Marks a finished room's beds as the town's (#2789), as the beds it was generated with are: lettable as bunks and
     * never a player's home ({@link OthersBeds#townMade}).
     */
    static void townsBeds(ServerLevel level, CavernKitPiece.Cut cut) {
        for (CavernKitPlan.Cell bed : cut.bay().beds()) OthersBeds.townMade(level, cut.bay().at(bed));
    }

    /** One choice: while the town is short of beds and cuts nothing, reopen a derelict room, else dig a new bay. */
    static boolean grow(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town) {
        if (t.walls == null || t.kit.isEmpty() || t.cutting != null || town.needs().bedroomsShort() <= 0) return false;
        int rooms = 0;
        for (int i = 0; i < t.kit.size(); i++) {
            CavernKitPiece.Cut c = t.kit.get(i);
            if (c.bay().part() != CavernKitPlan.Part.ROOMS) continue;
            rooms++;
            if (derelict(level, c)) return start(t, i);
        }
        Settlements.Size size = t.size == null ? Settlements.Size.HAMLET : t.size;
        if (rooms >= GROW_TIMES * CavernKitPlan.counts(size)[0]) return false;
        List<BoundingBox> taken = new ArrayList<>();
        for (CavernKitPiece.Cut c : t.kit) taken.add(c.bay().box());
        CavernKitPiece.Cut lead = t.kit.get(0);
        for (int i = 0; i < TRIES; i++) {
            CavernKitPlan.Bay bay = t.walls.next(taken);
            if (bay == null) return false;
            BoundingBox b = bay.box().inflatedBy(1);
            if (!level.hasChunksAt(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return false;   // tried again when it loads
            if (!wet(level, b)) {
                t.kit.add(new CavernKitPiece.Cut(bay, lead.people(), lead.wall(), lead.paving()));
                return start(t, t.kit.size() - 1);
            }
            taken.add(bay.box());
        }
        return false;
    }

    private static boolean start(TownBuilds.Town t, int at) {
        t.cuttingAt = at;
        t.cutting = new TownBuilds.Work("kit", 0);
        return true;
    }

    /** Whether a cut room has fallen derelict: a bed of its gone, or its door's foot blocked; false while not loaded. */
    static boolean derelict(ServerLevel level, CavernKitPiece.Cut c) {
        CavernKitPlan.Bay bay = c.bay();
        BlockPos door = bay.at(0, 0, 0);
        if (!level.isLoaded(door)) return false;
        for (CavernKitPlan.Cell bed : bay.beds()) {
            BlockPos p = bay.at(bed);
            if (level.isLoaded(p) && !(level.getBlockState(p).getBlock() instanceof BedBlock)) return true;
        }
        BlockState d = level.getBlockState(door);
        return !d.isAir() && !d.is(BlockTags.DOORS);
    }

    /** Whether water or lava stands anywhere in the box: a room is dug only into dry rock. */
    private static boolean wet(ServerLevel level, BoundingBox b) {
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            if (!level.getFluidState(p).isEmpty()) return true;
        }
        return false;
    }
}
