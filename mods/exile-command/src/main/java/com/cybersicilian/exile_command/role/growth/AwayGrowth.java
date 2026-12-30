package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Towns build while nobody is near (Ian 2026-12-11: "structures should develop over time, even if the player isn't
 * around"). Kept cheap: nothing in an unloaded town is touched. Its growth runs on its books instead ({@link
 * TownBuilds.Town}): every minute its builders are owed {@link #STEPS_PER_MINUTE} steps of whatever it has under way,
 * and every few minutes, with room for another work, it chooses its next building as a loaded town would, paid for from
 * its tally (what its stores held when last seen, less what its away choices have spent). An upgrade of a building
 * that stands begins at once; a new building is remembered and sited the moment its ground loads.
 *
 * <p>When the hall loads again the owed steps are set in the world ({@link #catchUp}), a pass at a time, as if the
 * builders had been at it all along: the ground is cut and filled, then each step is raised in order, each block taken
 * from the town's stores. A block the stores don't have stops the catch-up for that work, and the menders carry on
 * from there as they always do, so nothing is ever raised free and nothing is lost. A player who comes back finds the
 * new house standing, or half up in its scaffolding, and the stockpile lighter by what it cost.
 *
 * <p>The rules are the simulation layer's: Annal's building pack ({@code libs/annal/crates/annal-std-building}) holds
 * them. On a server running the save-local Annal adapter, Annal decides ({@link AnnalGrowth}, #3353): these books stand
 * down, each work carries the steps Annal laid for it ({@link TownBuilds.Work#due}), and this class only sets them in
 * the world on load. Elsewhere these books run the same rules (works in the order chosen, one item a step, a short item
 * stalls only its own work).
 */
final class AwayGrowth {
    /** How often an unloaded town's builders are paid their steps, and how many (ticks; steps). */
    static final int AWAY_EVERY = 1200, STEPS_PER_MINUTE = 48;
    /** How often an unloaded town chooses (ticks). */
    static final int CHOOSE_EVERY = 6000;
    /** The most steps a town can be owed: seven days of building, Annal's fine window (decision 12). The stores bound it
     *  long before that, and the catch-up spends it {@link #PER_PASS} steps at a time. */
    static final int OWED_CAP = STEPS_PER_MINUTE * 60 * 24 * 7;
    /** Steps set in the world per catch-up pass, so a town coming back into sight never hitches the server. */
    static final int PER_PASS = 96;

    private AwayGrowth() {
    }

    /** A town whose hall is loaded: it is seen now, and its tally is what its stores hold (refreshed once a minute). */
    static boolean seen(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, long now) {
        boolean first = t.seen < 0;
        t.seen = now;
        if (!first && now % AWAY_EVERY != 0) return false;
        t.tally.clear();
        t.tally.putAll(TownGrowth.stores(level, t, town.hall()));
        return true;
    }

    /** One minute of a town nobody is near; true when its books changed. */
    static boolean away(ServerLevel level, TownBuilds book, TownBuilds.Town t, CommonsTowns.View town, long now) {
        if (t.seen < 0 || now % AWAY_EVERY != 0) return false; // never seen: founded when its chunk loads
        if (AnnalGrowth.on()) return false; // Annal keeps the books (AnnalGrowth)
        boolean changed = false;
        if (t.activeWorks() != 0 || t.awayPick != null) {
            int was = t.owed;
            t.owed = Math.min(OWED_CAP, t.owed + STEPS_PER_MINUTE);
            changed = t.owed != was;
        }
        if (now % CHOOSE_EVERY == 0 && t.awayPick == null
                && !com.cybersicilian.exile_command.compat.CommonsBuilding.directed(level, town.id()))
            changed |= choose(level, book, t, town, now);
        return changed;
    }

    /** An away town's growth choice, paid from its tally; true when it chose. */
    static boolean choose(ServerLevel level, TownBuilds book, TownBuilds.Town t, CommonsTowns.View town, long now) {
        Blueprints bps = Blueprints.INSTANCE;
        if (t.layout == null) return false;
        Optional<Blueprints.Layout> layout = bps.layout(t.layout);
        if (layout.isEmpty()) return false;
        Map<Item, Integer> claims = TownGrowth.workClaims(level, t);
        VillageGrowth.Purse purse = (stage, afterClaims) -> TownGrowth.lacking(level, stage, t.tally,
                afterClaims ? claims : Map.of()).isEmpty();
        SplittableRandom rng = new SplittableRandom(now ^ town.id().getMostSignificantBits());
        Optional<VillageGrowth.Candidate> c = VillageGrowth.evaluate(t.growth, layout.get().growth(), bps.upTo(town.act()),
                t.buildings(), t.activeWorks(), TownGrowth.needs(level, t, town), purse, now, rng);
        if (c.isEmpty()) return false;
        spend(level, t, c.get().stage());
        if (c.get().upgrade()) {
            TownBuilds.Site s = t.sites.get(c.get().building());
            if (s != null && s.complete) book.upgrade(t, s);
            return true;
        }
        VillageGrowth.Stage st = c.get().stage();
        t.awayPick = new VillageGrowth.Pending(st.blueprint(), st.variant(), st.stage(), null);
        return true;
    }

    /** Takes a chosen stage's cost off the tally, so the next away choice can't spend it again. */
    private static void spend(ServerLevel level, TownBuilds.Town t, VillageGrowth.Stage stage) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(stage.blueprint());
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(stage.variant()));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(stage.stage()));
        if (st.isEmpty()) return;
        Fittings.steps(level, bp.get(), v.get(), st.get()).ifPresent(steps -> steps.cost().forEach((item, n) ->
                t.tally.computeIfPresent(BuiltInRegistries.ITEM.getKey(item), (k, have) -> Math.max(0, have - n))));
    }

    /**
     * Sites the building a town chose while away, now its ground is loaded; true when it was sited or given up. A pick
     * with no room is struck as a loaded town's would be.
     */
    static boolean site(ServerLevel level, TownBuilds book, TownBuilds.Town t, CommonsTowns.View town, long now) {
        VillageGrowth.Pending p = t.awayPick;
        if (p == null) return false;
        t.awayPick = null;
        int due = t.awayDue;
        t.awayDue = 0;
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(p.blueprint());
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(p.variant()));
        if (v.isEmpty()) return true;
        Optional<Sites.Placement> at = Sites.find(level, town, bp.get(), v.get(), t.sites.values());
        if (at.isEmpty()) {
            t.growth.struck(p.blueprint(), now);
            return true;
        }
        t.growth.placed(p.blueprint());
        TownBuilds.Site s = book.start(t, bp.get().id(), v.get().name(), at.get().origin(), at.get().rotation());
        TownBuilds.Work w = t.works.get(s.id);
        if (w != null) w.due = due; // the steps Annal laid for it while nobody was near
        return true;
    }

    /**
     * One catch-up pass for a town back in sight: up to {@link #PER_PASS} steps set in the world, each paid from the
     * stores round the hall. The steps are the town's {@code owed} on the Java books, spent on its works in order, or,
     * with Annal deciding, each work's own {@code due}; there the ground work (cuts and fills) is the site's making
     * ready and counts against the pass only, as Annal counts a stage's blueprint steps. True when anything changed.
     */
    static boolean catchUp(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground) {
        boolean annal = AnnalGrowth.on();
        if (annal ? t.works.values().stream().noneMatch(w -> w.due > 0 && !w.policy.paused()) : t.owed <= 0) return false;
        int pass = PER_PASS, owed = annal ? 0 : t.owed, spent = 0;
        PlanBook plans = PlanBook.get(level);
        for (TownBuilds.Work w : t.queue()) {
            if (pass <= 0) break;
            if (w.policy.paused()) continue;
            int[] left = {pass, annal ? w.due : owed};
            if (left[1] <= 0) continue;
            boolean done = lay(level, t, town, ground, plans, w, left, !annal);
            int used = (annal ? w.due : owed) - left[1];
            spent += pass - left[0];
            pass = left[0];
            if (annal) w.due -= used;
            else owed -= used;
            if (done) t.works.remove(w.site);
        }
        if (!annal) {
            // Owed steps nothing could use (every work waits on the stores or a mender) are kept, not lost; but a town
            // with nothing under way has none to keep.
            t.owed = owed;
            if (t.works.isEmpty() && t.awayPick == null) t.owed = 0;
            return spent > 0 || t.owed == 0;
        }
        return spent > 0;
    }

    /**
     * Sets one work's steps in the world within its budgets: {@code left[0]} the pass's, {@code left[1]} the steps it may
     * have, which ground work draws on too when {@code groundCounts}. True when its stage now stands (finished here).
     */
    private static boolean lay(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground,
                               PlanBook plans, TownBuilds.Work w, int[] left, boolean groundCounts) {
        TownBuilds.Site site = t.sites.get(w.site);
        if (site == null || !level.isLoaded(site.origin)) return false;
        Optional<BuildWork.Job> job = BuildWork.job(level, site, w);
        if (job.isEmpty()) return false; // the live pass drops it
        if (!w.grounded) {
            Optional<BuildWork.Earthworks> e = BuildWork.earthworks(level, site, job.get(), ground);
            if (e.isEmpty()) return false;
            boolean done = true;
            for (BlockPos p : e.get().cuts()) {
                if (left[0] <= 0 || groundCounts && left[1] <= 0) { done = false; break; }
                if (plans.at(p).isPresent() || plans.clearing(p)) { done = false; continue; }
                takeDown(level, town.hall(), p);
                spend(left, groundCounts);
            }
            for (BlockPos p : e.get().fills()) {
                if (left[0] <= 0 || groundCounts && left[1] <= 0) { done = false; break; }
                if (plans.at(p).isPresent()) { done = false; continue; }
                if (CoreStores.take(level, town.hall(), TownGrowth.STORES, s -> s.is(Items.DIRT), 1).isEmpty()) { done = false; break; }
                level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                spend(left, groundCounts);
            }
            if (!done || left[0] <= 0 || left[1] <= 0) return false;
            w.grounded = true;
            w.skipped += e.get().stuck();
        }
        List<StageSteps.Step> steps = job.get().steps();
        while (left[0] > 0 && left[1] > 0 && w.cursor < steps.size()) {
            StageSteps.Step step = steps.get(w.cursor);
            BlockPos pos = step.rel();
            if (!level.isLoaded(pos) || plans.at(pos).isPresent() || plans.clearing(pos)) break; // a mender has it
            BlockState now = level.getBlockState(pos), want = step.state();
            if (want.isAir()) {
                if (!now.isAir() && PlanBook.clearable(level, pos, now)) takeDown(level, town.hall(), pos);
            } else if (!now.is(want.getBlock())) {
                if (!now.canBeReplaced()) {
                    if (!PlanBook.clearable(level, pos, now)) {
                        w.skipped++;
                        w.cursor++;
                        continue;
                    }
                    takeDown(level, town.hall(), pos);
                }
                Item cost = step.cost();
                if (cost != Items.AIR && t.supply.count(cost) > 0) {
                    if (!ConstructionSupply.spend(level, t, cost, () -> level.setBlock(pos, want, Block.UPDATE_ALL))) break;
                } else {
                    ItemStack drawn = cost == Items.AIR ? ItemStack.EMPTY
                            : CoreStores.take(level, town.hall(), TownGrowth.STORES, s -> s.is(cost), 1);
                    if (cost != Items.AIR && drawn.isEmpty()) break;
                    if (!level.setBlock(pos, want, Block.UPDATE_ALL)) {
                        if (!drawn.isEmpty()) {
                            ItemStack rest = CoreStores.put(level, town.hall(), TownGrowth.STORES, drawn);
                            if (!rest.isEmpty()) Block.popResource(level, town.hall(), rest);
                        }
                        break;
                    }
                }
            }
            w.cursor++;
            spend(left, true);
        }
        if (w.cursor < steps.size() || !w.outstanding.isEmpty()) return false;
        BuildWork.finish(site, w, job.get());
        site.unchalked = !Fittings.chalk(level, site, job.get());
        Scaffolds.strike(level, w);
        t.growth.finished();
        return true;
    }

    private static void spend(int[] left, boolean counts) {
        left[0]--;
        if (counts) left[1]--;
    }

    /** Takes a block down into the stores round the hall, as a mender would. */
    private static void takeDown(ServerLevel level, BlockPos hall, BlockPos pos) {
        BlockState was = level.getBlockState(pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Item item = was.getBlock().asItem();
        if (item != Items.AIR) CoreStores.put(level, hall, TownGrowth.STORES, new ItemStack(item));
    }
}
