package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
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
 * {@link Farming}), open pits (D1, #2443, {@link Mining}), pastures (D7, #2449, {@link Herding}) and roads (D4, #2446,
 * {@link Paving}). What is worked lies loose or goes in the district's out crate, and haulers carry it to the yard.
 */
public final class DistrictHand extends Work {
    /** What a kind of district is worked with, and its planner. */
    record Craft(Predicate<ItemStack> tool, Planner planner) {}

    @FunctionalInterface
    interface Planner {
        Optional<DistrictJob> next(ServerLevel level, Districts.District d, int tradeLevel, BlockPos from, BlockPos stores);
    }

    /** Which district each trade works. */
    static final Map<String, DistrictKind> TRADES = Map.of("woodcutter", DistrictKind.WOODLOT, "farmer", DistrictKind.FIELD,
            "miner", DistrictKind.MINE, "shepherd", DistrictKind.PASTURE, "mason", DistrictKind.ROAD);
    /** Each kind's tool, as the item tag {@code exile_command:district_tools/<kind>} lists it (data, #2466). */
    static Predicate<ItemStack> tool(DistrictKind kind) {
        net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag = ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_command", "district_tools/" + kind.id()));
        return s -> s.is(tag);
    }

    static final Map<DistrictKind, Craft> CRAFTS = Map.of(
            DistrictKind.WOODLOT, new Craft(tool(DistrictKind.WOODLOT), Felling::next),
            DistrictKind.FIELD, new Craft(tool(DistrictKind.FIELD), (level, d, lvl, from, stores) -> Farming.next(level, d, from)),
            DistrictKind.MINE, new Craft(tool(DistrictKind.MINE), (level, d, lvl, from, stores) -> Mining.next(level, d, stores)),
            DistrictKind.PASTURE, new Craft(tool(DistrictKind.PASTURE), (level, d, lvl, from, stores) -> Herding.next(level, d, stores, from)),
            DistrictKind.ROAD, new Craft(tool(DistrictKind.ROAD), (level, d, lvl, from, stores) -> Paving.next(level, d, stores)));
    /** Ticks between strokes at trade level 1; each level takes one off, down to {@link #FASTEST}. */
    static final int STROKE = 14, FASTEST = 4;
    /** A district with nothing to do is looked at again after this many ticks, not every second. */
    static final int RESCAN = 100;
    /** Unfinished leftovers (stumps waiting for a sapling) kept, at most. */
    static final int LATER = 16;

    private Task task = Task.WORKING, idle = Task.IDLE;
    @Nullable private DistrictJob job;
    @Nullable private Craft craft;
    /** The district the job is on, and its town's hall: where the job's work is tallied (D10). */
    @Nullable private Districts.District district;
    @Nullable private BlockPos hall;
    @Nullable private BlockPos toolbox;
    private final ArrayDeque<DistrictJob> later = new ArrayDeque<>();
    private long quietUntil;
    private int wait;
    /** Whether the job in hand has done any work: one that did none (all it found was out of reach) rests the hand. */
    private boolean worked;

