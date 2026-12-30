package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.BuildQueue.Mode;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.GapBook.Gap;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * An idle builder hears the call from their whole town. Other plans and repairs remain local. The planner
 * identifies its own pieces by position and issue tick, never by proximity to a house or the block's cost.
 */
public final class BuilderDispatch {
    private BuilderDispatch() {}

    private record Job(UUID town, TownBuilds.Work work) {}
    private record Board(long tick, Map<Long, Job> jobs, Map<UUID, List<Gap>> lots, java.util.Set<UUID> priority) {}
    private static final Map<PlanBook, Board> BOARDS = new WeakHashMap<>();

    public static void restore(ServerLevel level, PlanBook plans) {
        for (var town : TownBuilds.get(level).towns().values()) {
            for (var work : town.works.values()) if (work.policy.paused()) refresh(plans, work);
        }
    }

    static void refresh(PlanBook plans, TownBuilds.Work work) {
        BOARDS.remove(plans);
        for (long pos : work.issued.keySet()) {
            plans.at(BlockPos.of(pos)).filter(g -> ConstructionSupply.issued(work, g))
                    .ifPresent(g -> plans.hold(g, work.policy.paused()));
        }
    }

    /** One index for all citizens looking for work in this tick. No chunk queries while indexing the book. */
    private static Board board(ServerLevel level, PlanBook plans) {
        Board old = BOARDS.get(plans);
        if (old != null && old.tick == level.getGameTime()) return old;
        Board b = new Board(level.getGameTime(), new HashMap<>(), new HashMap<>(), new java.util.HashSet<>());
        TownBuilds.get(level).towns().forEach((id, town) -> {
            for (var work : town.works.values()) {
                if (work.policy.paused()) continue;
                for (long pos : work.issued.keySet()) {
                    Gap g = plans.at(BlockPos.of(pos)).orElse(null);
                    if (g == null || !ConstructionSupply.issued(work, g) || plans.drawer(g.pos()).isPresent()) continue;
                    b.jobs.put(pos, new Job(id, work));
                    if (work.policy.mode() == Mode.FIRST) b.priority.add(id);
                    b.lots.computeIfAbsent(id, ignored -> new ArrayList<>()).add(g);
                }
            }
        });
        BOARDS.put(plans, b);
        return b;
    }

    public record Search(List<Gap> gaps, Optional<CommonsRoles.Home> home) {
        /** First use a nearby store, then the town's central stores and remote store points counted on its bill. */
        public Optional<BlockPos> locate(ServerLevel level, Gap gap) {
            return locate(level, gap, false);
        }

        public Optional<BlockPos> locate(ServerLevel level, Gap gap, boolean fixed) {
            if (fixed && home.isPresent()) {
                var h = home.get();
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> accepts =
                        stack -> stack.is(gap.cost()) && stack.getComponentsPatch().isEmpty();
                var local = CoreStores.source(level, h.hall(), TownGrowth.STORES, accepts);
                if (local.isPresent()) return local;
                var town = TownBuilds.get(level).existing(h.town());
                if (town.isPresent()) for (var spot : SitePoints.of(town.get(), SitePoints.STORES)) {
                    if (!level.isLoaded(spot.pos())) continue;
                    var at = CoreStores.source(level, spot.pos(), 0, accepts);
                    if (at.isPresent()) return at;
                }
                return Optional.empty();
            }
            var close = CoreStores.locate(level, GapBook.storesCentre(gap.pos()), GapBook.STORES, stack -> stack.is(gap.cost()));
            if (close.isPresent() || home.isEmpty()) return close;
            var h = home.get();
            var job = board(level, PlanBook.get(level)).jobs.get(gap.pos().asLong());
            if (job == null || !h.town().equals(job.town)) return Optional.empty();
            if (level.isLoaded(h.hall())) {
                var hall = CoreStores.locate(level, h.hall(), TownGrowth.STORES, stack -> stack.is(gap.cost()));
                if (hall.isPresent()) return hall;
            }
            var town = TownBuilds.get(level).existing(h.town());
            if (town.isEmpty()) return Optional.empty();
            for (var spot : SitePoints.of(town.get(), SitePoints.STORES)) {
                if (!level.isLoaded(spot.pos())) continue;
                var at = CoreStores.locate(level, spot.pos(), 0, stack -> stack.is(gap.cost()));
                if (at.isPresent()) return at;
            }
            return Optional.empty();
        }
    }

    /** Default civilian routines yield only for a Build First order in the resident's own town. */
    public static boolean called(ServerLevel level, PathfinderMob mob) {
        if (!ModList.get().isLoaded("exile_commons") || !CommonsRoles.isTownsperson(mob)
                || CommonsRoles.profession(mob).isPresent()) return false;
        var plans = PlanBook.get(level);
        if (plans.size() == 0) return false;
        var b = board(level, plans);
        if (b.priority.isEmpty()) return false;
        var home = CommonsRoles.builderHome(level, mob);
        return home.isPresent() && b.priority.contains(home.get().town())
                && CommonsBuilding.helpers(level, home.get().town()).contains(mob.getUUID());
    }

    /** Keep a volunteer on their own town's issued work. Do not rescan residents for every gap. */
    public static boolean first(ServerLevel level, UUID home, Gap gap) {
        var job = board(level, PlanBook.get(level)).jobs.get(gap.pos().asLong());
        return job != null && job.town.equals(home) && job.work.policy.mode() == Mode.FIRST
                && ConstructionSupply.issued(job.work, gap);
    }

    public static boolean belongs(ServerLevel level, UUID home, Gap gap) {
        var job = board(level, PlanBook.get(level)).jobs.get(gap.pos().asLong());
        return job != null && job.town.equals(home) && !job.work.policy.paused() && ConstructionSupply.issued(job.work, gap);
    }

    public static Search seek(ServerLevel level, GapBook from, PathfinderMob mob, int radius) {
        BlockPos here = mob.blockPosition();
        List<Gap> gaps = from.within(here, radius);
        gaps.removeIf(g -> !level.isLoaded(g.pos()));
        if (!(from instanceof PlanBook plans) || !ModList.get().isLoaded("exile_commons"))
            return new Search(gaps, Optional.empty());
        var home = CommonsRoles.builderHome(level, mob);
        if (home.isEmpty()) return new Search(sites(level, plans, here, gaps, null), home);
        return new Search(sites(level, plans, here, gaps, home.get().town()), home);
    }

    static List<Gap> sites(ServerLevel level, PlanBook plans, BlockPos here, List<Gap> nearby, UUID town) {
        var b = board(level, plans);
        var all = new ArrayList<Gap>();
        // Hired builders take nearby work only. Residents answer their own town across its loaded land.
        for (Gap g : nearby) if ((town == null || !b.jobs.containsKey(g.pos().asLong()))
                && plans.active(g) && level.isLoaded(g.pos())) all.add(g);
        if (town != null) for (Gap g : b.lots.getOrDefault(town, List.of()))
            if (plans.active(g) && level.isLoaded(g.pos())) all.add(g);
        all.sort(Comparator.comparing((Gap g) -> {
            var job = b.jobs.get(g.pos().asLong());
            return job == null ? Mode.NORMAL : job.work.policy.mode();
        }).thenComparingDouble(g -> g.pos().distSqr(here)).thenComparing(Gap::pos));
        return all;
    }
}
