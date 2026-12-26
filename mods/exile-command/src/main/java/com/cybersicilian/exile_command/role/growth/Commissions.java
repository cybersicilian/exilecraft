package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsJobs;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_core.world.gen.WayworksTowns;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Buildings by outline (docs/commissions.md; Ian, 2026-12-18): from the post's view a keeper draws a rectangle on the
 * town's ground and the town decides what goes up there. The kind comes from who wants a workplace and how skilled they
 * are ({@link Commission#choose} over {@link CommonsJobs#demand}), the materials from what the stores hold most of
 * ({@link Dressing}), and Wayworks plans and furnishes the building to fit ({@link WayworksTowns#building}). The plan
 * is kept as a blueprint of the town's ({@link TownTemplates#commission}) and stamped on the outline, so the same
 * builders raise it from the stores as they raise any site, and its bill is the site's ({@code WorksBook}).
 *
 * <p>Planning runs beside the game and takes a few seconds, so an order waits here ({@link #tick}) until the plan is
 * in. On a host without the planner the order falls back to the pack's own template of that kind when one fits the
 * outline, and is refused otherwise.
 */
public final class Commissions {
    private Commissions() {}

    /**
     * The kinds an outline can become, by Wayworks' own trade ids: each trade's workplace. Listed homes first, so a
     * town that wants nothing gets a cottage. Sizes are the ground the walls take; eaves and a porch may overhang.
     */
    public static final List<Commission.Kind> KINDS = List.of(
            new Commission.Kind("cottage", List.of(), true, false, 9, 9),
            new Commission.Kind("farmhouse", List.of("farmer", "shepherd", "gardener", "fisher", "hunter"), false, false, 9, 9),
            new Commission.Kind("smithy", List.of("smith", "toolsmith", "armorer", "weaponsmith"), false, false, 9, 9),
            new Commission.Kind("workshop", List.of("builder", "mason", "tailor", "fletcher", "dyer", "glassblower", "mechanic",
                    "woodcutter", "miner", "collier"), false, false, 9, 9),
            new Commission.Kind("bakehouse", List.of("cook", "butcher", "salter", "preserver"), false, false, 9, 9),
            new Commission.Kind("school", List.of("scribe", "cartographer", "bookbinder"), false, false, 9, 9),
            new Commission.Kind("shrine", List.of("cleric"), false, false, 9, 9),
            new Commission.Kind("inn", List.of("brewer"), false, false, 11, 9),
            new Commission.Kind("storehouse", List.of(), false, true, 11, 9));

    /** The plan sizes Wayworks raises (its town_net WIDTHS and DEPTHS, from the smallest it builds whole). */
    static final int[] WIDTHS = {9, 11, 13}, DEPTHS = {9, 11};
    /** The smallest and largest side an outline may have. */
    public static final int LEAST = 9, MOST = 24;
    /** Ticks a plan may take before the order is given up. */
    static final int PATIENCE = 20 * 120;
    /** The pack's own templates that stand in for a kind where the planner is not running. */
    private static final Map<String, String> STAND_INS = Map.of("cottage", "stamp/cottage", "smithy", "stamp/smithy",
            "storehouse", "stamp/storehouse", "bakehouse", "stamp/mill");

    /** The kind a trade works in; empty for a trade with no building of its own. */
    public static Optional<Commission.Kind> kindOf(String trade) {
        return KINDS.stream().filter(k -> k.trades().contains(trade)).findFirst();
    }

    /** How an order went, as its why-line names it ({@code commission.exile_command.<id>}). */
    public enum Reply {
        PLANNING, RAISED, NO_TOWN, TOO_SMALL, TOO_BIG, BUSY, NO_PLANNER, NO_GROUND, FAILED;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** An order waiting on its plan. */
    private record Pending(UUID town, UUID player, int cx, int cz, int turns, Commission.Pick pick, int width, int depth,
                           String tradition, long seed, String dress, long since) {}

    /** What became of an order once its plan came in (or didn't): for the player who drew it. */
    public record Outcome(UUID player, Reply reply, String kind, String trade) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /**
     * Takes an outline between two ground corners, its door on the side {@code turns} quarters clockwise of north. The
     * reply is {@link Reply#PLANNING} when Wayworks has it, {@link Reply#RAISED} when a stand-in was stamped at once.
     */
    public static Outcome order(ServerLevel level, UUID player, CommonsTowns.View town, BlockPos a, BlockPos b, int turns) {
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ());
        int w = Math.abs(a.getX() - b.getX()) + 1, d = Math.abs(a.getZ() - b.getZ()) + 1;
        boolean quarter = Math.floorMod(turns, 2) == 1;
        int planW = quarter ? d : w, planD = quarter ? w : d;   // the plan's width runs along its door side
        if (w > MOST || d > MOST) return new Outcome(player, Reply.TOO_BIG, "", "");
        if (PENDING.containsKey(town.id())) return new Outcome(player, Reply.BUSY, "", "");
        Optional<int[]> size = Commission.fit(planW, planD, WIDTHS, DEPTHS);
        Commission.Demand demand = CommonsJobs.demand(level, town.hall(), town.needs().bedroomsShort(), CommonsTowns.storesFull(town.id()));
        Optional<Commission.Pick> pick = size.flatMap(s -> Commission.choose(KINDS, demand, s[0], s[1]));
        if (pick.isEmpty()) return new Outcome(player, Reply.TOO_SMALL, "", "");
        int cx = x0 + w / 2, cz = z0 + d / 2;
        String kind = pick.get().kind().id();
        if (!WayworksTowns.plansBuildings()) {
            Optional<Stamps.Template> standIn = Optional.ofNullable(STAND_INS.get(kind))
                    .flatMap(id -> Stamps.template(level, town, ExileCommand.id(id)))
                    .filter(t -> t.footprint(turns)[0] <= w && t.footprint(turns)[1] <= d);
            if (standIn.isEmpty()) return new Outcome(player, Reply.NO_PLANNER, kind, pick.get().trade());
            boolean stood = Stamps.stamp(level, town, standIn.get(), cx, cz, turns).isPresent();
            return new Outcome(player, stood ? Reply.RAISED : Reply.NO_GROUND, kind, pick.get().trade());
        }
        TownBuilds.Town builds = TownBuilds.get(level).town(town.id());
        Map<ResourceLocation, Long> stock = TownGrowth.physicalStores(level, builds, town.hall());
        String dress = Dressing.roles(Commission.dress(Dressing.families(stock)), stock);
        String tradition = WayworksTowns.tradition(level, town.hall().getX(), town.hall().getZ());
        long seed = WayworksTowns.seed(level.getSeed(), cx, cz);
        Pending p = new Pending(town.id(), player, cx, cz, turns, pick.get(), size.get()[0], size.get()[1], tradition, seed, dress, level.getGameTime());
        PENDING.put(town.id(), p);
        ask(p, 0);
        return new Outcome(player, Reply.PLANNING, kind, pick.get().trade());
    }

    private static Optional<ResourceLocation> ask(Pending p, long wait) {
        return WayworksTowns.building(p.pick().kind().id(), p.tradition(), p.width(), p.depth(), p.seed(), p.dress(), wait);
    }

    /**
     * Once a second: orders whose plan is in are stamped on their outline; one that waited past {@link #PATIENCE}, or
     * whose town is gone, is given up. Each ending is handed to {@code tell} for the player who drew it.
     */
    public static void tick(ServerLevel level, java.util.function.Consumer<Outcome> tell) {
        if (PENDING.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<Pending> it = PENDING.values().iterator(); it.hasNext();) {
            Pending p = it.next();
            Optional<CommonsTowns.View> town = CommonsTowns.in(level).stream().filter(t -> t.id().equals(p.town())).findFirst();
            if (town.isEmpty()) continue;                     // another dimension's town: its own level's tick ends it
            String kind = p.pick().kind().id(), trade = p.pick().trade();
            Optional<ResourceLocation> plan = ask(p, 0);
            if (plan.isEmpty()) {
                if (now - p.since() > PATIENCE || now < p.since()) {
                    it.remove();
                    tell.accept(new Outcome(p.player(), Reply.FAILED, kind, trade));
                }
                continue;
            }
            it.remove();
            tell.accept(new Outcome(p.player(), raise(level, town.get(), p, plan.get()) ? Reply.RAISED : Reply.NO_GROUND, kind, trade));
        }
    }

    /** Keeps the plan as the town's blueprint and stamps it centred on the outline; false when it can't stand there. */
    private static boolean raise(ServerLevel level, CommonsTowns.View town, Pending p, ResourceLocation plan) {
        Optional<StructureTemplate> template = level.getStructureManager().get(plan);
        if (template.isEmpty()) return false;
        Vec3i size = template.get().getSize();
        Commission.Kind kind = p.pick().kind();
        Blueprint bp = TownTemplates.get(level).commission(town.id(), plan, new BlockPos(size), Math.min(town.act(), 9), kind.id(),
                kind.trades(), kind.trades().isEmpty() ? Optional.empty() : workSpot(level, plan));
        Blueprint.Variant v = bp.variants().get(0);
        return Stamps.stamp(level, town, new Stamps.Template(bp, v, v.stages().get(0)), p.cx(), p.cz(), p.turns()).isPresent();
    }

    /**
     * Where the building's tradesperson stands (plan coordinates): the open spot on its ground floor nearest the middle
     * that has a floor under it, headroom over it and room beside it for a station, so {@link Fittings} can set the
     * trade's station and crates there.
     */
    static Optional<BlockPos> workSpot(ServerLevel level, ResourceLocation plan) {
        Optional<StageSteps.Steps> steps = StageSteps.of(level, plan);
        if (steps.isEmpty()) return Optional.empty();
        Map<BlockPos, BlockState> cells = new HashMap<>();
        int maxX = 0, maxZ = 0;
        for (StageSteps.Step s : steps.get().steps()) {
            cells.put(s.rel(), s.state());
            maxX = Math.max(maxX, s.rel().getX());
            maxZ = Math.max(maxZ, s.rel().getZ());
        }
        BlockPos mid = new BlockPos(maxX / 2, 1, maxZ / 2), best = null;
        for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
            BlockPos at = e.getKey();
            if (at.getY() != 1 || !e.getValue().isAir() || !open(cells, at.above()) || !solid(cells, at.below())) continue;
            int beside = 0;
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (open(cells, at.relative(dir)) && solid(cells, at.relative(dir).below())) beside++;
            }
            if (beside >= 3 && (best == null || at.distSqr(mid) < best.distSqr(mid))) best = at;
        }
        return Optional.ofNullable(best);
    }

    private static boolean open(Map<BlockPos, BlockState> cells, BlockPos at) {
        BlockState s = cells.get(at);
        return s != null && s.isAir();
    }

    private static boolean solid(Map<BlockPos, BlockState> cells, BlockPos at) {
        BlockState s = cells.get(at);
        return s != null && s.blocksMotion();
    }
}
