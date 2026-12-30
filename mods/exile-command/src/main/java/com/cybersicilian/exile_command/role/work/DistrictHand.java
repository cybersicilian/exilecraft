package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile.rules.work.goal.GoalPick;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * A district hand (docs/plans/districts.md § 5): in the work phase a townsperson whose trade has a district in town
 * works the nearest one with work, with the kind's tool taken from a container standing on its ground. The tool wears
 * a point a stroke, as a player's would, and a broken one sends the hand back for the next; with none they wait (the
 * table's "no axe"). Each kind is a {@link Craft}: woodlots (D2, #2444, {@link Felling}), fields (D3, #2445,
 * {@link Farming}), open pits (D1, #2443, {@link Mining}), pastures (D7, #2449, {@link Herding}), roads (D4, #2446,
 * {@link Paving}), fisheries ({@link Fishing}) and gardens ({@link Gardening}). What is worked lies loose or goes in the district's out crate, and haulers carry it to the yard.
 *
 * <p>{@link Hand} gives it the {@link WorkGoal} it chose (#2508): the goal's handler names the kind, its tool category
 * picks the best tool in the toolbox, its {@code max_per_place} skips a district already full, its action ticks set
 * the stroke pace and its stuck delay the walk's recovery (a fresh path, then a hop; then the job is dropped).
 */
public final class DistrictHand extends Work {
    /** What a kind of district is worked with, and its planner. */
    record Craft(String trade, String fallback, Predicate<ItemStack> tool, Planner planner) {
        String skill() { return CommonsRoles.workSkill(trade, fallback); }
    }

    @FunctionalInterface
    interface Planner {
        Optional<DistrictJob> next(ServerLevel level, Districts.District d, int tradeLevel, BlockPos from, BlockPos stores);
    }

    /** Each kind's tool, as the item tag {@code exile_command:district_tools/<kind>} lists it (data, #2466). */
    static Predicate<ItemStack> tool(DistrictKind kind) {
        net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag = ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_command", "district_tools/" + kind.id()));
        return s -> s.is(tag) && WorkGoals.usable(s, kind);
    }

    static final Map<DistrictKind, Craft> CRAFTS = Map.of(
            DistrictKind.WOODLOT, new Craft("woodcutter", "logging", tool(DistrictKind.WOODLOT), Felling::next),
            DistrictKind.FIELD, new Craft("farmer", "farming", tool(DistrictKind.FIELD), (level, d, lvl, from, stores) -> Farming.next(level, d, from)),
            DistrictKind.MINE, new Craft("miner", "mining", tool(DistrictKind.MINE), (level, d, lvl, from, stores) -> Mining.next(level, d, stores)),
            DistrictKind.PASTURE, new Craft("shepherd", "husbandry", tool(DistrictKind.PASTURE), (level, d, lvl, from, stores) -> Herding.next(level, d, stores, from)),
            DistrictKind.ROAD, new Craft("mason", "construction", tool(DistrictKind.ROAD), (level, d, lvl, from, stores) -> Paving.next(level, d, stores)),
            DistrictKind.FISHERY, new Craft("fisher", "fishing", tool(DistrictKind.FISHERY), (level, d, lvl, from, stores) -> Fishing.next(level, d, lvl, from)),
            DistrictKind.GARDEN, new Craft("gardener", "gardening", tool(DistrictKind.GARDEN), (level, d, lvl, from, stores) -> Gardening.next(level, d, from)),
            DistrictKind.HUNTING_GROUND, new Craft("hunter", "hunting", tool(DistrictKind.HUNTING_GROUND), (level, d, lvl, from, stores) -> Hunting.next(level, d, lvl, from)));
    static final Map<String, DistrictKind> TRADES = CRAFTS.entrySet().stream()
            .collect(java.util.stream.Collectors.toUnmodifiableMap(e -> e.getValue().trade(), Map.Entry::getKey));
    /** A default stroke uses the same level curve as a data-defined one. */
    static final int STROKE = 14;
    /** A district with nothing to do is looked at again after this many ticks, not every second. */
    static final int RESCAN = 100;
    /** Unfinished leftovers (stumps waiting for a sapling) kept, at most. */
    static final int LATER = 16;

    private Task task = Task.WORKING, idle = Task.IDLE;
    @Nullable private DistrictJob job;
    @Nullable private Craft craft;
    /** The goal chosen for this find (#2508), and the tool it takes, as the best rank the toolbox held. */
    @Nullable private WorkGoal goal;
    private Predicate<ItemStack> tool = s -> false;
    private Predicate<ItemStack> pick = s -> false;
    /** The district the job is on, and its town's hall: where the job's work is tallied (D10). */
    @Nullable private Districts.District district;
    @Nullable private BlockPos hall;
    @Nullable private BlockPos toolbox;
    @Nullable private Harvest harvest;
    private boolean borrowed, communal, returning;
    private ItemStack returningTool = ItemStack.EMPTY;
    private final ArrayDeque<DistrictJob> later = new ArrayDeque<>();
    private long quietUntil;
    private int wait;
    /** Whether the job in hand has done any work: one that did none (all it found was out of reach) rests the hand. */
    private boolean worked, onRota, byHand;
    private int progress;

    @Override public int finished() { return progress; }
    @Nullable private CrewSupply supply;

    /** The goal caps can allow two cutters in a woodlot. Keep their trees and the miners' batches disjoint. */
    private static final Map<DistrictHand, Districts.District> CUTS = new java.util.WeakHashMap<>();

    static boolean claimed(Districts.District lot, BlockPos stump) {
        for (var hand : CUTS.keySet()) {
            if (hand.district == lot && hand.mob.isAlive() && !hand.mob.isRemoved()
                    && (hand.job instanceof Felling.Job f && f.stump.equals(stump)
                    || hand.job instanceof Planting p && p.stump.equals(stump))) return true;
        }
        return false;
    }

    static java.util.Set<Long> digging(Districts.District mine) {
        java.util.Set<Long> busy = new java.util.HashSet<>();
        for (var hand : CUTS.keySet()) {
            if (hand.district == mine && hand.job instanceof Mining.Pit pit && hand.mob.isAlive()
                    && !hand.mob.isRemoved()) pit.reserve(busy);
        }
        return busy;
    }

    void rotate(WorkGoal goal, CrewSupply supply) {
        this.goal = goal;
        this.supply = supply;
        onRota = true;
    }

    private Optional<DistrictJob> woodlot(ServerLevel level, Districts.District lot, int skill, BlockPos stores) {
        if (supply == null) return Optional.empty();
        if (supply.fibre()) {
            var cut = FibreCut.next(level, lot, mob.blockPosition());
            if (cut.isPresent()) return cut;
        }
        return supply.timber().gather()
                ? Felling.next(level, lot, skill, mob.blockPosition(), stores, supply.species()) : Optional.empty();
    }

    public DistrictHand(PathfinderMob mob) {
        super(mob);
    }

    /** The goal the next {@link #find} works; null keeps the trade's own district with its kind's tool. */
    void use(@Nullable WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    /**
     * Where a district hand hired onto {@code target} is paid from (#2465): beside the district's in crate (a Work Crate
     * chalked "in" on its ground), else beside the ground clicked, where they wait unpaid until one stands. Empty when
     * {@code target} is no district a hand can work.
     */
    public static Optional<BlockPos> hiring(ServerLevel level, BlockPos target) {
        if (!ModList.get().isLoaded("exile_commons")) return Optional.empty();
        Optional<Districts.District> d = CommonsDistricts.at(level, target);
        if (d.isEmpty() || !CRAFTS.containsKey(d.get().kind)) return Optional.empty();
        BlockPos[] crate = {null};
        d.get().cells.forEach((x, z) -> {
            if (crate[0] != null || !level.hasChunkAt(new BlockPos(x, 0, z))) return;
            BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
            if (com.cybersicilian.exile_command.compat.CoreWork.loaded() && com.cybersicilian.exile_command.compat.CoreWork.isInCrate(level, p)) crate[0] = p;
        });
        return Optional.of(crate[0] != null ? crate[0].above() : target.immutable());
    }

    /** The district a hired hand was put on (a WORK order on its ground), if they are one. */
    Optional<Districts.District> hiredOn(ServerLevel level) {
        return com.cybersicilian.exile_command.role.Roles.station(mob).flatMap(spot -> CommonsDistricts.at(level, spot))
                .filter(d -> CRAFTS.containsKey(d.kind));
    }

    @Override
    public boolean find() {
        if (!ModList.get().isLoaded("exile_commons")) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        Optional<Districts.District> hired = hiredOn(level);
        if (hired.isPresent()) {      // paid before the day's work, as a station hand is
            switch (CommonsRoles.payday(level, mob)) {
                case UNPAID -> {
                    idle = Task.UNPAID;
                    return false;
                }
                case LEFT -> {
                    com.cybersicilian.exile_command.role.Roles.unassign(mob);
                    return false;
                }
                case WORK -> { }
            }
        }
        Optional<DistrictKind> kind = hired.<DistrictKind>map(d -> d.kind)
                .or(() -> goal != null ? goal.districtKind() : CommonsRoles.profession(mob).map(TRADES::get));
        Craft c = kind.map(CRAFTS::get).orElse(null);
        if (c == null) return false;
        for (int n = later.size(); n > 0; n--) {
            DistrictJob j = later.poll();
            if (!j.settled(level)) later.add(j);
        }
        if (level.getGameTime() < quietUntil) return false;
        int tradeLevel = CommonsRoles.level(level, mob, c.skill());
        BlockPos stores = stores(level);
        var crew = hired.isPresent() || !Harvest.shares(kind.get())
                ? Optional.<CommonsRoles.Home>empty() : CommonsRoles.builderHome(level, mob)
                .filter(home -> com.cybersicilian.exile_command.compat.CommonsBuilding.active(level, home.town()));
        BlockPos centre = crew.map(CommonsRoles.Home::hall).orElse(mob.blockPosition());
        List<Districts.District> mine = hired.isPresent() ? List.of(hired.get())
                : CommonsDistricts.all(level, centre, kind.get()).stream()
                        .filter(d -> !d.paused())
                        .sorted(Comparator.comparingInt((Districts.District d) -> d.priority().number)
                                .thenComparingDouble(this::distance).thenComparingInt(d -> d.id)).toList();
        idle = Task.IDLE;
        Predicate<ItemStack> wants = goal != null ? WorkGoals.tool(goal, kind.get()) : c.tool();
        String town = Hand.townKey(level, mob);
        for (Districts.District d : mine) {
            if (d.paused()) continue;
            communal = false;
            if (goal != null && hired.isEmpty() && !GoalPick.room(goal, GoalClaims.at(mob.getUUID(), goal.id(), place(town, d), level.getGameTime()))) continue;
            byHand = false;
            Optional<DistrictJob> found = crew.isPresent() && d.kind == DistrictKind.WOODLOT && !d.plantings().isEmpty()
                    ? Planting.next(level, d, crew.get(), mob.blockPosition()) : Optional.empty();
            // A tool handle needs timber. Do not mow the entire woodlot for bedding before the
            // first tree, or spend every new binding on hinges while the quarry waits for a pick.
            if (found.isEmpty() && onRota && supply != null && d.kind == DistrictKind.WOODLOT
                    && supply.camp().tools() && !supply.camp().knife() && supply.timber().held() == 0
                    && supply.timber().gather()) {
                found = Felling.next(level, d, tradeLevel, mob.blockPosition(), stores, supply.species());
            }
            if (found.isEmpty() && onRota && supply != null && supply.camp().gather())
                found = Windfall.next(level, d, mob.blockPosition(), supply.camp());
            boolean scout = onRota && supply != null && crew.isPresent() && d == mine.getLast();
            if (found.isEmpty() && scout)
                found = Prospecting.nearby(level, crew.get(), d, supply, mob.blockPosition(), tradeLevel, stores, true);
            if (found.isEmpty() && scout && d.kind == DistrictKind.WOODLOT)
                found = CoverCrop.next(level, d, crew.get(), supply);
            Optional<DistrictJob> next = found.isPresent() ? found : onRota && d.kind == DistrictKind.WOODLOT
                    ? woodlot(level, d, tradeLevel, stores)
                    : onRota && d.kind == DistrictKind.MINE ? Mining.next(level, d, stores, supply)
                    : crew.isPresent() && d.kind == DistrictKind.FIELD ? Farming.next(level, d, mob.blockPosition(), true)
                    : c.planner().next(level, d, tradeLevel, mob.blockPosition(), stores);
            if (next.isEmpty() && scout)
                next = Prospecting.nearby(level, crew.get(), d, supply, mob.blockPosition(), tradeLevel, stores, false);
            if (onRota) DistrictStatus.looked(level, d, next.isPresent());
            if (next.isEmpty()) continue;
            boolean cutting = next.get().cutsFibre();
            byHand = next.get() instanceof Planting || next.get() instanceof CoverCrop
                    || next.get() instanceof Windfall && !cutting && !next.get().wearsTool();
            Predicate<ItemStack> required = cutting ? CampNeeds::cutter : wants;
            boolean armed = byHand || required.test(mob.getMainHandItem()) && (!cutting || mob.getMainHandItem().getCount() == 1);
            Optional<BlockPos> box = Optional.empty();
            var ranks = cutting || goal == null ? List.of(required) : WorkGoals.toolsBestFirst(goal, kind.get());
            for (Predicate<ItemStack> rank : ranks) {
                if (armed || box.isPresent()) break;
                box = DistrictStock.find(level, d, rank, crew.isPresent());
                if (box.isEmpty() && crew.isPresent()) {
                    box = CrewDepot.tool(level, crew.get(), rank);
                    communal = box.isPresent();
                }
                pick = rank;
            }
            if (!armed && box.isEmpty() && cutting) {
                // A loan is transient. Do not mow a finite meadow by hand while a cutter is on the way back.
                if (crew.isPresent() && com.cybersicilian.exile_command.compat.CommonsBuilding.carrying(
                        level, crew.get().town(), CampNeeds::cutter)) continue;
                byHand = armed = true;
            }
            if (!armed && box.isEmpty() && onRota && supply != null && supply.camp().camp()
                    && next.get() instanceof Felling.Job) {
                // The first tree can be punched out in Act 0. A borrowed axe is much faster.
                byHand = armed = true;
            }
            if (!armed && box.isEmpty()) {
                idle = Task.WAITING_FOR_MATERIALS;
                continue;
            }
            job = next.get();
            district = d;
            hall = CommonsRoles.townCenter(level, centre).orElse(null);
            harvest = crew.map(h -> new Harvest(h, DistrictStock.outCrate(level, d))).orElse(null);
            job.harvest = harvest;
            if (job instanceof Felling.Job || job instanceof Planting || job instanceof Mining.Pit) CUTS.put(this, d);
            job.begin(level, mob);
            if (byHand || cutting && !armed) {
                hold(ItemStack.EMPTY);
                if (harvest != null) saveLoad();
            }
            worked = false;
            craft = c;
            tool = byHand ? ignored -> true : required;
            toolbox = box.orElse(null);
            if (goal != null) {
                GoalClaims.hold(mob.getUUID(), goal.id(), town, place(town, d), level.getGameTime());
                stuckAfter(goal.stuckTicks());
            }
            return true;
        }
        quietUntil = level.getGameTime() + RESCAN;
        return false;
    }

    /** A district's key for the goals' caps: its town and its id there. */
    static String place(String town, Districts.District d) {
        return town + "#" + d.id;
    }

    private double distance(Districts.District d) {
        int[] m = d.cells.middle();
        return mob.distanceToSqr(m[0] + 0.5, mob.getY(), m[1] + 0.5);
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        if (returning) return carryHome(level);
        if (district != null && district.paused()) return headHome(level);
        if (job == null || craft == null || !level.hasChunkAt(job.at())) return false;
        if ((harvest != null || CUTS.containsKey(this)) && (hall == null || district == null
                || !CommonsDistricts.all(level, hall, district.kind).contains(district))) return false;
        if (harvest != null && !stillAssigned(level)) return false;
        if (!tool.test(mob.getMainHandItem())) {
            if (toolbox == null || !level.hasChunkAt(toolbox)) return false;
            task = Task.FETCHING;
            if (!walk(toolbox, 2.5)) return !lost();
            ItemStack got = withdraw(level, pick);
            if (got.isEmpty()) got = withdraw(level, tool);
            if (got.isEmpty()) return headHome(level);
            hold(got);
            if (onRota) FieldTrace.record(mob, "borrow", toolbox, got, got.getCount());
            borrowed = true;
            saveLoad();
        }
        boolean foraging = job.cutsFibre() || job instanceof Windfall && byHand;
        task = job instanceof Planting || job instanceof CoverCrop ? Task.REPLANTING : foraging ? Task.FORAGING : Task.WORKING;
        double reach = goal == null ? 3.0 : goal.range();
        if (!walk(job.at(), job instanceof Mining.Pit ? Math.min(reach, 3.5) : reach)) {
            if (!lost()) return true;
            if (onRota) Prospecting.failed(level, district, job.at());
            finish(level);         // the fresh path also failed, so look again later
            job = null;
            quietUntil = level.getGameTime() + RESCAN;
            return false;
        }
        Vec3 c = Vec3.atCenterOf(job.at());
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        if (--wait > 0) return true;
        DistrictJob.Stroke s = job.stroke(level, mob);
        if (s == DistrictJob.Stroke.WALK) return true;      // the target moved: walk on, no stroke spent
        if (s != DistrictJob.Stroke.NONE) {
            worked = true;
            progress++;
            mob.swing(InteractionHand.MAIN_HAND);
            if (!byHand && job.cutsFibre() && CampNeeds.blade(mob.getMainHandItem())) {
                // The part's first use adds damage components. Preserve the worker's original hand on a loan.
                mob.setItemSlot(EquipmentSlot.MAINHAND, CampNeeds.used(mob.getMainHandItem(), 1));
            } else if (!byHand && (job.wearsTool() || job.cutsFibre())) {
                mob.getMainHandItem().hurtAndBreak(1, mob, EquipmentSlot.MAINHAND);
            }
            if (onRota && !byHand && job.cutsFibre()) {
                var after = mob.getMainHandItem();
                FieldTrace.record(mob, after.isEmpty() ? "broken" : "worn", mob.blockPosition(), after, after.getCount());
            }
            if (harvest != null || borrowed) saveLoad();
            String skill = foraging ? "foraging" : job instanceof CoverCrop ? "farming" : craft.skill();
            int base = goal != null && goal.actionTicks() > 0 ? goal.actionTicks() : STROKE;
            if (byHand && job instanceof Felling.Job) base = Math.max(60, 4 * base);
            else if (foraging && byHand || !byHand && !job.wearsTool() && !job.cutsFibre()) base *= 2;
            wait = StationPace.strokeTicks(base, CommonsRoles.level(level, mob, skill));
            CommonsRoles.train(level, mob, skill, 3);
            if (goal != null && district != null) {
                String town = Hand.townKey(level, mob);
                GoalClaims.hold(mob.getUUID(), goal.id(), town, place(town, district), level.getGameTime());
            }
        }
        if (s == DistrictJob.Stroke.MORE && tool.test(mob.getMainHandItem())) return true;
        if (!worked) quietUntil = level.getGameTime() + RESCAN;
        finish(level);
        if (!job.settled(level) && later.size() < LATER) later.add(job);
        job = null;
        return headHome(level);
    }

    private boolean stillAssigned(ServerLevel level) {
        return district != null && harvest != null && com.cybersicilian.exile_command.compat.CommonsBuilding.active(level, harvest.home.town())
                && (goal == null || !CommonsRoles.tasksOff(level, mob).contains(goal.id()));
    }

    private ItemStack withdraw(ServerLevel level, Predicate<ItemStack> wants) {
        if (!communal && harvest != null && (!CoreStores.publicHost(level, toolbox)
                || !district.cells.contains(toolbox.getX(), toolbox.getZ())
                || com.cybersicilian.exile_command.compat.CoreWork.isOutCrate(level, toolbox))) return ItemStack.EMPTY;
        return communal ? CoreStores.borrow(level, toolbox, 0, wants, false)
                : DistrictStock.take(level, toolbox, wants, WorkGoals.better(goal));
    }

    private void saveLoad() {
        receipt(harvest == null ? List.of() : harvest.pack, borrowed, harvest == null ? null : harvest.home.town());
    }

    /** Walk the harvest home. Save the tool separately when showing an armful to passers-by. */
    private boolean headHome(ServerLevel level) {
        if (harvest == null || harvest.pack.isEmpty() && !borrowed) return false;
        returning = true;
        task = Task.HAULING;
        if (borrowed) {
            returningTool = mob.getMainHandItem();
            borrowed = false;
        }
        showReturn();
        return true;
    }

    private void showReturn() {
        hold(harvest.pack.isEmpty() ? returningTool.copy() : harvest.pack.getFirst().copyWithCount(1));
        var all = new java.util.ArrayList<>(harvest.pack);
        if (!returningTool.isEmpty()) all.add(returningTool);
        receipt(all, false, harvest.home.town());
    }

    private boolean carryHome(ServerLevel level) {
        if (harvest == null) return false;
        if (!returningTool.isEmpty() && !communal && toolbox != null) {
            if (CoreStores.publicHost(level, toolbox) && district.cells.contains(toolbox.getX(), toolbox.getZ())) {
                if (walk(toolbox, 2.5)) {
                    var put = CoreStores.feed(level, toolbox, returningTool.copy());
                    if (onRota) FieldTrace.record(mob, "return", toolbox, returningTool, returningTool.getCount() - put.getCount());
                    returningTool = put;
                } else if (!lost()) return true;
            }
            // A missing, full or unreachable toolbox sends this tool home with the load.
            toolbox = harvest.home.hall();
            communal = true;
            showReturn();
        }
        var crate = harvest.relay(level);
        if (crate.isPresent()) {
            boolean reached = walk(crate.get(), 2.0);
            if (!reached && !lost()) return true;
            delivered(level, harvest.handoff(level, reached));
            showReturn();
            progress++;
        }
        if (!harvest.pack.isEmpty()) {
            var stop = harvest.destination(level);
            if (!stop.ready(level)) return false;
            if (!walk(stop.at(), stop.reach())) return !lost();
            delivered(level, harvest.unload(level, mob, true));
            showReturn();
            progress++;
        }
        if (!returningTool.isEmpty()) {
            var rack = CrewDepot.route(level, harvest.home, returningTool).orElse(CrewDepot.hall(harvest.home));
            if (!rack.ready(level)) return false;
            if (!walk(rack.at(), rack.reach())) return !lost();
            var rest = rack.put(level, returningTool.copy(), false);
            if (onRota) FieldTrace.record(mob, "return", rack.at(), returningTool, returningTool.getCount() - rest.getCount());
            WorkLoad.putDown(mob, rest, harvest.home.town());
            returningTool = ItemStack.EMPTY;
            showReturn();
        }
        return false;
    }

    /** Ends the job in hand: its gate shuts, and its work is tallied for the district's unloaded yield. */
    private void finish(ServerLevel level) {
        if (job == null) return;
        job.end(level, mob);
        CUTS.remove(this);
        if (district != null && hall != null) {
            if (onRota) DistrictYields.visited(level, hall, district, mob.getUUID());
            else DistrictYields.record(level, hall, district, job, mob.getUUID());
        }
        job.units = 0;
        job.made.clear();
    }

    private BlockPos stores(ServerLevel level) {
        return CommonsRoles.home(mob).or(() -> CommonsRoles.townCenter(level, mob.blockPosition())).orElse(mob.blockPosition());
    }

    @Override public void gaveUp() {
        if (!onRota || returning || district == null || job == null) return;
        var level = (ServerLevel) mob.level();
        if (task == Task.FETCHING && toolbox != null) Prospecting.failed(level, district, toolbox);
        else Prospecting.failed(level, district, job.at());
    }

    @Override
    public void stop() {
        ItemStack held = borrowed ? mob.getMainHandItem() : returningTool;
        if (!held.isEmpty() && toolbox != null) {
            ItemStack rest = !mob.level().hasChunkAt(toolbox) ? held
                    : communal ? CoreStores.deposit(mob.level(), toolbox, 1, held.copy(), false)
                    : harvest != null && !CoreStores.publicHost(mob.level(), toolbox) ? held
                    : CoreStores.feed(mob.level(), toolbox, held.copy());
            if (onRota) FieldTrace.record(mob, "interrupt_return", toolbox, held, held.getCount() - rest.getCount());
            if (!rest.isEmpty()) WorkLoad.putDown(mob, rest, harvest == null ? null : harvest.home.town());
        }
        if (harvest != null && !harvest.pack.isEmpty()) harvest.unload((ServerLevel) mob.level(), mob, false);
        super.stop();
        harvest = null;
        returningTool = ItemStack.EMPTY;
        toolbox = null;
        borrowed = returning = communal = byHand = false;
        GoalClaims.release(mob.getUUID());
        if (job != null) finish((ServerLevel) mob.level());
        job = null;
        task = Task.WORKING;
        wait = 0;
    }

    @Override public boolean onSupplyTrip() { return harvest != null; }

    @Override
    public Task task() {
        return task;
    }

    @Override
    public Task idleTask() {
        return idle;
    }
}
