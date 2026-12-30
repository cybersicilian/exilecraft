package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile.rules.command.StreetPlan.Lot;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkRota;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.work.DistrictStatus;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.role.growth.FoundingGameTest.Watch;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;

/** Acceptance case for a surveyed street, a farm and permanent housing, with all four jobs ordered before work. */
final class FoundingStreet {
    private static final Set<String> POSTS = Set.of("builder", "miner", "woodcutter", "farmer");
    private final GameTestHelper h;
    private final ServerLevel level;
    private final SettlementData.Town town;
    static final int CALENDAR_LIMIT = 120000;
    final boolean calendar;
    private long night = -1, harvest = -1;
    private boolean worked, carried;
    private boolean extended, slept, resumed;

    FoundingStreet(GameTestHelper h, SettlementData.Town town, boolean calendar) {
        this.calendar = calendar;
        this.h = h;
        this.level = h.getLevel();
        this.town = town;
    }

    /** The long case advances one local day per 24,000 ticks. Other cases hold a shift open. */
    long time() { return calendar ? h.getTick() + 3000L : night >= 0 && harvest < 0 ? 18000L : 4000L; }

    private Lot lot(int x, int z) {
        var p = h.absolutePos(new BlockPos(x, 2, z));
        return new Lot(p.getX(), p.getZ());
    }

    void plan(Watch watch) {
        if (!calendar) watch.district(DistrictKind.FIELD, 21, 24, 24, 27);
        var view = Stamps.townAt(level, town.center).orElseThrow();
        h.assertTrue(town.settlement.people.isEmpty(), "the plans should precede recruitment");
        var shed = Stamps.template(level, view, ExileCommand.id(Stamps.FOLDER + "builders_shed"), "oak").orElseThrow();
        var farm = Stamps.template(level, view, ExileCommand.id(Stamps.FOLDER + "farmhouse")).orElseThrow();
        var lodge = Stamps.template(level, view, ExileCommand.id(Stamps.FOLDER + "crew_lodge"), "oak").orElseThrow();
        h.assertTrue(Stamps.street(level, view, shed, 0, lot(31,14), lot(38,14), p -> true, true) == 2, "shed street");
        h.assertTrue(Stamps.street(level, view, lodge, 0, lot(31,5), lot(31,5), p -> true, true) == 1, "lodge lot");
        h.assertTrue(Stamps.street(level, view, farm, 0, lot(39,5), lot(39,5), p -> true, true) == 1, "farm lot");
        h.assertTrue(watch.builds.sites.size() == 4 && TownGrowth.claims(level, watch.builds).isEmpty()
                && watch.builds.sites.values().stream().allMatch(watch.builds::draft), "a draft claimed goods");
    }

    void begin(Watch watch, CommonsTowns.View view) {
        for (String trade : POSTS) town.settlement.jobs.posts(trade, 1);
        for (var site : watch.builds.sites.values()) {
            var works = WorksBook.of(level, Optional.of(view), "", "", "", true, 0, BuildNetwork.Feedback.NONE, site.id);
            var row = works.rows().stream().filter(r -> r.site().key().equals(site.id)).findFirst().orElseThrow();
            var order = BuildNetwork.Order.edit(works, row.site(), BuildQueue.Change.TOGGLE);
            h.assertTrue(WorksBook.apply(level, view, order, p -> false) == BuildNetwork.Feedback.SURVEY
                    && WorksBook.apply(level, view, order, p -> true) == BuildNetwork.Feedback.CHANGED
                    && WorksBook.apply(level, view, order, p -> true) == BuildNetwork.Feedback.STALE, "commission " + site.id);
            var t = Stamps.template(level, view, site.blueprint, site.variant).orElseThrow();
            var cost = Fittings.steps(level, t.blueprint(), t.variant(), t.first()).orElseThrow().cost();
            if (!calendar) {
                // The founder brings bedding, glass, fodder and a crate. All carpentry and light comes from the crew.
                var imports = new java.util.HashMap<>(cost);
                imports.keySet().removeIf(item -> {
                    String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
                    return !Set.of("white_bed", "oak_crate", "hay_block", "glass_pane").contains(path);
                });
                watch.deliver(view, site, imports);
            } else watch.deliver(view, site, cost);
            if (site.blueprint.getPath().endsWith("builders_shed")) watch.site = site;
        }
        h.assertTrue(watch.site != null, "missing shed");
    }

