package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.PasturePlan;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * A pasture as the world shows it (D7, #2449). First its edge is fenced from the stores' fences, with a gate from them
 * on the side nearest the town's hall. Then {@link PasturePlan} reads the animals standing on its cells: breeding
 * pairs and the day's feed come from the breeding food kept in a container on the pasture, wool is shorn loose for the
 * haulers, fed milkers are milked once a day into buckets kept there (the milk goes to the out crate), and heads past
 * the count are culled. The gate stands open while a herder works the pen and shuts when they leave it.
 */
final class Herding {
    /** The day an animal was last milked (on its persistent data), so a pail fills once a day per head. */
    static final String MILKED_DAY = "exile_command:milked_day";

    private Herding() {}

    static Optional<DistrictJob> next(ServerLevel level, Districts.District pasture, BlockPos stores, BlockPos from) {
        List<BlockPos> edge = edge(level, pasture);
        BlockPos gate = gateSpot(edge, CommonsRoles.townCenter(level, from).orElse(stores));
        List<BlockPos> unfenced = new ArrayList<>();
        for (BlockPos p : edge) if (open(level, p) && !p.equals(gate)) unfenced.add(p);
        if (gate != null && open(level, gate)) unfenced.add(gate);          // the gate last, once its fence line stands
        boolean fences = CoreStores.locate(level, stores, Hauler.STORES, s -> s.is(ItemTags.FENCES) || s.is(ItemTags.FENCE_GATES)).isPresent();
        if (!unfenced.isEmpty() && fences) return Optional.of(new Fencing(unfenced, gate, stores));
        List<Animal> herd = herd(level, pasture);
        List<PasturePlan.Head> heads = new ArrayList<>();
        long day = level.getDayTime() / 24000L;
        for (Animal a : herd) {
            boolean adult = !a.isBaby();
            heads.add(new PasturePlan.Head(a.getId(), net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString(),
                    adult, adult && a.getAge() == 0 && a.canFallInLove(), CoreWork.fed(a),
                    a instanceof Shearable s && s.readyForShearing(),
                    adult && CoreWork.milked(a) && a.getPersistentData().getLong(MILKED_DAY) != day + 1));
        }
        List<PasturePlan.Task> tasks = PasturePlan.plan(heads, PasturePlan.capacity(pasture.cells.size()));
        return tasks.isEmpty() ? Optional.empty() : Optional.of(new Tending(level, pasture, tasks, gate));
    }

    /** The animals standing on the pasture's cells (not tamed pets). */
    static List<Animal> herd(ServerLevel level, Districts.District pasture) {
        int[] b = Mining.box(pasture);
        int y = Farming.spot(level, (b[0] + b[2]) / 2, (b[1] + b[3]) / 2).getY();
        AABB box = new AABB(b[0], y - 8, b[1], b[2] + 1, y + 8, b[3] + 1);
        return level.getEntitiesOfClass(Animal.class, box, a -> a.isAlive() && !(a instanceof TamableAnimal t && t.isTame())
                && pasture.cells.contains(a.getBlockX(), a.getBlockZ()));
    }

    /** The pasture's edge cells, where its fence stands, as the spot a fence goes (the air over the ground). */
    static List<BlockPos> edge(ServerLevel level, Districts.District d) {
        List<BlockPos> out = new ArrayList<>();
        d.cells.forEach((x, z) -> {
            if (d.cells.contains(x + 1, z) && d.cells.contains(x - 1, z) && d.cells.contains(x, z + 1) && d.cells.contains(x, z - 1)) return;
            out.add(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)));
        });
        return out;
    }

    /** Where the fence is still missing: open air over sturdy ground that is not a container. */
    private static boolean open(ServerLevel level, BlockPos p) {
        BlockPos under = p.below();
        return level.getBlockState(p).isAir() && level.getBlockEntity(under) == null
                && level.getBlockState(under).isFaceSturdy(level, under, Direction.UP);
    }

    @Nullable
    private static BlockPos gateSpot(List<BlockPos> edge, BlockPos hall) {
        BlockPos best = null;
        for (BlockPos p : edge) if (best == null || p.distSqr(hall) < best.distSqr(hall)) best = p;
        return best;
    }

    /** Opens or shuts the gate at the gate's spot (the edge's spot is over the gate once it stands), if one is there. */
    static void gate(ServerLevel level, @Nullable BlockPos at, boolean open) {
        if (at == null) return;
        for (BlockPos p : new BlockPos[] {at, at.below()}) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof FenceGateBlock) {
                if (s.getValue(FenceGateBlock.OPEN) != open) level.setBlockAndUpdate(p, s.setValue(FenceGateBlock.OPEN, open));
                return;
            }
        }
    }

    /** A round of fencing: a fence (a gate at the gate's spot) from the stores on each open edge cell. */
    static final class Fencing extends DistrictJob {
        private final List<BlockPos> spots;
        @Nullable private final BlockPos gate;
        private final BlockPos stores;
        private int next;

        Fencing(List<BlockPos> spots, @Nullable BlockPos gate, BlockPos stores) {
            this.spots = spots;
            this.gate = gate;
            this.stores = stores;
        }

        @Override
        BlockPos at() { return spots.get(Math.min(next, spots.size() - 1)); }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            while (next < spots.size()) {
                BlockPos p = spots.get(next++);
                if (!open(level, p)) continue;
                boolean isGate = p.equals(gate);
                ItemStack piece = CoreStores.take(level, stores, Hauler.STORES, s -> s.is(isGate ? ItemTags.FENCE_GATES : ItemTags.FENCES), 1);
                if (!(piece.getItem() instanceof BlockItem b)) continue;
                BlockState s = b.getBlock().defaultBlockState();
                if (isGate && s.hasProperty(FenceGateBlock.FACING)) s = s.setValue(FenceGateBlock.FACING, facing(p, level));
                level.setBlockAndUpdate(p, Block.updateFromNeighbourShapes(s, level, p));
                return next < spots.size() ? Stroke.MORE : Stroke.LAST;
            }
            return Stroke.NONE;
        }

        /** A gate faces across the fence line: toward the side of the edge that leaves the pasture. */
        private static Direction facing(BlockPos p, ServerLevel level) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = level.getBlockState(p.relative(d));
                if (n.is(net.minecraft.tags.BlockTags.FENCES)) return d.getClockWise();
            }
            return Direction.NORTH;
        }
    }

    /** A round of the herd's tasks, walked animal to animal. */
    static final class Tending extends DistrictJob {
        private final ServerLevel level;
        private final Districts.District pasture;
        private final List<PasturePlan.Task> tasks;
        @Nullable private final BlockPos gate;
        @Nullable private final BlockPos outside;
        private int next;
        private BlockPos last;

        Tending(ServerLevel level, Districts.District pasture, List<PasturePlan.Task> tasks, @Nullable BlockPos gate) {
            this.level = level;
            this.pasture = pasture;
            this.tasks = tasks;
            this.gate = gate;
            int[] m = pasture.cells.middle();
            this.last = Farming.spot(level, m[0], m[1]);
            this.outside = gate == null ? null : out(pasture, gate);
        }

        /** A spot four out from the gate, off the pasture: within reach of it, a herder stands outside the pen. */
        @Nullable
        private static BlockPos out(Districts.District pasture, BlockPos gate) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = gate.relative(d);
                if (!pasture.cells.contains(n.getX(), n.getZ())) return gate.relative(d, 4);
            }
            return null;
        }

        private boolean inPen(PathfinderMob hand) {
            return pasture.cells.contains(hand.getBlockX(), hand.getBlockZ());
        }

        @Override
        void begin(ServerLevel level, PathfinderMob hand) { gate(level, gate, true); }

        /** The gate shuts behind the herder; one stopped inside the pen (called away) leaves it open to walk out. */
        @Override
        void end(ServerLevel level, PathfinderMob hand) {
            if (!inPen(hand)) gate(level, gate, false);
        }

        /** Where the next animal stands now (it moves); once all are done, outside the gate. */
        @Override
        BlockPos at() {
            if (next >= tasks.size() && outside != null) return outside;
            if (next < tasks.size() && level.getEntity(tasks.get(next).id()) instanceof Animal a && a.isAlive()) last = a.blockPosition();
            return last;
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            while (next < tasks.size()) {
                PasturePlan.Task t = tasks.get(next);
                if (!(level.getEntity(t.id()) instanceof Animal a) || !a.isAlive()) {
                    next++;
                    continue;
                }
                if (a.distanceToSqr(hand) > 9) return Stroke.WALK;     // it wandered off: walk up to it first
                next++;
                if (act(level, pasture, a, t.act(), hand)) {
                    units++;
                    if (t.act() == PasturePlan.Act.MILK) made(new ItemStack(Items.MILK_BUCKET));
                    return next < tasks.size() || outside != null ? Stroke.MORE : Stroke.LAST;
                }
            }
            return outside != null && inPen(hand) ? Stroke.WALK : Stroke.NONE;    // leave the pen, then the gate shuts
        }
    }

    /** One task on one animal; false when there was nothing to do it with. */
    static boolean act(ServerLevel level, Districts.District pasture, Animal a, PasturePlan.Act act, PathfinderMob hand) {
        switch (act) {
            case BREED, FEED -> {
                Optional<BlockPos> box = DistrictStock.find(level, pasture, a::isFood);
                if (box.isEmpty() || DistrictStock.take(level, box.get(), a::isFood).isEmpty()) return false;
                if (act == PasturePlan.Act.BREED) a.setInLove(null);
                CoreWork.ate(a);
                return true;
            }
            case SHEAR -> {
                if (!(a instanceof Shearable s) || !s.readyForShearing()) return false;
                s.shear(SoundSource.NEUTRAL);
                return true;
            }
            case MILK -> {
                Optional<BlockPos> box = DistrictStock.find(level, pasture, st -> st.is(Items.BUCKET));
                if (box.isEmpty() || DistrictStock.take(level, box.get(), st -> st.is(Items.BUCKET)).isEmpty()) return false;
                a.getPersistentData().putLong(MILKED_DAY, level.getDayTime() / 24000L + 1);
                DistrictStock.output(level, DistrictStock.outCrate(level, pasture), a.blockPosition(), new ItemStack(Items.MILK_BUCKET));
                return true;
            }
            case CULL -> {
                a.hurt(level.damageSources().mobAttack(hand), Float.MAX_VALUE);
                return true;
            }
        }
        return false;
    }
}
