package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkRota.Duty;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CharterPlanning;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Empty local roster, no cash, logs or cobble. Never grant an outfit, role, loaded body or completed room. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class FoundingGameTest {
    private static final int LIMIT = 24000;
    private enum Trial { SHED, BIRCH, LOCAL, STREET, CALENDAR }
    private static final BlockPos CHARTER = new BlockPos(19, 2, 14);
    private static final BlockPos YARD = new BlockPos(27, 2, 23);
    private static final BlockPos STORES = CHARTER.west();
    private static final BlockPos SHED = new BlockPos(30, 2, 14);

    private FoundingGameTest() {}

    @GameTest(template = "field", timeoutTicks = LIMIT, skyAccess = true, batch = "charter_workers")
    public static void aCampRaisesAndStaffsAShedFromStandingTimberAndStone(GameTestHelper h) {
        run(h, Trial.SHED);
    }

    @GameTest(template = "field", timeoutTicks = LIMIT, skyAccess = true, batch = "charter_craft")
    public static void aSingleHandCanMakeTheFittingsFromLocalBirch(GameTestHelper h) {
        run(h, Trial.BIRCH);
    }

    @GameTest(template = "field", timeoutTicks = 36000, skyAccess = true, batch = "charter_street")
    public static void planBeforeInvitingThenHouseAndEmployTheCrew(GameTestHelper h) {
        run(h, Trial.STREET);
    }

    @GameTest(template = "field", timeoutTicks = FoundingStreet.CALENDAR_LIMIT, skyAccess = true, batch = "charter_days")
    public static void aNeighborhoodResumesAfterWorkHoursAndStaffsAtSurvey(GameTestHelper h) {
        run(h, Trial.CALENDAR);
    }

    /** Full pack needs no construction inventory. The Command-only fixture has no grass loot and supplies a string. */
    @GameTest(template = "field", timeoutTicks = LIMIT, skyAccess = true, batch = "charter_inputs")
    public static void aWorkCrewSourcesItsLightAndBindings(GameTestHelper h) {
        run(h, Trial.LOCAL);
    }

    private static void run(GameTestHelper h, Trial trial) {
        boolean craft = trial == Trial.BIRCH || trial == Trial.LOCAL;
        boolean street = trial == Trial.STREET || trial == Trial.CALENDAR;
        prepare(h, craft, street);
        if (trial == Trial.LOCAL) {
            // A real overburden. Leave enough stone under the soil for the bill and a public way out.
            for (int x = 2; x <= 12; x++) for (int z = 2; z <= 12; z++)
                h.setBlock(new BlockPos(x, 1, z), x == 5 && z < 7 ? Blocks.MOSSY_COBBLESTONE : Blocks.DIRT);
            for (int x = 4; x < 9; x++) h.setBlock(new BlockPos(x, 0, 7), Blocks.COAL_ORE);
            for (int x = 3; x <= 14; x++) for (int z = 17; z <= 28; z++) {
                var spot = new BlockPos(x, 2, z);
                if (h.getBlockState(spot).isAir()) h.setBlock(spot, Blocks.SHORT_GRASS);
            }
        }
        ServerLevel level = h.getLevel();
        var data = SettlementData.get(level.getServer());
        var town = data.found(level, h.absolutePos(CHARTER), "Clearbrook");
        var village = street ? new FoundingStreet(h, town, trial == Trial.CALENDAR) : null;
        var clock = (TownClock.Source) (l, t) -> t == town
                ? l.dimensionType().timeOfDay(village != null ? village.time() : 4000L) : Double.NaN;
        TownClock.install(clock);
        Runnable cleanup = () -> {
            TownClock.remove(clock);
            for (var id : town.settlement.crew.arrivals()) {
                if (level.getEntity(id) instanceof TownspersonEntity body) body.discard();
            }
            data.forget(town.settlement.id);
        };
        boolean installed = false;
        try {
            var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Clearbrook"));
            player.moveTo(town.center.getX() + 0.5, town.center.getY(), town.center.getZ() + 1.5, 0, 0);
            town.charteredBy = Characters.id(player);
            town.settlement.crew.direct(true, 0);
            var test = new Watch(h, town, player, craft, village, trial == Trial.LOCAL);
            h.onEachTick(() -> {
                boolean done = true;
                try {
                    done = test.tick();
                } finally {
                    if (done) cleanup.run();
                }
            });
            installed = true;
        } finally {
            if (!installed) cleanup.run();
        }
    }

    private static void prepare(GameTestHelper h, boolean birch, boolean street) {
        var lo = new BlockPos(0, -4, 0);
        var hi = street ? new BlockPos(44, 13, 42) : new BlockPos(36, 12, 32);
        Arena.forceLoad(h, lo, hi);
        RaiseGameTest.ownGround(h, lo, hi);
        RaiseGameTest.fence(h, lo, hi);
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            boolean stone = p.getX() <= (street ? 16 : 13) && p.getZ() <= 13;
            h.setBlock(p, p.getY() > 1 ? Blocks.AIR : p.getY() < 1 || stone ? Blocks.STONE : Blocks.DIRT);
        }
        h.setBlock(CHARTER, CommonsRegistries.CHARTER.get());
        h.setBlock(STORES, Blocks.BARREL);
        var foot = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        for (int x = 18; x <= 21; x++) {
            var at = h.absolutePos(new BlockPos(x, 2, 19));
            h.getLevel().setBlock(at, foot.setValue(BedBlock.PART, BedPart.FOOT), 2);
            h.getLevel().setBlock(at.south(), foot.setValue(BedBlock.PART, BedPart.HEAD), 2);
        }
        int height = street ? 8 : 5;
        for (int x = 4; x <= 13; x += 3) for (int z = 18; z <= (street ? 39 : 27); z += 3) {
            var base = new BlockPos(x, 2, z);
            for (int i = 0; i < height; i++) h.setBlock(base.above(i), birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG);
            var top = base.above(height - 1);
            for (var d : Direction.values()) if (d != Direction.DOWN)
                h.setBlock(top.relative(d), (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        }
    }

    /** Give the camp one long marking and fill the first bay as the quarry did in Hazelbrook. */
    @GameTest(template = "field", batch = "charter_storage", skyAccess = true)
    public static void aFullYardUsesTheRestOfItsMark(GameTestHelper h) {
        prepare(h, false, false);
        var level = h.getLevel();
        var data = SettlementData.get(level.getServer());
        var town = data.found(level, h.absolutePos(CHARTER), "Highbank");
        try {
            var s = town.settlement;
            town.charteredBy = UUID.randomUUID();
            s.crew.direct(true, 0);
            s.crew.setActive(true, s.crew.revision());
            var view = Stamps.townAt(level, town.center).orElseThrow();
            var ground = LiveGround.of(level, view);
            var buildings = TownBuilds.get(level).town(s.id);
            var a = h.absolutePos(new BlockPos(26, 2, 12));
            var b = h.absolutePos(new BlockPos(31, 2, 29));
            var lot = town.districts.paint(DistrictKind.STOCKPILE, a.getX(), a.getZ(), b.getX(), b.getZ(),
                    (x,z) -> true, town.center.getX(), town.center.getZ()).orElseThrow();
            h.assertTrue(TownFixtures.layPlannedYard(level, buildings, view, ground), "the first bay is missing");
            var yard = TownFixtures.yardCenters(level, s.id).getFirst();
            h.assertTrue(!TownFixtures.needsSpace(level, s.id), "no dirt yet");
            long delivered = 0;
            for (int i = 0; i < 64; i++) {
                var rest = CoreStores.deposit(level, yard, 2, new ItemStack(Items.DIRT, 64), false);
                delivered += 64 - rest.getCount();
                if (!rest.isEmpty()) break;
            }
            h.assertTrue(delivered >= 32 && TownFixtures.needsSpace(level, s.id), "full yard not noticed");
            TownFixtures.lay(level, buildings, view, ground);
            var yards = TownFixtures.yardCenters(level, s.id);
            h.assertTrue(yards.size() == 2 && !TownFixtures.needsSpace(level, s.id), "no overflow bay " + yards);
            var second = yards.getLast();
            h.assertTrue(lot.cells.contains(second.getX(), second.getZ())
                    && CoreStores.deposit(level, second, 2, new ItemStack(Items.COBBLESTONE, 32), false).isEmpty(),
                    "expanded beyond the mark or failed to accept the next load");
            h.assertTrue(CoreStores.publicStock(level, yard, 2).getOrDefault(
                    net.minecraft.resources.ResourceLocation.withDefaultNamespace("dirt"), 0L) == delivered,
                    "made space by losing soil");
            com.mojang.logging.LogUtils.getLogger().info("Full yard kept {} dirt. Next bay accepted 32 cobblestone.", delivered);
            h.succeed();
        } finally {
            data.forget(town.settlement.id);
        }
    }

    static final class Watch {
        final FoundingStreet village;
        final GameTestHelper h;
        final ServerLevel level;
        final SettlementData.Town town;
        final ServerPlayer player;
        final TownBuilds.Town builds;
        final EnumSet<Duty> duties = EnumSet.noneOf(Duty.class);
        final EnumSet<Task> tasks = EnumSet.noneOf(Task.class);
        final boolean craft, local;
        java.util.Map<String, Long> startingXp;
        final boolean fibre = net.neoforged.fml.ModList.get().isLoaded("exile_tinkers");
        boolean carriedFibre, carriedCoal, carriedStick, carriedBinding;
        final int size;
        final net.minecraft.world.item.Item log;
        boolean timber, stone, tools, yardLogs, yardRock, boards;
        TownBuilds.Site site;

        Watch(GameTestHelper h, SettlementData.Town town, ServerPlayer player, boolean craft, FoundingStreet village, boolean local) {
            this.village = village;
            this.craft = craft;
            this.local = local;
            this.size = craft ? 1 : 4;
            this.log = craft ? Items.BIRCH_LOG : Items.OAK_LOG;
            this.h = h;
            this.town = town;
            this.level = h.getLevel();
            this.player = player;
            this.builds = TownBuilds.get(level).town(town.settlement.id);
            if (village == null || !village.calendar) this.builds.growth.noProjectsUntil = Long.MAX_VALUE;
            district(DistrictKind.STOCKPILE, YARD.getX(), YARD.getZ(), YARD.getX() + 5, YARD.getZ() + 5);
        }

        void district(DistrictKind kind, int x, int z, int x1, int z1) {
            var a = h.absolutePos(new BlockPos(x, 2, z));
            var b = h.absolutePos(new BlockPos(x1, 2, z1));
            h.assertTrue(town.districts.paint(kind, a.getX(), a.getZ(), b.getX(), b.getZ(), (i, j) -> true,
                    town.center.getX(), town.center.getZ()).isPresent(), "could not paint " + kind);
        }

        void start() {
            var s = town.settlement;
            h.assertTrue(s.crew.remaining(s) == 4 && s.rooms.isEmpty(), "the settlement must start empty");
            var access = new Sessions.Session(level.dimension(), town.center, 48, s.id);
            h.assertTrue(CharterPlanning.valid(player, access), "a founder should plan at the Charter");
            h.assertTrue(!CharterPlanning.valid(player, new Sessions.Session(level.dimension(), town.center, 48,
                    UUID.randomUUID())), "the same ground cannot authorize a different town");
            if (village != null) village.plan(this);
            player.getInventory().setItem(0, new ItemStack(Items.BREAD, 8));
            for (int i = 0; i < size; i++) {
                var q = CampInvitations.quote(player, town);
                long v = s.crew.revision();
                h.assertTrue(q.ready() && q.builder() == (i == 0), "missing founding offer " + i + " " + q);
                h.assertTrue(CampInvitations.invite(player, town, v, q.bed(), q.food(), q.builder()), "invitation failed");
                h.assertTrue(!CampInvitations.invite(player, town, v, q.bed(), q.food(), q.builder()), "offer accepted twice");
                h.assertTrue(player.getInventory().getItem(0).getCount() == 6 - 2 * i, "meal count drifted");
            }
            if (craft) startingXp = java.util.Map.copyOf(s.people.getFirst().skillXp);
            if (local) s.jobs.pin(s.people.getFirst().id, "builder");
            h.assertTrue(s.crew.remaining(s) == 4 - size && (size < 4 || !CampInvitations.quote(player, town).ready())
                    && s.jobs.posts("builder") == 1, "camp capacity");
            district(DistrictKind.MINE, 2, 2, 12, 12);
            district(DistrictKind.WOODLOT, 3, 17, 14, village == null ? 28 : 40);
            var view = Stamps.townAt(level, town.center).orElseThrow();
            if (village == null || !village.calendar) {
                var ground = LiveGround.of(level, view);
                TownFixtures.layPlannedYard(level, builds, view, ground);
                var center = h.absolutePos(YARD).offset(2, 0, 2);
                h.assertTrue(TownFixtures.yardCenters(level, s.id).contains(center) && CoreStores.publicPile(level, center),
                        "no public yard at " + center + ", got " + TownFixtures.yardCenters(level, s.id)
                        + ", surface " + ground.surface(center.getX(), center.getZ()) + ", corners " + builds.yard + " " + builds.yards);
                h.assertTrue(!TownFixtures.layPlannedYard(level, builds, view, ground), "one district made two yards");
                h.assertTrue(!TownFixtures.needsSpace(level, s.id), "an empty yard requested overflow");
            }
            var shed = Stamps.template(level, view, ExileCommand.id(Stamps.FOLDER + "builders_shed"),
                    craft ? "birch" : "oak").orElseThrow();
            var bill = Fittings.steps(level, shed.blueprint(), shed.variant(), shed.first()).orElseThrow().cost();
            h.assertTrue(bill.containsKey(log) && bill.containsKey(Items.COBBLESTONE), "missing structural cost");
            var barrel = (BarrelBlockEntity) h.getBlockEntity(STORES);
            barrel.setItem(0, new ItemStack(Items.IRON_AXE));
            barrel.setItem(1, new ItemStack(Items.IRON_PICKAXE));
            if (village == null) {
                var at = h.absolutePos(SHED);
                site = Stamps.stamp(level, view, shed, at.getX(), at.getZ(), 0).orElseThrow();
            } else village.begin(this, view);
            if (local) {
                if (!fibre) barrel.setItem(2, new ItemStack(Items.STRING));
                var stock = CoreStores.publicStock(level, town.center, 8);
                h.assertTrue(stock.size() == (fibre ? 2 : 3), "unexpected starting stock " + stock);
                com.mojang.logging.LogUtils.getLogger().info("Local start, equipment and goods {}.", stock);
            } else if (craft || village != null && !village.calendar) {
                barrel.setItem(2, new ItemStack(Items.STRING, craft ? 1 : 2));
                if (!craft) {
                    barrel.setItem(5, new ItemStack(Items.IRON_AXE));
                    barrel.setItem(6, new ItemStack(Items.IRON_HOE));
                }
                barrel.setItem(3, new ItemStack(Items.STICK));
                barrel.setItem(4, new ItemStack(Items.COAL));
            } else if (village == null) deliver(view, site, bill);
            h.assertTrue(builds.supply.count(log) + builds.supply.count(Items.COBBLESTONE) == 0, "a structural piece was donated");
            h.assertTrue(s.people.stream().noneMatch(p -> "builder".equals(p.profession)), "staffed before survey");
        }

        void deliver(com.cybersicilian.exile_command.compat.CommonsTowns.View view, TownBuilds.Site lot,
                             java.util.Map<net.minecraft.world.item.Item, Integer> bill) {
            // A door and a bench are block items, so the founder hands them over on the bill. No wood or rock.
            for (var entry : bill.entrySet()) {
                if (entry.getKey() == log || entry.getKey() == Items.COBBLESTONE) continue;
                var works = WorksBook.of(level, java.util.Optional.of(view), "", "", "", true, 0,
                        BuildNetwork.Feedback.NONE, lot.id);
                var row = works.rows().stream().filter(r -> r.site().key().equals(lot.id)).findFirst().orElseThrow();
                String item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
                var line = row.needs().stream().filter(n -> n.item().equals(item)).findFirst().orElseThrow();
                var inventory = player.getInventory();
                int slot = 0;
                for (int left = entry.getValue(); left > 0;) {
                    int n = Math.min(left, entry.getKey().getDefaultMaxStackSize());
                    inventory.setItem(slot++, new ItemStack(entry.getKey(), n));
                    left -= n;
                }
                var confirm = MaterialDelivery.quote(player, works, row.site(), line).orElseThrow();
                inventory.setItem(slot, new ItemStack(entry.getKey()));
                h.assertTrue(!MaterialDelivery.commit(player, view, confirm) && inventory.countItem(entry.getKey()) == entry.getValue() + 1,
                        "a stale bill charged the founder");
                inventory.setItem(slot, ItemStack.EMPTY);
                h.assertTrue(MaterialDelivery.commit(player, view, confirm) && inventory.countItem(entry.getKey()) == 0
                        && !MaterialDelivery.commit(player, view, confirm), "not delivered exactly once " + item);
            }
        }

        boolean tick() {
            if (h.getTick() < 5) return false; // allow the new home POIs to register
            if (site == null) start();
            var bodies = new ArrayList<TownspersonEntity>();
            for (var id : town.settlement.crew.arrivals()) {
                if (!(level.getEntity(id) instanceof TownspersonEntity body)) continue;
                var injury = body.getLastDamageSource();
                h.assertTrue(injury == null || !injury.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL),
                        "worker suffocated at " + h.relativePos(body.blockPosition()));
                bodies.add(body);
                RoleGoal.shift(body).ifPresent(duties::add);
                Task task = Roles.task(body);
                tasks.add(task);
                if (task == Task.HAULING) {
                    timber |= body.getMainHandItem().is(log);
                    boards |= body.getMainHandItem().is(craft ? Items.BIRCH_PLANKS : Items.OAK_PLANKS);
                    stone |= body.getMainHandItem().is(Items.COBBLESTONE);
                    // A miner can carry coal beneath the soil shown in their hand.
                    if (local) for (var held : com.cybersicilian.exile_command.role.work.WorkLoad.cargo(body)) {
                        var itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
                        carriedFibre |= itemId.equals("exile_tinkers:plant_fibre");
                        carriedBinding |= itemId.equals("exile_tinkers:cordage");
                        carriedCoal |= held.is(Items.COAL);
                        carriedStick |= held.is(Items.STICK);
                    }
                }
                tools |= body.getMainHandItem().getDamageValue() > 0;
            }
            if (!yardLogs || !yardRock) {
                var goods = CoreStores.publicStock(level, h.absolutePos(YARD).offset(2, 0, 2), 2);
                yardLogs |= goods.getOrDefault(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(log), 0L) > 0;
                yardRock |= goods.getOrDefault(net.minecraft.resources.ResourceLocation.withDefaultNamespace("cobblestone"), 0L) > 0;
            }
            if (village != null && !village.ready(this, bodies)) return false;
            if (village == null && h.getTick() >= LIMIT - 3) h.fail("stalled " + duties + " " + tasks + " carried " + timber + "/" + stone
                    + " yard " + yardLogs + "/" + yardRock + RaiseGameTest.progress(h, builds, site, bodies));
            if (!site.complete || builds.works.containsKey(site.id)) return false;
            if (village == null) {
                RaiseGameTest.loadTown(level, town.center);
                TownRooms.refresh(level, town);
            }
            h.assertTrue(yardLogs && yardRock, "the yard never held the harvested wood and stone");
            if (local) {
                h.assertTrue(carriedCoal && carriedStick && (!fibre || carriedFibre && carriedBinding),
                        "missing local input " + carriedCoal + "/" + carriedStick + "/" + carriedFibre + "/" + carriedBinding);
                com.mojang.logging.LogUtils.getLogger().info("Made light and bench. Coal {}, sticks {}, fibre {}, binding {}.",
                        carriedCoal, carriedStick, carriedFibre, carriedBinding);
            }
            if (village != null && !village.calendar) {
                h.assertTrue(boards && duties.contains(Duty.MAKE) && tasks.contains(Task.WORKING),
                        "the street bypassed its joiners");
            }
            if (craft) {
                var p = town.settlement.people.getFirst();
                var gained = new java.util.TreeMap<String, Long>();
                p.skillXp.forEach((skill, xp) -> gained.put(skill, xp - startingXp.getOrDefault(skill, 0L)));
                for (String skill : java.util.List.of("logging", "mining", "agility", "construction"))
                    h.assertTrue(gained.getOrDefault(skill, 0L) > 0, "missing work practice " + skill + " " + gained);
                if (local && fibre) h.assertTrue(gained.getOrDefault("foraging", 0L) > 0, "missing fibre practice");
                var saved = SettlementData.loadPerson(SettlementData.savePerson(p));
                h.assertTrue(p.skillXp.equals(saved.skillXp) && p.skills.equals(saved.skills), "lost skill history");
                com.mojang.logging.LogUtils.getLogger().info("Solo practice after staffing {}. Skills {}.", gained, p.skills);
                var barrel = (BarrelBlockEntity) h.getBlockEntity(STORES);
                h.assertTrue(builds.supply.count(Items.BIRCH_DOOR) == 2 && builds.supply.count(Items.TORCH) == 3,
                        "recipe surplus should fund the next site " + builds.supply.count(Items.BIRCH_DOOR)
                                + " doors " + builds.supply.count(Items.TORCH) + " torches");
                h.assertTrue(boards && duties.contains(Duty.MAKE) && tasks.contains(Task.WORKING)
                        && (local || !barrel.hasAnyOf(java.util.Set.of(Items.STRING, Items.COAL))), "the fittings bypassed the bench");
            }
            h.assertTrue(bodies.size() == size && tools && timber && stone && duties.containsAll(EnumSet.of(Duty.FELL, Duty.DIG,
                    Duty.BUILD)) && tasks.containsAll(EnumSet.of(Task.FETCHING, Task.HAULING, Task.BUILDING)),
                    "the building went up without its physical supply chain " + duties + " " + tasks);
            h.assertTrue(town.settlement.rooms.entrySet().stream().anyMatch(e -> e.getKey().is(RoomType.WORKSHOP)
                    && e.getValue() > 0), "no workshop after survey");
            h.assertTrue(bodies.stream().anyMatch(b -> b.outfit().equals("builder")
                    && town.settlement.person(b.getUUID()).filter(p -> "builder".equals(p.profession)).isPresent()),
                    "the standing order never dressed a builder");
            com.mojang.logging.LogUtils.getLogger().info("Charter used {} in {} ticks. Residents {}. Shifts {}. Tasks {}.",
                    log, h.getTick(), bodies.size(), duties, tasks);
            h.succeed();
            return true;
        }
    }
}