    public DistrictHand(PathfinderMob mob) {
        super(mob);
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
    private Optional<Districts.District> hiredOn(ServerLevel level) {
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
        Optional<DistrictKind> kind = hired.<DistrictKind>map(d -> d.kind).or(() -> CommonsRoles.profession(mob).map(TRADES::get));
        Craft c = kind.map(CRAFTS::get).orElse(null);
        if (c == null) return false;
        for (int n = later.size(); n > 0; n--) {
            DistrictJob j = later.poll();
            if (!j.settled(level)) later.add(j);
        }
        if (level.getGameTime() < quietUntil) return false;
        int tradeLevel = tradeLevel(level);
        BlockPos stores = stores(level);
        List<Districts.District> mine = hired.isPresent() ? List.of(hired.get())
                : CommonsDistricts.all(level, mob.blockPosition(), kind.get()).stream().sorted(Comparator.comparingDouble(this::distance)).toList();
        idle = Task.IDLE;
        for (Districts.District d : mine) {
            Optional<DistrictJob> next = c.planner().next(level, d, tradeLevel, mob.blockPosition(), stores);
            if (next.isEmpty()) continue;
            boolean armed = c.tool().test(mob.getMainHandItem());
            Optional<BlockPos> box = armed ? Optional.empty() : DistrictStock.find(level, d, c.tool());
            if (!armed && box.isEmpty()) {
                idle = Task.WAITING_FOR_MATERIALS;
                continue;
            }
            job = next.get();
            district = d;
            hall = CommonsRoles.townCenter(level, mob.blockPosition()).orElse(null);
            job.begin(level, mob);
            worked = false;
            craft = c;
            toolbox = box.orElse(toolbox);
            return true;
        }
        quietUntil = level.getGameTime() + RESCAN;
        return false;
    }

    private double distance(Districts.District d) {
        int[] m = d.cells.middle();
        return mob.distanceToSqr(m[0] + 0.5, mob.getY(), m[1] + 0.5);
    }

    private int tradeLevel(ServerLevel level) {
        return CommonsRoles.tradeSkill(mob).map(s -> CommonsRoles.level(level, mob, s)).orElse(1);
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (job == null || craft == null || !CommonsRoles.workPhase(level, mob)) return false;
        if (!craft.tool().test(mob.getMainHandItem())) {
            if (toolbox == null) return false;
            task = Task.FETCHING;
            if (!walk(toolbox, 2.5)) return true;
            ItemStack tool = DistrictStock.take(level, toolbox, craft.tool());
            if (tool.isEmpty()) return false;
            hold(tool);
        }
        task = Task.WORKING;
        if (!walk(job.at(), 3.0)) return true;
        Vec3 c = Vec3.atCenterOf(job.at());
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        if (--wait > 0) return true;
        DistrictJob.Stroke s = job.stroke(level, mob);
        if (s == DistrictJob.Stroke.WALK) return true;      // the target moved: walk on, no stroke spent
        if (s != DistrictJob.Stroke.NONE) {
            worked = true;
            mob.swing(InteractionHand.MAIN_HAND);
            mob.getMainHandItem().hurtAndBreak(1, mob, EquipmentSlot.MAINHAND);
            CommonsRoles.tradeSkill(mob).ifPresent(skill -> CommonsRoles.train(level, mob, skill, StationHand.XP_PER_STROKE));
            wait = Math.max(FASTEST, STROKE - tradeLevel(level) + 1);
        }
        if (s == DistrictJob.Stroke.MORE) return true;
        if (!worked) quietUntil = level.getGameTime() + RESCAN;
        finish(level);
        if (!job.settled(level) && later.size() < LATER) later.add(job);
        job = null;
        return false;
    }

    /** Ends the job in hand: its gate shuts, and its work is tallied for the district's unloaded yield. */
    private void finish(ServerLevel level) {
        if (job == null) return;
        job.end(level, mob);
        if (district != null && hall != null) DistrictYields.record(level, hall, district, job, mob.getUUID());
        job.units = 0;
        job.made.clear();
    }

    private BlockPos stores(ServerLevel level) {
        return CommonsRoles.home(mob).or(() -> CommonsRoles.townCenter(level, mob.blockPosition())).orElse(mob.blockPosition());
    }

    @Override
    public void stop() {
        ItemStack held = mob.getMainHandItem();
        if (craft != null && craft.tool().test(held) && toolbox != null) {     // the tool goes back where it was kept
            ItemStack rest = CoreStores.feed(mob.level(), toolbox, held.copy());
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
            mob.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        super.stop();
        if (job != null) finish((ServerLevel) mob.level());
        job = null;
        task = Task.WORKING;
        wait = 0;
    }

    @Override
    public Task task() {
        return task;
    }

    @Override
    public Task idleTask() {
        return idle;
    }
}
