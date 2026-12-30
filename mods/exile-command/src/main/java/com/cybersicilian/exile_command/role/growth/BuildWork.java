package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Raises one stage of a site (#2508; Kinniken's construction task, reshaped): the stage's steps are handed to the
 * dimension's {@link PlanBook} a window at a time, and the town's menders raise them from the stores as they do any
 * plan, so nothing is set free and a stage whose blocks the stores lack waits for them. A phase is handed over only
 * when the one before it stands (frame before fittings, a bed's foot before its head). Before the first step the site
 * is readied by the same builders ({@link #groundwork}, #2519): what stands in a step's way and is not the stage's own
 * (topsoil under a floor, a wall an upgrade opens) is planned to be taken down, and a new site's ground is cut and
 * filled to its level. Menders walk to each spot and take it down into the stores, drops and all; a block with an
 * inventory is never taken down, and its step is passed over.
 */
final class BuildWork {
    /** Spots of one work waiting in the plan book at once. */
    static final int WINDOW = 192;
    /** Steps looked at per work per pass. */
    static final int PER_PASS = 96;

    private BuildWork() {
    }

    /** What one work needs: its blueprint, variant and stage, and the stage's steps (fittings last, #2451) set in the world. */
    record Job(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, List<StageSteps.Step> steps) {
    }

    /** The job of {@code work} at {@code site}, or empty when its blueprint, stage or structure is gone. */
    static Optional<Job> job(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(site.blueprint);
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(site.variant));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(work.stage));
        Optional<Blueprint.Stage> base = v.flatMap(x -> x.stage(0));
        if (st.isEmpty() || base.isEmpty()) return Optional.empty();
        return Fittings.steps(level, bp.get(), v.get(), st.get()).map(s -> new Job(bp.get(), v.get(), st.get(),
                StageSteps.turned(s, site.origin, site.rotation, base.get().size())));
    }

    /** One pass over a work. True when its stage now stands. */
    static boolean advance(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work, Job job) {
        return advance(level, work, job.steps());
    }

    /** One pass over a work of any steps (a blueprint's stage, or a cavern town's cut room, #2784). True when they all stand. */
    static boolean advance(ServerLevel level, TownBuilds.Work work, List<StageSteps.Step> steps) {
        PlanBook plans = PlanBook.get(level);
        work.outstanding.removeIf(p -> plans.at(BlockPos.of(p)).isEmpty());
        work.issued.keySet().retainAll(work.outstanding);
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

    /**
     * Hands one step on; false when it must be tried again later: the plan book is full, or something in its way is
     * being taken down first.
     */
    private static boolean take(ServerLevel level, StageSteps.Step step, PlanBook plans, TownBuilds.Work work) {
        BlockPos pos = step.rel();
        BlockState now = level.getBlockState(pos);
        BlockState want = step.state();
        if (want.isAir()) {
            if (now.isAir() || now.canBeReplaced() && !PlanBook.clearable(level, pos, now)) return true;
            return clear(level, pos, now, plans, work) != Clear.FULL;
        }
        if (now.is(want.getBlock())) return true; // already stands (a turn of its state is left as it is)
        if (plans.clearing(pos)) { // being taken down for it: wait, then plan the piece
            work.outstanding.add(pos.asLong());
            return false;
        }
        if (plans.at(pos).isPresent()) { // someone's plan already: wait for it to be raised
            work.outstanding.add(pos.asLong());
            return true;
        }
        if (!now.canBeReplaced()) {
            Clear c = clear(level, pos, now, plans, work);
            return c == Clear.REFUSED; // planned or full: come back to it; refused: the block stays and the step is passed
        }
        if (plans.planPiece(level, pos, want)) {
            work.outstanding.add(pos.asLong());
            plans.at(pos).ifPresent(gap -> work.issued.put(pos.asLong(), gap.time()));
            return true;
        }
        if (plans.size() >= PlanBook.CAP) return false;
        work.skipped++; // a pending repair there, or a block the plan book refuses
        return true;
    }

    /** How a take-down went: planned for a mender, refused (the block stays), or the plan book is full. */
    enum Clear {
        PLANNED, REFUSED, FULL
    }

    /**
     * Plans what stands at {@code pos} to be taken down by a mender into the stores (#2519); a block with an
     * inventory, or one that can't be broken, is refused and counted as skipped.
     */
    static Clear clear(ServerLevel level, BlockPos pos, BlockState now, PlanBook plans, TownBuilds.Work work) {
        if (plans.clearing(pos)) {
            work.outstanding.add(pos.asLong());
            return Clear.PLANNED;
        }
        if (!PlanBook.clearable(level, pos, now) || plans.at(pos).isPresent()) {
            work.skipped++;
            return Clear.REFUSED;
        }
        if (!plans.planClear(level, pos)) {
            if (plans.size() >= PlanBook.CAP) return Clear.FULL;
            work.skipped++;
            return Clear.REFUSED;
        }
        work.outstanding.add(pos.asLong());
        plans.at(pos).ifPresent(gap -> work.issued.put(pos.asLong(), gap.time()));
        return Clear.PLANNED;
    }

    /**
     * The ground a stage needs before its steps go up (#2519; Kinniken's site levelling, done by the builders): what
     * stands where the stage sets air or another block, or in the footprint above its ground, is planned to be taken
     * down, and for a first stage the ground is cut and filled to the site's level: earth above it taken down into the
     * stores, hollows below it filled with dirt from them. Menders do it all, as they raise any plan. Planned again
     * each pass from what stands, so it needs no memory; true once nothing is left to do and every spot it planned is
     * done. A block it may not take down (an inventory, bedrock) stays, and is counted once in {@code skipped}. The
     * ground is the town's own ({@link LiveGround}): a cavern town's chamber floor, else the heightmap (#2829).
     */
    static boolean groundwork(ServerLevel level, TownBuilds.Site site, TownBuilds.Work work, Job job, TownPlan.Ground ground) {
        PlanBook plans = PlanBook.get(level);
        work.outstanding.removeIf(p -> plans.at(BlockPos.of(p)).isEmpty());
        work.issued.keySet().retainAll(work.outstanding);
        Optional<Earthworks> e = earthworks(level, site, job, ground);
        if (e.isEmpty()) return false; // not all loaded
        int skipped = work.skipped; // refusals are counted once, when the ground is ready, not once a pass
        for (BlockPos p : e.get().cuts()) {
            if (work.outstanding.size() >= WINDOW) break;
            if (clear(level, p, level.getBlockState(p), plans, work) == Clear.FULL) return false;
        }
        for (BlockPos p : e.get().fills()) {
            if (work.outstanding.size() >= WINDOW) break;
            if (plans.at(p).isPresent()) {
                work.outstanding.add(p.asLong());
            } else if (plans.planPiece(level, p, Blocks.DIRT.defaultBlockState())) {
                work.outstanding.add(p.asLong());
                plans.at(p).ifPresent(gap -> work.issued.put(p.asLong(), gap.time()));
            } else if (plans.size() >= PlanBook.CAP) {
                return false;
            }
        }
        work.skipped = skipped;
        if (!work.outstanding.isEmpty()) return false;
        work.skipped += e.get().stuck();
        return true;
    }

    /** A site's ground work as it stands now: spots to take down, hollows to fill, and blocks that must stay. */
    record Earthworks(List<BlockPos> cuts, List<BlockPos> fills, int stuck) {
    }

    /**
     * A site's ground work as it stands: for any stage, what stands where its steps go and is not theirs; for a first
     * stage also the footprint levelled (earth above the site's level cut, up to {@link Sites#MAX_LEVEL} over the
     * stage's top; hollows below it filled), each column read from {@code ground}: on a cavern's floor its first open
     * block, not the heightmap of the surface over the chamber, so a hollow in an uneven floor is filled and the roof
     * over the lot is not cut (#2829). An upgrade touches nothing its stage doesn't name, so the stage it stands on keeps
     * every block. Empty while any of it is not loaded.
     */
    static Optional<Earthworks> earthworks(ServerLevel level, TownBuilds.Site site, Job job, TownPlan.Ground ground) {
        Optional<Blueprint.Stage> first = job.variant().stage(0);
        if (first.isEmpty()) return Optional.empty();
        BlockPos size = first.get().size();
        int[] fp = StageSteps.footprint(size, site.rotation);
        int base = site.origin.getY() - first.get().ground(); // the first open level over the ground
        java.util.Set<Long> own = new java.util.HashSet<>();
        List<BlockPos> cuts = new ArrayList<>(), fills = new ArrayList<>();
        int stuck = 0;
        for (StageSteps.Step s : job.steps()) {
            BlockPos p = s.rel();
            own.add(p.asLong());
            if (!level.isLoaded(p)) return Optional.empty();
            BlockState now = level.getBlockState(p);
            boolean inWay = s.state().isAir() ? !now.isAir() && !(now.canBeReplaced() && !PlanBook.clearable(level, p, now))
                    : !now.canBeReplaced() && !now.is(s.state().getBlock());
            if (!inWay) continue;
            if (PlanBook.clearable(level, p, now)) cuts.add(p);
            else stuck++;
        }
        if (job.stage().n() != 0) return Optional.of(new Earthworks(cuts, fills, stuck));
        int top = site.origin.getY() + size.getY();
        for (int x = 0; x < fp[0]; x++) {
            for (int z = 0; z < fp[1]; z++) {
                int wx = site.origin.getX() + x, wz = site.origin.getZ() + z;
                if (!level.isLoaded(new BlockPos(wx, base, wz))) return Optional.empty();
                int h = ground.surface(wx, wz);
                for (int y = base; y < Math.max(top, Math.min(h, top + Sites.MAX_LEVEL)); y++) {
                    BlockPos p = new BlockPos(wx, y, wz);
                    if (own.contains(p.asLong())) continue;
                    BlockState now = level.getBlockState(p);
                    if (now.isAir() || now.canBeReplaced()) continue; // grass and snow are built over
                    if (PlanBook.clearable(level, p, now)) cuts.add(p);
                    else stuck++;
                }
                for (int y = Math.max(h, base - 1 - Sites.MAX_LEVEL); y < base; y++) {
                    BlockPos p = new BlockPos(wx, y, wz);
                    if (!own.contains(p.asLong()) && level.getBlockState(p).canBeReplaced()
                            && level.getFluidState(p).isEmpty()) fills.add(p);
                }
            }
        }
        // Fill from the bottom up, so each spot stands on the last.
        fills.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        return Optional.of(new Earthworks(cuts, fills, stuck));
    }

    /** What a work still owes the stores, by item: its steps not yet handed on, and its spots not yet raised. */
    static Map<Item, Integer> owing(ServerLevel level, TownBuilds.Work work, Job job) {
        return owing(level, work, StageSteps.owing(job.steps(), work.cursor));
    }

    /** What a work of any steps still owes: {@code unplanned}, its steps not yet handed on, and its spots not yet raised (#2791). */
    static Map<Item, Integer> owing(ServerLevel level, TownBuilds.Work work, Map<Item, Integer> unplanned) {
        Map<Item, Integer> out = new HashMap<>(unplanned);
        PlanBook plans = PlanBook.get(level);
        Map<Item, Integer> onTheWay = new HashMap<>();
        for (long p : work.outstanding) {
            var gap = plans.at(BlockPos.of(p)).orElse(null);
            if (gap == null || gap.cost() == Items.AIR) continue;
            out.merge(gap.cost(), 1, Integer::sum);
            if (!plans.active(gap) || !ConstructionSupply.issued(work, gap)) continue;
            int carried = com.cybersicilian.exile_command.role.work.Mender.inTransit(level, gap);
            if (carried > 0) onTheWay.merge(gap.cost(), carried, Integer::sum);
        }
        onTheWay.forEach((item, n) -> out.computeIfPresent(item, (i, due) -> due > n ? due - n : null));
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
