package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.PlanBook;
import com.cybersicilian.exile_command.role.RoleGoal;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A transient goal may disappear during reload. Only the saved tools and the real load should come back. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class FoundingCargoGameTest {
    private FoundingCargoGameTest() {}

    @GameTest(template = "field", batch = "founding_paths")
    public static void haulersAndBuildersLeaveOccupiedCellsOpen(GameTestHelper h) {
        var level = h.getLevel();
        var corner = new BlockPos(3, 11, 3);
        for (BlockPos p : BlockPos.betweenClosed(corner.below(), corner.offset(5, -1, 2))) h.setBlock(p, Blocks.STONE);
        h.assertTrue(CoreStores.ropeYard(level, h.absolutePos(corner), 1, 1), "one-cell yard missing");
        var cell = corner.offset(1, 0, 1);
        var bin = h.absolutePos(cell);
        var load = new ItemStack(Items.COBBLESTONE);
        var passer = h.spawn(EntityType.COW, cell);
        passer.setNoAi(true);
        h.assertTrue(CoreStores.deposit(level, bin, 0, load, true).getCount() == 1
                && CoreStores.deposit(level, bin, 0, load, false).getCount() == 1 && level.isEmptyBlock(bin),
                "a hauler blocked a passerby");
        passer.discard();
        h.assertTrue(CoreStores.deposit(level, bin, 0, load, false).isEmpty(), "yard still blocked");
        var wall = cell.east(3);
        var at = h.absolutePos(wall);
        var plans = PlanBook.get(level);
        h.assertTrue(plans.planPiece(level, at, Blocks.COBBLESTONE.defaultBlockState()), "wall missing");
        var worker = h.spawn(EntityType.COW, cell.east(2));
        worker.setNoAi(true);
        var mason = new Mender(worker);
        try {
            h.assertTrue(mason.find() && mason.tick() && worker.getMainHandItem().is(Items.COBBLESTONE), "no load");
            var visitor = h.spawn(EntityType.COW, wall);
            h.assertTrue(!mason.tick() && level.isEmptyBlock(at) && plans.at(at).isPresent(),
                    "a late arrival was walled in or the plan was lost");
            mason.stop();
            visitor.discard();
            h.assertTrue(level.getBlockState(bin).is(Blocks.COBBLESTONE), "the interrupted load was lost");
            mason = new Mender(worker);
            h.assertTrue(mason.find() && mason.tick(), "a clear plan could not resume");
            var gap = plans.at(at).orElseThrow();
            h.assertTrue(Mender.inTransit(level, gap) == 1 && level.isEmptyBlock(bin), "piece never left storage");
            h.assertTrue(level.setBlock(at, Blocks.GOLD_BLOCK.defaultBlockState(), 3), "competing placement failed");
            h.assertTrue(!mason.tick() && mason.finished() == 0, "a lost placement counted as work");
            h.assertTrue(level.getBlockState(at).is(Blocks.GOLD_BLOCK) && plans.at(at).isEmpty()
                    && !Mender.assigned(level, gap), "competing block overwritten or claim retained");
            mason.stop();
            h.assertTrue(level.getBlockState(bin).is(Blocks.COBBLESTONE), "second load not returned");
            level.removeBlock(at, false);
            h.assertTrue(plans.planPiece(level, at, Blocks.COBBLESTONE.defaultBlockState()), "retry refused");
            h.assertTrue(mason.find() && mason.tick(), "retry did not fetch the original piece");
            h.assertTrue(!mason.tick() && mason.finished() == 1, "expected one successful placement");
            h.assertTrue(level.getBlockState(at).is(Blocks.COBBLESTONE) && plans.at(at).isEmpty()
                    && level.isEmptyBlock(bin), "wall was not built exactly once");
            h.succeed();
        } finally {
            mason.stop();
            worker.discard();
            plans.clear(at);
        }
    }

    /** Exercise the worker strokes in reach, then check the dirt stayed in the world as a real load. */
    public static void prepareYard(GameTestHelper h, com.cybersicilian.exile_command.compat.CommonsRoles.Home home,
                                   BlockPos stand) {
        var worker = h.spawn(EntityType.COW, stand);
        worker.setNoAi(true);
        var work = new YardWork(worker);
        try {
            h.assertTrue(work.start(home), "no yard work");
            for (int i = 0; i < 45 && work.tick(); i++) {
                h.assertTrue(worker.getMainHandItem().isEmpty(), "received a free tool");
            }
            h.assertTrue(work.finished() == 3, "expected three strokes, saw " + work.finished());
            var dirt = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    worker.getBoundingBox().inflate(4), e -> e.getItem().is(Items.DIRT) && WorkLoad.belongsTo(e, home.town()));
            h.assertTrue(dirt.stream().mapToInt(e -> e.getItem().getCount()).sum() == 1, "lost or duplicated dirt");
        } finally {
            work.stop();
            worker.discard();
        }
    }

    @GameTest(template = "field", batch = "pioneer_cargo")
    public static void aCuttingEdgeKeepsItsWearBetweenLoans(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("exile_tinkers")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var blade = com.cybersicilian.exile_command.compat.CoreAssembly.form(level, CampNeeds.item(CampNeeds.BLADE), Items.FLINT);
        h.assertTrue(CampNeeds.cutter(blade) && !CampNeeds.cutter(new ItemStack(Items.IRON_SWORD))
                && !CampNeeds.cutter(new ItemStack(Items.STICK)), "wrong forage implements");
        var corner = new BlockPos(3, 11, 3);
        for (var p : BlockPos.betweenClosed(corner.below(), corner.offset(6, -1, 6))) h.setBlock(p, Blocks.STONE);
        h.assertTrue(CoreStores.ropeYard(level, h.absolutePos(corner), 4, 2), "no tool store");
        var hall = h.absolutePos(corner.offset(6, 0, 2));
        var home = new CommonsRoles.Home(UUID.randomUUID(), hall);
        var first = CrewDepot.route(level, home, blade).orElseThrow();
        h.assertTrue(first.put(level, blade.copy(), false).isEmpty(), "could not store the knapped blade");
        for (int n = 1; n <= 2; n++) {
            var source = CrewDepot.tool(level, home, CampNeeds::cutter).orElseThrow();
            var held = CoreStores.borrow(level, source, 0, CampNeeds::cutter, false);
            h.assertTrue(held.getCount() == 1 && held.getDamageValue() == n - 1
                    && CrewDepot.tool(level, home, CampNeeds::cutter).isEmpty(), "loan duplicated or restored a blade");
            var worn = CampNeeds.used(held, 1);
            h.assertTrue(worn.getDamageValue() == n && held.getDamageValue() == n - 1
                    && CampNeeds.used(worn, worn.getMaxDamage() - n).isEmpty(), "blade wear lost");
            var rack = CrewDepot.route(level, home, worn).orElseThrow();
            h.assertTrue(rack.put(level, worn, false).isEmpty(), "could not return blade");
        }
        var issued = CoreStores.takePublic(level, hall, 8, CampNeeds::cutter, 2, false);
        h.assertTrue(issued.getCount() == 1 && issued.getDamageValue() == 2, "blade was lost or renewed");
        h.succeed();
    }

    /** An interrupted miner may leave a rare cutting blank at dusk. The next shift must return it exactly once. */
    @GameTest(template = "field", batch = "pioneer_cargo")
    public static void anInterruptedLoadReturnsToPublicStock(GameTestHelper h) {
        var level = h.getLevel();
        var corner = new BlockPos(3, 11, 3);
        for (var p : BlockPos.betweenClosed(corner.below(), corner.offset(6, -1, 6))) h.setBlock(p, Blocks.STONE);
        h.assertTrue(CoreStores.ropeYard(level, h.absolutePos(corner), 4, 2), "missing yard");
        var hall = corner.offset(6, 0, 2);
        var home = new com.cybersicilian.exile_command.compat.CommonsRoles.Home(UUID.randomUUID(), h.absolutePos(hall));
        var worker = h.spawn(EntityType.COW, hall);
        worker.setNoAi(true);
        var edge = CampNeeds.item("exile_tinkers:loose_granite");
        var item = edge == Items.AIR ? Items.FLINT : edge;
        var stack = new ItemStack(item, 1);
        WorkLoad.putDown(worker, stack, home.town());
        var loads = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                worker.getBoundingBox().inflate(2), e -> e.getItem().is(item) && e.getPersistentData().hasUUID(WorkLoad.TOWN));
        h.assertTrue(loads.size() == 1 && loads.getFirst().lifespan >= 24000, "dusk load will disappear before relief");
        var original = loads.getFirst();
        h.assertTrue(WorkLoad.belongsTo(original, home.town()), "town drop may merge into a player's stack");
        var privateDrop = new ItemEntity(level, worker.getX(), worker.getY(), worker.getZ(), new ItemStack(item, 3));
        privateDrop.setNoPickUpDelay();
        privateDrop.setOnGround(true);
        h.assertTrue(level.addFreshEntity(privateDrop), "private control");
        WorkLoad.restoreReservation(privateDrop);
        // Round-trip a town drop with only the town marker, as saved before pickup reservations.
        var saved = original.saveWithoutId(new CompoundTag());
        saved.remove("Owner");
        saved.remove("UUID");
        original.discard();
        var drop = new ItemEntity(EntityType.ITEM, level);
        drop.load(saved);
        RoleGoal.onJoin(new EntityJoinLevelEvent(drop, level, true));
        h.assertTrue(drop.lifespan == original.lifespan && WorkLoad.belongsTo(drop, home.town())
                && !WorkLoad.belongsTo(drop, UUID.randomUUID()), "lost or transferred a saved reservation");
        h.assertTrue(level.addFreshEntity(drop), "cargo rejoin");
        drop.setNoPickUpDelay();
        drop.setOnGround(true);
        var relief = new Hauler(worker);
        try {
            h.assertTrue(relief.findHarvest(home) && relief.tick() && WorkLoad.cargo(worker).size() == 1
                    && drop.isRemoved(), "relief did not take the marked load");
            relief.tick();
        } finally { relief.stop(); }
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        h.assertTrue(CoreStores.publicStock(level, home.hall(), 8).getOrDefault(key, 0L) == 1L
                && !WorkLoad.recorded(worker), "the next shift did not store exactly one cutting blank");
        h.assertTrue(CoreStores.takePublic(level, home.hall(), 8, s -> s.is(item), 2, false).getCount() == 1,
                "a second blank appeared");
        h.assertTrue(privateDrop.isAlive() && privateDrop.getItem().getCount() == 3 && privateDrop.getTarget() == null,
                "a private stack changed");
        privateDrop.discard();
        h.succeed();
    }

    @GameTest(template = "field", batch = "founding_yards")
    public static void aFreshYardHasRoomForSeveralCuts(GameTestHelper h) {
        var level = h.getLevel();
        var corner = new BlockPos(3, 11, 3);
        for (var p : BlockPos.betweenClosed(corner.below(), corner.offset(5, -1, 5))) h.setBlock(p, Blocks.STONE);
        h.assertTrue(CoreStores.ropeYard(level, h.absolutePos(corner), 4, 1), "missing yard");
        var yard = h.absolutePos(corner.offset(2, 0, 2));
        BlockPos face = corner.below(2);
        h.setBlock(face, Blocks.STONE);
        h.setBlock(face.below(), Blocks.AIR);
        h.assertTrue(!Mining.safeFace(level, h.absolutePos(face)), "cut opened a shaft");
        h.setBlock(face.below(), Blocks.STONE);
        h.setBlock(face.west(), Blocks.WATER);
        h.assertTrue(!Mining.safeFace(level, h.absolutePos(face)), "cut opened a spring");
        h.setBlock(face.west(), Blocks.STONE);
        h.assertTrue(Mining.safeFace(level, h.absolutePos(face)), "dry cut was refused");
        var soil = new ItemStack(Items.DIRT, 25);
        var stone = new ItemStack(Items.COBBLESTONE, 32);
        h.assertTrue(CoreStores.deposit(level, yard, 2, soil, true).isEmpty()
                && CoreStores.publicStock(level, yard, 2).isEmpty(), "preview changed the yard");
        h.assertTrue(CoreStores.deposit(level, yard, 2, soil, false).isEmpty()
                && CoreStores.deposit(level, yard, 2, stone, false).isEmpty(), "soil crowded out stone");
        var stores = ExileServices.stockpiles();
        stores.setStockpileOwner(level, yard, UUID.randomUUID());
        try {
            h.assertTrue(!CoreStores.publicPile(level, yard)
                    && CoreStores.publicStock(level, yard, 2).isEmpty()
                    && CoreStores.deposit(level, yard, 2, soil, false).getCount() == 25
                    && DistrictStock.supplies(level, yard, 2, s -> s.is(Items.DIRT), 25, true).isEmpty(),
                    "a private pile was treated as communal");
        } finally {
            stores.setStockpileOwner(level, yard, null);
        }
        h.assertTrue(CoreStores.takePublic(level, yard, 2, s -> s.is(Items.COBBLESTONE), 32, false).getCount() == 32
                && CoreStores.takePublic(level, yard, 2, s -> s.is(Items.DIRT), 25, false).getCount() == 25
                && CoreStores.publicStock(level, yard, 2).isEmpty(), "the loads changed size");
        h.succeed();
    }

    @GameTest(template = "field", batch = "founding_relay")
    public static void aFieldHandsGrainToAHauler(GameTestHelper h) {
        var level = h.getLevel();
        var base = new BlockPos(9, 11, 5);
        for (var p : BlockPos.betweenClosed(base.offset(-4, -1, -3), base.offset(4, -1, 6))) h.setBlock(p, Blocks.STONE);
        var hall = h.absolutePos(base);
        h.setBlock(base.west(), Blocks.BARREL);
        h.setBlock(base.south(2), CoreWork.crate(false).orElseThrow());
        var out = hall.south(2);
        var data = SettlementData.get(level.getServer());
        var town = data.found(level, hall, "Harvest");
        var home = new CommonsRoles.Home(town.settlement.id, hall);
        Cow cow = h.spawn(EntityType.COW, base.south());
        cow.setNoAi(true);
        var hauler = new Hauler(cow);
        try {
            h.assertTrue(town.districts.paint(DistrictKind.FIELD, out.getX() - 2, out.getZ(), out.getX() + 2,
                    out.getZ() + 3, (x, z) -> true, hall.getX(), hall.getZ()).isPresent(), "no field");
            var load = new Harvest(home, java.util.Optional.of(out));
            load.collect(level, out, new ItemStack(Items.WHEAT, 5));
            h.assertTrue(load.handoff(level, true) == 5 && load.pack.isEmpty(), "the field kept its crop");
            h.assertTrue(hauler.findHarvest(home) && hauler.tick() && cow.getMainHandItem().is(Items.WHEAT)
                    && CoreWork.takeOut(level, out).isEmpty(), "no physical pickup");
            h.assertTrue(!hauler.tick(), "delivery did not finish");
            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity) level.getBlockEntity(hall.west());
            h.assertTrue(WorkLoad.cargo(cow).isEmpty(), "received goods still in the worker's pack");
            hauler.stop();
            h.assertTrue(barrel.countItem(Items.WHEAT) == 5 && !WorkLoad.recorded(cow),
                    "delivery failed or doubled. Stored " + barrel.countItem(Items.WHEAT));
            h.succeed();
        } finally {
            hauler.stop();
            cow.discard();
            data.forget(town.settlement.id);
        }
    }

    @GameTest(template = "field", batch = "founding_cargo")
    public static void recoverToolsAndBundlesOnce(GameTestHelper h) {
        var original = h.spawn(EntityType.COW, new BlockPos(6, 3, 5));
        var home = UUID.randomUUID();
        var pick = new ItemStack(Items.IRON_PICKAXE);
        pick.setDamageValue(27);
        original.setItemSlot(EquipmentSlot.MAINHAND, pick);
        WorkLoad.record(original, new ItemStack(Items.STICK), List.of(new ItemStack(Items.COBBLESTONE, 17)), true, home);
        var saved = original.saveWithoutId(new CompoundTag());
        saved.remove("UUID"); // fresh identity in this test level
        original.discard();
        var mob = EntityType.COW.create(h.getLevel());
        mob.load(saved);
        h.assertTrue(WorkLoad.recorded(mob) && mob.getMainHandItem().getDamageValue() == 27, "missing saved receipt or tool");
        h.assertTrue(h.getLevel().addFreshEntity(mob), "rejoin failed");
        RoleGoal.onJoin(new EntityJoinLevelEvent(mob, h.getLevel(), true));
        h.assertTrue(WorkLoad.recorded(mob), "join must defer drops until the first goal check");
        var issued = mob.getMainHandItem().copy();
        h.runAfterDelay(8, () -> recovered(h, mob, home, issued));
    }

    private static void recovered(GameTestHelper h, Cow mob, UUID home, ItemStack issued) {
        h.assertTrue(!WorkLoad.recorded(mob), "first goal check did not recover the bundle");
        WorkLoad.recover(mob);
        h.assertTrue(!WorkLoad.recorded(mob) && mob.getMainHandItem().is(Items.STICK), "original hand not restored");
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BIRCH_LOG)); // the display is not an extra log
        WorkLoad.record(mob, ItemStack.EMPTY, List.of(new ItemStack(Items.BIRCH_LOG, 6)), false, home);
        WorkLoad.recover(mob);
        WorkLoad.recover(mob);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3),
                e -> e.getPersistentData().hasUUID(WorkLoad.TOWN) && home.equals(e.getPersistentData().getUUID(WorkLoad.TOWN)));
        h.assertTrue(drops.stream().allMatch(e -> e.lifespan - e.getAge() > 24_000), "a load would vanish before relief");
        var returned = drops.stream().map(ItemEntity::getItem).toList();
        h.assertTrue(mob.getMainHandItem().isEmpty() && returned.size() == 3
                && returned.stream().anyMatch(s -> ItemStack.matches(issued, s) && s.getDamageValue() == 27)
                && returned.stream().anyMatch(s -> s.is(Items.COBBLESTONE) && s.getCount() == 17)
                && returned.stream().anyMatch(s -> s.is(Items.BIRCH_LOG) && s.getCount() == 6),
                "the recovered tools or bundles differ " + returned);
        h.succeed();
    }
}