    boolean ready(Watch watch, List<TownspersonEntity> bodies) {
        var s = town.settlement;
        if (harvest >= 0) return firstHarvest(bodies);
        if (calendar) {
            // Keep the town in view. Only the normal Commons sweep may count rooms and assign jobs.
            if (level.getServer().getTickCount() % TownRooms.EVERY_TICKS == 0) RaiseGameTest.loadTown(level, town.center);
            if (time() % 24000 >= 14000 && bodies.stream().anyMatch(TownspersonEntity::isSleeping)) slept = true;
            if (slept && time() >= 24000 && bodies.stream().anyMatch(b -> RoleGoal.shift(b).isPresent())) resumed = true;
            h.assertTrue(watch.builds.sites.size() == 4, "town added a site while directed");
        }
        if (!extended && h.getTick() % 20 == 0) {
            var pit = town.districts.largest(DistrictKind.MINE).orElseThrow();
            if (DistrictStatus.empty(level, pit) && bodies.stream().noneMatch(b ->
                    RoleGoal.shift(b).filter(d -> d == WorkRota.Duty.DIG).isPresent())) {
                var missing = TownGrowth.wanted(level, s.id, town.center).getOrDefault(net.minecraft.world.item.Items.COBBLESTONE, 0);
                // A real shift change can leave an armful in transit. Expand an exhausted pit on its
                // survey, not on a magic threshold in the outstanding bill. The mark adds no material.
                if (missing > 0) {
                    com.mojang.logging.LogUtils.getLogger().info("Exhausted pit, {} cobblestone short. Extending at tick {}.",
                            missing, h.getTick());
                    watch.district(DistrictKind.MINE, 12, 2, 16, 12);
                    extended = true;
                }
            }
        }
        if (calendar ? h.getTick() >= CALENDAR_LIMIT - 3 : h.getTick() >= 35997 || night >= 0 && h.getTick() - night > 1500) {
            // Keep the failed book short enough for vanilla lecterns. Retain the detailed evidence in the log.
            com.mojang.logging.LogUtils.getLogger().error("Founding survey {} {} {} {}",
                    s.rooms, s.people.stream().map(p -> p.profession + "/" + p.housed + "/" + p.bed).toList(),
                    TownGrowth.physicalStores(level, watch.builds, town.center),
                    RaiseGameTest.progress(h, watch.builds, watch.site, bodies));
            h.fail("incomplete neighborhood, pit enlarged " + extended + " " + watch.builds.works.keySet()
                    + " " + TownGrowth.wanted(level, s.id, town.center));
        }
        if (!watch.builds.works.isEmpty() || watch.builds.sites.values().stream().anyMatch(site -> !site.complete)) return false;
        if (night < 0) {
            if (calendar) {
                if (s.rooms.getOrDefault(RoomType.WORKSHOP, 0) < 2 || s.rooms.getOrDefault(RoomType.FARMHOUSE, 0) < 1
                        || s.rooms.getOrDefault(RoomType.BUNKROOM, 0) < 1) return false;
                h.assertTrue(slept && resumed, "no overnight rest or return to work " + slept + "/" + resumed);
            } else {
                RaiseGameTest.loadTown(level, town.center);
                TownRooms.refresh(level, town);
            }
            h.assertTrue(s.rooms.getOrDefault(RoomType.WORKSHOP, 0) >= 2 && s.rooms.getOrDefault(RoomType.FARMHOUSE, 0) > 0
                    && s.rooms.getOrDefault(RoomType.BUNKROOM, 0) > 0, "missing workplaces or housing " + s.rooms);
            h.assertTrue(bodies.size() == 4 && bodies.stream().map(TownspersonEntity::outfit).collect(Collectors.toSet()).equals(POSTS),
                    "jobs at survey " + bodies.stream().map(TownspersonEntity::outfit).toList());
            var summary = WorksBook.of(level, Stamps.townAt(level, town.center), "", "", "", true,
                    0, BuildNetwork.Feedback.NONE, "");
            h.assertTrue(summary.completed() == 4 && summary.total() == 0, "finished sites missing from Works");
            h.assertTrue(extended, "the first pit supplied more stone than it held");
            h.assertTrue(s.watchTarget() == 1 && s.crew.reserved(s).size() == 4, "watch tradeoff missing");
            night = h.getTick();
            return false;
        }
        if ((h.getTick() - night) % 40 != 0) return false;
        if (!calendar) {
            RaiseGameTest.loadTown(level, town.center);
            TownRooms.refresh(level, town);
        }
        var residents = s.people.stream().filter(p -> s.crew.arrivals().contains(p.id)).toList();
        h.assertTrue(residents.size() == 4, "a founder left before housing");
        if (residents.stream().anyMatch(p -> p.bed == null || !p.housed)) {
            h.assertTrue(s.freeBedrooms == 0, "the lodge was advertised before a camp sleeper could move in");
            return false;
        }
        h.assertTrue(s.people.stream().filter(p -> p.bed != null).map(p -> p.bed).distinct().count()
                == s.people.stream().filter(p -> p.bed != null).count(), "two people in one bed");
        var cots = java.util.stream.IntStream.rangeClosed(18, 21).mapToObj(x -> h.absolutePos(new BlockPos(x, 2, 20)))
                .collect(Collectors.toSet());
        long spare = level.getPoiManager().getInRange(t -> t.is(PoiTypes.HOME), town.center, 12, PoiManager.Occupancy.HAS_SPACE)
                .filter(p -> cots.contains(p.getPos())).count();
        h.assertTrue(spare == 4, "outdoor cots still held, only " + spare + " free");
        com.mojang.logging.LogUtils.getLogger().info("Four lots complete at tick {}. Jobs {}. Rooms {}. Outdoor cots released {}.",
                night, bodies.stream().map(TownspersonEntity::outfit).toList(), s.rooms, spare);
        if (calendar) return true;
        // Advance the held clock to the next shift. Supply a ripe crop, never the harvested good.
        harvest = h.getTick();
        h.assertTrue(grain() == 0, "unexpected grain before the first cut");
        var crop = new BlockPos(22, 2, 25);
        h.setBlock(crop.below(), Blocks.FARMLAND);
        h.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        return false;
    }

    private long grain() {
        return CoreStores.publicStock(level, town.center, 8).getOrDefault(ResourceLocation.withDefaultNamespace("wheat"), 0L);
    }

    private boolean firstHarvest(List<TownspersonEntity> bodies) {
        var farmer = bodies.stream().filter(b -> b.outfit().equals("farmer")).findFirst().orElseThrow();
        var hand = farmer.getMainHandItem();
        Task task = Roles.task(farmer);
        worked |= task == Task.WORKING && hand.is(net.minecraft.tags.ItemTags.HOES);
        carried |= task == Task.HAULING && (hand.is(Items.WHEAT) || hand.is(Items.WHEAT_SEEDS));
        if (h.getTick() - harvest > 4800) h.fail("farmer stalled " + task + " with " + hand
                + " worked " + worked + " carried " + carried + " delivered " + grain()
                + " at " + h.relativePos(farmer.blockPosition()) + " crop " + h.getBlockState(new BlockPos(22, 2, 25)));
        if (!carried || h.getTick() % 10 != 0 || grain() < 1) return false;
        h.assertTrue(worked, "grain delivered without farming");
        com.mojang.logging.LogUtils.getLogger().info("First field harvest reached public stores at tick {}.", h.getTick());
        return true;
    }
}
