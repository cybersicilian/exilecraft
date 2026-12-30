package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkRota.Duty;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.work.CampNeeds;
import com.cybersicilian.exile_command.role.work.CrewSupply;
import com.cybersicilian.exile_command.role.work.WorkLoad;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The optional full first-shelter chain. Terrain is the fixture. No inventory, existing room or worker is supplied. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class PioneerGameTest {
    private static final int LIMIT = 420000;
    private static final Set<String> POSTS = Set.of("miner", "farmer", "woodcutter", "builder");
    private static final BlockPos HALL = new BlockPos(21, 2, 14);
    private final GameTestHelper h;
    private final ServerLevel level;
    private final SettlementData.Town town;
    private final TownBuilds.Town sites;
    private final TownClock.Source clock;
    private final Set<String> seen = new HashSet<>();
    private final Set<Duty> shifts = EnumSet.noneOf(Duty.class);
    private boolean night, nextDay, usedCutter;
    private long idle;

    private PioneerGameTest(GameTestHelper h) {
        this.h = h;
        level = h.getLevel();
        town = SettlementData.get(level.getServer()).found(level, h.absolutePos(HALL), "Alderwick");
        sites = TownBuilds.get(level).town(town.settlement.id);
        clock = (l, t) -> t == town ? l.dimensionType().timeOfDay(time()) : Double.NaN;
    }

    private long time() { return h.getTick() + 3000L; }

    @GameTest(template = "field", batch = "pioneer_start", timeoutTicks = LIMIT, skyAccess = true)
    public static void emptyHanded(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_tinkers") || !ModList.get().isLoaded("meadow")) {
            h.succeed();
            return;
        }
        prepare(h);
        var study = new PioneerGameTest(h);
        TownClock.install(study.clock);
        h.onEachTick(() -> {
            boolean done = true;
            try {
                done = study.observe();
            } finally {
                if (done) study.close();
            }
        });
    }

    /** Recreate the first riverbank depot. Only this paint may be cleared, with no borrowed tool,
     * no changes to any inventory and no manual ground edits between the work and the rope. */
    @GameTest(template = "field", batch = "pioneer_yard", skyAccess = true)
    public static void aPioneerCanOpenTheFirstMarkedYard(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_tinkers")) { h.succeed(); return; }
        prepare(h);
        var scene = new PioneerGameTest(h);
        try {
            scene.firstYard();
            h.succeed();
        } finally {
            scene.close();
        }
    }

    private void firstYard() {
        var s = town.settlement;
        town.charteredBy = UUID.randomUUID();
        h.assertTrue(s.crew.pioneer(s, UUID.randomUUID(), s.crew.revision()), "first order");
        district(DistrictKind.STOCKPILE, 25, 19, 30, 24);
        var home = new CommonsRoles.Home(s.id, town.center);
        var corner = new BlockPos(25, 2, 19);
        var centre = corner.offset(2, 0, 2);
        var crop = h.absolutePos(centre);
        var obstruction = centre.east();
        var slope = centre.south();
        net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), crop, 3);
        h.setBlock(slope, Blocks.DIRT);
        h.setBlock(obstruction, Blocks.CHEST);
        h.assertTrue(YardSite.find(level, home, p -> false).isEmpty(), "chest mistaken for litter");
        h.setBlock(obstruction, Blocks.OAK_LOG);
        h.assertTrue(YardSite.find(level, home, p -> false).isEmpty(), "log mistaken for topsoil");
        h.setBlock(obstruction, Blocks.SHORT_GRASS);
        var plot = YardSite.find(level, home, p -> false).orElseThrow();
        h.assertTrue(plot.corner().equals(h.absolutePos(corner)) && plot.work().size() == 3,
                "wrong marked ground " + plot);
        h.assertTrue(YardSite.find(level, home, p -> true).isEmpty(), "ignored unreachable areas");
        h.setBlock(slope.above(), Blocks.DIRT);
        h.assertTrue(!plot.allows(level, home, plot.work().getFirst()), "would cut a cliff");
        h.setBlock(slope.above(), Blocks.AIR);
        var erased = h.absolutePos(corner);
        int yard = town.districts.owner(erased.getX(), erased.getZ()).orElseThrow().id;
        var normal = com.cybersicilian.exile.rules.work.WorkPriority.NORMAL;
        var off = com.cybersicilian.exile.rules.work.WorkPriority.OFF;
        h.assertTrue(town.districts.priority(yard, normal, off) && !plot.allows(level, home, plot.work().getFirst()),
                "paused zone authorized clearing");
        h.assertTrue(town.districts.priority(yard, off, normal), "could not reopen district");
        town.districts.erase(erased.getX(), erased.getZ(), erased.getX(), erased.getZ(), (x, z) -> true);
        h.assertTrue(!plot.allows(level, home, plot.work().getFirst()), "erased paint authorized clearing");
        district(DistrictKind.STOCKPILE, 25, 19, 30, 24);
        var view = Stamps.townAt(level, town.center).orElseThrow();
        h.assertTrue(!TownFixtures.layPlannedYard(level, sites, view, LiveGround.of(level, view)), "premature rope");
        com.cybersicilian.exile_command.role.work.FoundingCargoGameTest.prepareYard(h, home, centre.west());
        h.assertTrue(level.isEmptyBlock(crop) && level.isEmptyBlock(crop.above())
                && level.isEmptyBlock(h.absolutePos(slope)) && level.isEmptyBlock(h.absolutePos(obstruction)),
                "ground not cleared");
        h.assertTrue(TownFixtures.layPlannedYard(level, sites, view, LiveGround.of(level, view))
                && CoreStores.publicPile(level, crop), "no usable public yard after preparation");
        h.assertTrue(TownFixtures.yardCenters(level, s.id).size() == 1
                && CoreStores.publicStock(level, town.center, TownGrowth.STORES).isEmpty(),
                "unexpected credit before hauling");
    }

    private void close() {
        TownClock.remove(clock);
        for (var id : town.settlement.crew.arrivals()) {
            if (level.getEntity(id) instanceof TownspersonEntity body) body.discard();
        }
        SettlementData.get(level.getServer()).forget(town.settlement.id);
    }

    private static void prepare(GameTestHelper h) {
        var lo = new BlockPos(0, -4, 0);
        var hi = new BlockPos(44, 13, 42);
        Arena.forceLoad(h, lo, hi);
        RaiseGameTest.ownGround(h, lo, hi);
        RaiseGameTest.fence(h, lo, hi);
        for (var p : BlockPos.betweenClosed(lo, hi)) {
            boolean quarry = p.getX() <= 16 && p.getZ() <= 13;
            h.setBlock(p, p.getY() > 1 ? Blocks.AIR : p.getY() < 1 || quarry ? Blocks.STONE : Blocks.GRASS_BLOCK);
        }
        for (int x = 2; x <= 17; x++) for (int z = 15; z <= 40; z++)
            h.setBlock(new BlockPos(x, 2, z), Blocks.SHORT_GRASS);
        for (int x = 3; x <= 16; x += 3) for (int z = 17; z <= 39; z += 3) {
            var base = new BlockPos(x, 2, z);
            for (int i = 0; i < 8; i++) h.setBlock(base.above(i), Blocks.BIRCH_LOG);
            for (var d : Direction.values()) if (d != Direction.DOWN)
                h.setBlock(base.above(7).relative(d), Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        }
        for (int x = 6; x <= 16; x++) {
            for (int z = 11; z <= 13; z++) {
                var id = "exile_tinkers:" + (z == 11 ? "loose_granite" : z == 12 ? "loose_stone" : "fallen_sticks");
                h.setBlock(new BlockPos(x, 2, z), BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow());
            }
        }
        h.setBlock(new BlockPos(14, 1, 7), Blocks.COAL_ORE);
        h.setBlock(new BlockPos(13, 1, 7), Blocks.COAL_ORE);
        h.setBlock(HALL, CommonsRegistries.CHARTER.get());
    }

    private void district(DistrictKind kind, int ax, int az, int bx, int bz) {
        var a = h.absolutePos(new BlockPos(ax, 2, az));
        var b = h.absolutePos(new BlockPos(bx, 2, bz));
        h.assertTrue(town.districts.paint(kind, a.getX(), a.getZ(), b.getX(), b.getZ(), (i, j) -> true,
                town.center.getX(), town.center.getZ()).isPresent(), "zone " + kind);
    }

    private void mark(String id, int x, int z) {
        var view = Stamps.townAt(level, town.center).orElseThrow();
        var stamp = Stamps.template(level, view, ExileCommand.id(Stamps.FOLDER + id), "birch_stone").orElseThrow();
        var p = h.absolutePos(new BlockPos(x, 2, z));
        h.assertTrue(Stamps.stamp(level, view, stamp, p.getX(), p.getZ(), 0).isPresent(), "stamp " + id);
        var bill = Fittings.steps(level, stamp.blueprint(), stamp.variant(), stamp.first()).orElseThrow().cost();
        LogUtils.getLogger().info("Charter bill {} {}", id, bill);
        h.assertTrue(bill.getOrDefault(CampNeeds.item("exile_core:wattle_door"), 0) == 1, "unpriced door " + id);
        if (id.equals("camp_lodge"))
            h.assertTrue(bill.getOrDefault(CampNeeds.item("meadow:straw_bed"), 0) == 4, "bed cost " + bill);
    }

    private void sign() {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Alderwick"));
        player.moveTo(town.center.getX() + 0.5, town.center.getY(), town.center.getZ() + 1.5, 0, 0);
        town.charteredBy = Characters.id(player);
        var s = town.settlement;
        district(DistrictKind.STOCKPILE, 26, 21, 41, 34);
        district(DistrictKind.WOODLOT, 2, 15, 17, 40);
        district(DistrictKind.MINE, 2, 2, 16, 13);
        district(DistrictKind.FIELD, 19, 26, 23, 31);
        mark("camp_lodge", 21, 20);
        mark("croft", 31, 6);
        mark("wrights_shed", 31, 14);
        mark("wrights_shed", 39, 14);
        h.assertTrue(s.people.isEmpty() && s.rooms.isEmpty() && player.getInventory().isEmpty()
                && CoreStores.publicStock(level, town.center, TownGrowth.STORES).isEmpty(), "unexpected provisions");
        long version = s.crew.revision();
        h.assertTrue(CampInvitations.pioneer(player, town, version) && s.people.size() == 1
                && !CampInvitations.pioneer(player, town, version) && s.people.getFirst().bed == null, "first arrival");
        h.assertTrue(s.crew.directed() && s.crew.active() && s.crew.scouting() && s.crew.recruiting(), "camp orders");
        h.assertTrue(s.jobs.posts().keySet().equals(POSTS) && POSTS.stream().allMatch(post -> s.jobs.posts(post) == 1)
                && s.people.getFirst().profession == null, "initial order " + s.jobs.posts());
        h.assertTrue(player.getInventory().isEmpty() && sites.sites.size() == 4, "unexpected start");
    }

    private boolean observe() {
        if (h.getTick() < 5) return false;
        var s = town.settlement;
        if (s.people.isEmpty() && sites.sites.isEmpty()) sign();
        if (level.getServer().getTickCount() % TownRooms.EVERY_TICKS == 0) RaiseGameTest.loadTown(level, town.center);
        var bodies = s.crew.arrivals().stream().map(level::getEntity).filter(TownspersonEntity.class::isInstance)
                .map(TownspersonEntity.class::cast).toList();
        boolean active = false;
        for (var b : bodies) {
            var turn = RoleGoal.shift(b);
            turn.ifPresent(shifts::add);
            active |= turn.isPresent();
            var tool = b.getMainHandItem();
            if (!usedCutter && Roles.task(b) == Task.FORAGING && WorkLoad.recorded(b)
                    && (CampNeeds.blade(tool) || tool.is(CampNeeds.item("tconstruct:kama"))) && tool.getDamageValue() > 0) {
                usedCutter = true;
                LogUtils.getLogger().info("Pioneer forage {} {} damage {} cargo {}",
                        h.getTick(), tool, tool.getDamageValue(), WorkLoad.cargo(b));
            }
            if (Roles.task(b) == Task.HAULING || WorkLoad.recorded(b)) {
                for (var stack : WorkLoad.cargo(b)) seen.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
            seen.add(BuiltInRegistries.ITEM.getKey(b.getMainHandItem().getItem()).toString());
        }
        long day = time() % 24000;
        if (day >= 14000 && day < 21000 && !active) night = true;
        if (night && time() > 24000 && active) nextDay = true;
        if (active) idle = 0;
        else if (day > 2500 && day < 10000) idle++;
        if (h.getTick() % 1000 == 0 || idle >= 6000 || h.getTick() > LIMIT - 4) report(bodies);
        if (idle >= 6000 || h.getTick() > LIMIT - 4) h.fail("stalled while founding, see Pioneer survey");
        if (s.people.size() != POSTS.size() || sites.sites.values().stream().anyMatch(site -> !site.complete)
                || bodies.size() != POSTS.size() || !s.people.stream().allMatch(p -> p.housed && p.profession != null && POSTS.contains(p.profession))) return false;
        h.assertTrue(s.people.stream().map(p -> p.bed).distinct().count() == 4, "shared beds");
        h.assertTrue(s.people.stream().map(p -> p.profession).distinct().count() == 4, "missing trade");
        h.assertTrue(usedCutter, "no cutting edge observed on a forage round");
        h.assertTrue(nextDay && shifts.containsAll(EnumSet.of(Duty.FELL, Duty.DIG, Duty.MAKE, Duty.BUILD)), "shifts " + shifts);
        h.assertTrue(seen.containsAll(List.of(CampNeeds.FIBRE, CampNeeds.CORD, CampNeeds.BLADE, CampNeeds.BREAD,
                "tconstruct:hand_axe", "tconstruct:pickaxe", "minecraft:birch_log", "minecraft:cobblestone")), "missing cargo " + seen);
        report(bodies);
        h.succeed();
        return true;
    }

    private void report(List<TownspersonEntity> bodies) {
        var s = town.settlement;
        var state = bodies.stream().map(b -> RoleGoal.shift(b) + "/" + Roles.task(b) + "/" + b.getMainHandItem() + "@"
                + b.blockPosition().subtract(town.center).toShortString()).toList();
        var camp = CrewSupply.read(level, new CommonsRoles.Home(s.id, town.center)).camp();
        var bundles = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(town.center).inflate(96),
                e -> WorkLoad.belongsTo(e, s.id)).stream()
                .map(e -> e.getItem() + "@" + e.blockPosition().subtract(town.center).toShortString()).toList();
        LogUtils.getLogger().info("Pioneer transfers {} held {} loose {} shifts {}", h.getTick(),
                bodies.stream().map(WorkLoad::cargo).toList(), bundles, shifts);
        LogUtils.getLogger().info("Pioneer survey {} idle {} {} rooms {} people {} needs {} stock {} site {} completed {} seen {}",
                h.getTick(), idle, state, s.rooms, s.people.stream().map(p -> p.bed + "/" + p.profession).toList(), camp,
                TownGrowth.physicalStores(level, sites, town.center), TownGrowth.wanted(level, s.id, town.center),
                sites.sites.values().stream().filter(site -> site.complete).count(), seen);
    }
}
