package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Raises one stage of a site (#2508; Kinniken's construction task, reshaped): the stage's steps are handed to the
 * dimension's {@link PlanBook} a window at a time, and the town's menders raise them from the stores as they do any
 * plan, so nothing is set free and a stage whose blocks the stores lack waits for them. A phase is handed over only
 * when the one before it stands (frame before fittings, a bed's foot before its head). What stands in a step's way
 * and is not the stage's own (topsoil under a floor, a wall an upgrade opens) is taken down into the stores, drops
 * and all; a block with an inventory is never taken down, and its step is passed over.
 */
final class BuildWork {
    /** Spots of one work waiting in the plan book at once. */
    static final int WINDOW = 192;
    /** Steps looked at per work per pass. */
    static final int PER_PASS = 96;
    /** How far round a spot the stores are looked for when something is taken down. */
    static final int STORES = GapBook.STORES;

    private BuildWork() {
    }

    /** What one work needs: its blueprint, variant and stage, and the stage's steps set in the world. */
    record Job(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, List<StageSteps.Step> steps) {
    }

    /** The job of {@code work} at {@code site}, or empty when its blueprint, stage or structure is gone. */
    static Optional<Job> job(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(site.blueprint);
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(site.variant));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(work.stage));
        Optional<Blueprint.Stage> base = v.flatMap(x -> x.stage(0));
        if (st.isEmpty() || base.isEmpty()) return Optional.empty();
        return StageSteps.of(level, st.get().structure()).map(s -> new Job(bp.get(), v.get(), st.get(),
                StageSteps.turned(s, site.origin, site.rotation, base.get().size())));
    }

    /** One pass over a work. True when its stage now stands. */
    static boolean advance(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work, Job job) {
        PlanBook plans = PlanBook.get(level);
        work.outstanding.removeIf(p -> plans.at(BlockPos.of(p)).isEmpty());
        List<StageSteps.Step> steps = job.steps();
        int looked = 0;
        while (work.cursor < steps.size() && looked++ < PER_PASS && work.outstanding.size() < WINDOW) {
            StageSteps.Step step = steps.get(work.cursor);
            // Hold a new phase back until everything of the last one stands.
            if (work.cursor > 0 && steps.get(work.cursor - 1).phase() != step.phase() && !work.outstanding.isEmpty()) return false;
            if (!level.isLoaded(step.rel())) return false;
            if (!take(level, step, plans, work)) return false;
            work.cursor++;
        }
        return work.cursor >= steps.size() && work.outstanding.isEmpty();
    }

    /** Hands one step on; false when it must be tried again later (the plan book is full). */
    private static boolean take(ServerLevel level, StageSteps.Step step, PlanBook plans, TownBuilds.Work work) {
        BlockPos pos = step.rel();
        BlockState now = level.getBlockState(pos);
        BlockState want = step.state();
        if (want.isAir()) {
            if (!now.isAir()) takeDown(level, pos, now, work);
            return true;
        }
        if (now.is(want.getBlock())) return true; // already stands (a turn of its state is left as it is)
        if (plans.at(pos).isPresent()) { // someone's plan already: wait for it to be raised
            work.outstanding.add(pos.asLong());
            return true;
        }
        if (!now.canBeReplaced() && !takeDown(level, pos, now, work)) return true;
        if (plans.planPiece(level, pos, want)) {
            work.outstanding.add(pos.asLong());
            return true;
        }
        if (plans.size() >= PlanBook.CAP) return false;
        work.skipped++; // a pending repair there, or a block the plan book refuses
        return true;
    }

    /**
     * Takes down what stands at {@code pos} into the stores near it, its drops as mining would give them; what doesn't
     * fit falls there. False (and the block stays) for a block with an inventory or one that can't be broken.
     */
    static boolean takeDown(ServerLevel level, BlockPos pos, BlockState now, TownBuilds.Work work) {
        if (now.isAir()) return true;
        if (now.hasBlockEntity() || now.getDestroySpeed(level, pos) < 0) {
            work.skipped++;
            return false;
        }
        for (ItemStack drop : Block.getDrops(now, level, pos, null)) {
            ItemStack rest = CoreStores.put(level, pos, STORES, drop);
            if (!rest.isEmpty()) Block.popResource(level, pos, rest);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return true;
    }

    /**
     * Clears a new site before its first stage: whatever stands in the footprint above its ground that the stage
     * does not set itself (a bush, a fence, a boulder) comes down into the stores. Grass and snow are left to be
     * built over.
     */
    static void prepare(ServerLevel level, TownBuilds.Site site, Job job) {
        BlockPos size = job.variant().stage(0).map(Blueprint.Stage::size).orElse(job.stage().size());
        int[] fp = StageSteps.footprint(size, site.rotation);
        java.util.Set<Long> own = new java.util.HashSet<>();
        for (StageSteps.Step s : job.steps()) own.add(s.rel().asLong());
        int ground = site.origin.getY() - job.stage().ground();
        TownBuilds.Work scratch = new TownBuilds.Work(site.id, 0);
        for (int x = 0; x < fp[0]; x++) {
            for (int z = 0; z < fp[1]; z++) {
                for (int y = ground; y < site.origin.getY() + size.getY(); y++) {
                    BlockPos p = new BlockPos(site.origin.getX() + x, y, site.origin.getZ() + z);
                    if (own.contains(p.asLong())) continue;
                    BlockState s = level.getBlockState(p);
                    if (!s.isAir() && !s.canBeReplaced()) takeDown(level, p, s, scratch);
                }
            }
        }
    }

    /** What a work still owes the stores, by item: its steps not yet handed on, and its spots not yet raised. */
    static Map<Item, Integer> owing(ServerLevel level, TownBuilds.Work work, Job job) {
        Map<Item, Integer> out = new HashMap<>(StageSteps.owing(job.steps(), work.cursor));
        PlanBook plans = PlanBook.get(level);
        for (long p : work.outstanding) {
            plans.at(BlockPos.of(p)).map(GapBook.Gap::cost).filter(c -> c != Items.AIR).ifPresent(c -> out.merge(c, 1, Integer::sum));
        }
        return out;
    }

    /** A finished stage: the site takes its stage and tags. */
    static void finish(TownBuilds.Site site, TownBuilds.Work work, Job job) {
        site.stage = work.stage;
        site.complete = true;
        site.tags.addAll(job.blueprint().tags());
        site.tags.addAll(job.variant().tags());
        site.tags.addAll(job.stage().tags());
        site.tags.removeAll(job.stage().clearTags());
    }
}
