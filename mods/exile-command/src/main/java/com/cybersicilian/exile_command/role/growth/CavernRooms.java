package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_core.house.OthersBeds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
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
 * Generation lays a seeded share of the rooms derelict ({@link #ruins}, #2790): they are no one's home at founding, and
 * growth reopens them before it digs. The room growth chooses is planned at once, and its dressing (what of it does not
 * already stand: the planks, door, bed and lamp of a new bay, only the lost bed or door of a reopened one) is one of the
 * town's claims ({@link #owing}) and so shows in {@link TownGrowth#wanted}; its builders begin only once the stores hold
 * that dressing after what the layout's works owe ({@link #afford}, #2791), as a layout stage waits to be affordable.
 */
final class CavernRooms {
    /** A town digs at most this many times its size's room bays ({@link CavernKitPlan#counts}). */
    static final int GROW_TIMES = 2;
    /** Wet faces passed over in one choice before it waits for the next. */
    static final int TRIES = 8;
    /** One room bay in this many is generated derelict, at least one where a kit has {@link #RUIN_FROM} (#2790). */
    static final int RUIN_SHARE = 4;
    static final int RUIN_FROM = 3;
    private static final long RUIN_SALT = 0x2790_D3E1_1C7AL;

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

    /**
     * Which of a fresh kit's bays generation lays derelict (#2790), by index: one room bay in {@link #RUIN_SHARE}, at
     * least one where there are {@link #RUIN_FROM}, drawn from the seed, never the first room bay (a town keeps a home).
     */
    static Set<Integer> ruins(List<CavernKitPlan.Bay> bays, long seed) {
        List<Integer> rooms = new ArrayList<>();
        for (int i = 0; i < bays.size(); i++) if (bays.get(i).part() == CavernKitPlan.Part.ROOMS) rooms.add(i);
        if (rooms.size() < RUIN_FROM) return Set.of();
        int n = Math.max(1, rooms.size() / RUIN_SHARE);
        List<Integer> pick = new ArrayList<>(rooms.subList(1, rooms.size()));
        Collections.shuffle(pick, new Random(seed ^ RUIN_SALT));
        return new HashSet<>(pick.subList(0, n));
    }

    /** The beds settlers start at: each whole room bay's floor room, not its ledge room, which is the bunk. */
    static List<BlockPos> homes(List<CavernKitPiece.Cut> kit) {
        List<BlockPos> out = new ArrayList<>();
        for (CavernKitPiece.Cut c : kit) {
            if (c.bay().part() != CavernKitPlan.Part.ROOMS || c.derelict()) continue;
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
        if (!w.grounded) return false;   // planned, waiting on the stores for its dressing (#2791)
        CavernKitPiece.Cut cut = t.kit.get(t.cuttingAt);
        if (!level.isLoaded(cut.bay().at(0, 0, 0))) return false;
        townsBeds(level, cut);   // from the first pass, before any bed is laid: never a home while it is dug (#2794)
        int before = w.cursor, out = w.outstanding.size();
        if (BuildWork.advance(level, w, cut.steps(level.dimension().location().toString()))) {
            t.kit.set(t.cuttingAt, cut.whole());
            t.cutting = null;
            t.cuttingAt = -1;
            return true;
        }
        return w.cursor != before || w.outstanding.size() != out;
    }

    /**
     * Marks a room's beds as the town's (#2789), as the beds it was generated with are: lettable as bunks and never a
     * player's home ({@link OthersBeds#townMade}). The mark is by place, so it is set on every pass of the digging from
     * its first (#2794), before the bed stands; it is kept once set, so a later pass costs a map lookup.
     */
    static void townsBeds(ServerLevel level, CavernKitPiece.Cut cut) {
        for (CavernKitPlan.Cell bed : cut.bay().beds()) OthersBeds.townMade(level, cut.bay().at(bed));
    }

    /**
     * One choice: a planned room is begun once the stores can dress it; while the town is short of beds and plans
     * nothing, it plans to reopen a derelict room, else to dig a new bay.
     */
    static boolean grow(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town) {
        if (t.walls == null || t.kit.isEmpty()) return false;
        if (t.cutting != null) return !t.cutting.grounded && afford(level, t, town);
        if (town.needs().bedroomsShort() <= 0) return false;
        int reopen = reopening(level, t.kit);
        if (reopen >= 0) return start(level, t, town, reopen);
        int rooms = (int) t.kit.stream().filter(c -> c.bay().part() == CavernKitPlan.Part.ROOMS).count();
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
                return start(level, t, town, t.kit.size() - 1);
            }
            taken.add(bay.box());
        }
        return false;
    }

    /** Plans the room at {@code at}, begun at once if the stores can dress it. */
    private static boolean start(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, int at) {
        t.cuttingAt = at;
        t.cutting = new TownBuilds.Work("kit", 0);
        afford(level, t, town);
        return true;
    }

    /**
     * Begins the planned room's digging (its work {@code grounded}) once the stores within reach of the hall hold its
     * dressing after what the layout's works owe (#2791); true when it began. A room begun before this rule goes on.
     */
    static boolean afford(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town) {
        TownBuilds.Work w = t.cutting;
        if (w == null || w.grounded) return false;
        if (w.cursor == 0 && w.outstanding.isEmpty() && !lacking(level, t, TownGrowth.stores(level, t, town.hall())).isEmpty()) return false;
        w.grounded = true;
        return true;
    }

    /** What {@code stock} lacks to dress the planned room after the layout's works' claims, by item; empty when it can. */
    static Map<Item, Integer> lacking(ServerLevel level, TownBuilds.Town t, Map<net.minecraft.resources.ResourceLocation, Long> stock) {
        return TownGrowth.lacking(owing(level, t), stock, TownGrowth.workClaims(level, t));
    }

    /**
     * What the room planned or being cut still owes the stores, by item (#2791): its steps not yet handed on whose block
     * does not already stand there (a reopened room pays only for what it lost; the rock it cuts costs nothing), and its
     * spots handed to menders and not yet raised. Empty when no room is planned.
     */
    static Map<Item, Integer> owing(ServerLevel level, TownBuilds.Town t) {
        TownBuilds.Work w = t.cutting;
        if (w == null || t.cuttingAt < 0 || t.cuttingAt >= t.kit.size()) return new HashMap<>();
        List<StageSteps.Step> steps = t.kit.get(t.cuttingAt).steps(level.dimension().location().toString());
        Map<Item, Integer> unplanned = new HashMap<>();
        for (int i = Math.max(0, w.cursor); i < steps.size(); i++) {
            StageSteps.Step s = steps.get(i);
            Item c = s.cost();
            if (c == Items.AIR || level.isLoaded(s.rel()) && level.getBlockState(s.rel()).is(s.state().getBlock())) continue;
            unplanned.merge(c, 1, Integer::sum);
        }
        return BuildWork.owing(level, w, unplanned);
    }

    /** The cut room growth reopens first: the first derelict one, by the world (a generated ruin or a fallen room); -1 for none. */
    static int reopening(ServerLevel level, List<CavernKitPiece.Cut> kit) {
        for (int i = 0; i < kit.size(); i++) {
            CavernKitPiece.Cut c = kit.get(i);
            if (c.bay().part() == CavernKitPlan.Part.ROOMS && derelict(level, c)) return i;
        }
        return -1;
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
