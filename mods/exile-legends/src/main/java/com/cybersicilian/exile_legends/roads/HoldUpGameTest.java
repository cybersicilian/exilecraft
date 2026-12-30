package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Highway Robbery (#1501): a peddler on the road with goods, used with a weapon drawn, is held up and not traded
 * with; at the hold-up's end it hands over half its goods, and that trains Highway Robbery. Unarmed, or at a peddler
 * with nothing to give, there is no hold-up. The three seconds at weapon-point are the tick's and are not waited out
 * here: the end is called as the tick calls it.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HoldUpGameTest {
    private HoldUpGameTest() {}

    @GameTest(template = "ferry_crossing", timeoutTicks = 40, skyAccess = true)
    public static void aLadenPeddlerHeldUpHandsOverHalfAndItTrainsTheSkill(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        RoadsData data = RoadsData.get(level.getServer());
        BlockPos from = h.absolutePos(new BlockPos(1, 0, 2)), to = h.absolutePos(new BlockPos(22, 0, 2));
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "Hither", "Yon", level.dimension().location().toString(), from.getX() + 0.5, from.getZ() + 0.5,
                to.getX() + 0.5, to.getZ() + 0.5, 0, 1);
        t.route = Route.straight(from.getX(), from.getZ(), to.getX(), to.getZ());
        data.travelers.add(t);
        TravelerEntity w = RoadsManager.spawn(level, t, t.fromX, t.fromZ);
        ServerPlayer p = MockPlayers.join(h, "robber");
        try {
            if (w == null) {
                h.fail("the peddler could not be put on the road");
                return;
            }
            p.moveTo(w.getX() + 1, w.getY(), w.getZ());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            if (HoldUp.draw(level, w, p)) {
                h.fail("a peddler with nothing to give is not held up");
                return;
            }
            t.cargo.put("grain", 8);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (HoldUp.draw(level, w, p)) {
                h.fail("with no weapon drawn the use is left to trading");
                return;
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            if (!HoldUp.draw(level, w, p)) {
                h.fail("armed, at a laden peddler, it is a hold-up");
                return;
            }
            Skill robbery = Skill.require("highway_robbery");
            long xp = ExileXp.of(p).xp(robbery);
            int handed = HoldUp.deliver(level, w, p);
            if (handed != 4 || t.cargoUnits() != 4) {
                h.fail("the peddler hands over half its goods: handed " + handed + ", left " + t.cargoUnits());
                return;
            }
            if (ExileXp.of(p).xp(robbery) <= xp) {
                h.fail("goods handed over at weapon-point train Highway Robbery");
                return;
            }
            h.succeed();
        } finally {
            data.travelers.remove(t);
            if (w != null) w.discard();
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 40, skyAccess = true)
    public static void scatterOnlyDebitsGoodsThatFall(GameTestHelper h) {
        var level = h.getLevel();
        var data = RoadsData.get(level.getServer());
        var from = h.absolutePos(new BlockPos(1,0,2));
        var to = h.absolutePos(new BlockPos(22,0,2));
        var t = new Traveler(UUID.randomUUID(),Traveler.Role.PEDDLER,UUID.randomUUID(),UUID.randomUUID(),
                "Hither","Yon",level.dimension().location().toString(),from.getX()+.5,from.getZ()+.5,
                to.getX()+.5,to.getZ()+.5,RoadsManager.now(level.getServer()),1);
        t.route = Route.straight(from.getX(),from.getZ(),to.getX(),to.getZ());
        data.travelers.add(t);
        var w = RoadsManager.spawn(level,t,t.fromX,t.fromZ);
        var p = MockPlayers.join(h,"spill_test");
        try {
            if (w == null) { h.fail("peddler did not spawn"); return; }
            p.moveTo(w.getX()+1,w.getY(),w.getZ());
            var box=w.getBoundingBox();
            var top=box.getCenter().add(0,box.getYsize()/2+1,0);
            h.assertTrue(PackTrain.overhead(box,top.add(-8,0,0),top.add(8,0,0)), "one tick crossing");
            h.assertFalse(PackTrain.overhead(box,top,top) || PackTrain.overhead(box,top.add(0,5,0),top.add(8,5,0))
                    || PackTrain.overhead(box,top.add(-8,-2,0),top.add(8,-2,0)), "stationary, high or below");
            PackTrain.accompany(level,w);
            var mules = PackTrain.crew(w);
            h.assertTrue(!mules.isEmpty(),"at least one pack animal has room");
            for (var mule:mules) {
                h.assertFalse(mule.shouldBeSaved() || mule.canBeLeashed(),"a trip mule cannot be kept");
                mule.scatter();
                h.assertTrue(mule.getDeltaMovement().horizontalDistanceSqr()>.05,"mule bolts");
            }
            CaravanRoads.dropCart(w,t.id);
            h.assertTrue(PackTrain.crew(w).isEmpty(),"train retires with the cart");
            t.cargo.put("test_unmapped",7);
            h.assertTrue(RoadAgent.spook(level,w,p) == 0 && t.cargoUnits() == 7,"unmapped goods stay aboard");
            t.cargo.put("grain",9);
            int spilled = RoadAgent.spook(level,w,p);
            var grain = RoadGoods.INSTANCE.item("grain").orElseThrow();
            int seen = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    w.getBoundingBox().inflate(1),item -> item.getItem().is(grain)).stream().mapToInt(item -> item.getItem().getCount()).sum();
            h.assertTrue(spilled == 3 && seen == 3 && t.cargo.get("grain") == 6 && t.cargo.get("test_unmapped") == 7,
                    "three of nine units fall, no other loss");
            h.assertTrue(RoadAgent.spook(level,w,p) == 0 && t.cargoUnits()==13,"a repeat hit cannot scatter another load");
            t.cargo.put("grain",400);
            h.assertTrue(RoadAgent.spill(w,t,"grain",100,true)==64 && t.cargo.get("grain")==336,
                    "the rest of a large shipment stays on the road");
            var memory = new RoadMemory();
            memory.scatter(t,t.departDay);
            memory.pay(t,from.asLong(),t.departDay);
            memory.feared.add(new RoadMemory.Named(t.dimension,t.fromX,t.fromZ,0));
            var tag = new net.minecraft.nbt.CompoundTag();
            memory.save(tag);
            var loaded = new RoadMemory();
            loaded.load(tag);
            h.assertTrue(loaded.scattered(t.id) && loaded.paid(t.id,from.asLong()) && !loaded.paid(t.id,to.asLong())
                    && loaded.feared.equals(memory.feared),"reloading preserves trip and sign boundaries");
            loaded.prune(8,t.departDay+5,java.util.List.of(t));
            h.assertTrue(loaded.feared.isEmpty() && loaded.scattered(t.id),"a slow trip keeps its receipts");
            loaded.prune(8,t.departDay+5,java.util.List.of());
            h.assertFalse(loaded.scattered(t.id),"settled receipts retire");
        } finally {
            data.travelers.remove(t);
            if (w != null) w.discard();
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /**
     * Legend of the Road's other half: where the masked thief was named the road is feared, and a peddler put on it
     * walks with a rider where it walked alone. A road nobody was named on is walked as before.
     */
    @GameTest(template = "ferry_crossing", timeoutTicks = 40, skyAccess = true)
    public static void aFearedRoadIsRiddenWithAnEscort(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        RoadsData data = RoadsData.get(level.getServer());
        BlockPos from = h.absolutePos(new BlockPos(1, 0, 2)), to = h.absolutePos(new BlockPos(22, 0, 2));
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "Hither", "Yon", level.dimension().location().toString(), from.getX() + 0.5, from.getZ() + 0.5,
                to.getX() + 0.5, to.getZ() + 0.5, 0, 1);
        t.route = Route.straight(from.getX(), from.getZ(), to.getX(), to.getZ());
        data.travelers.add(t);
        TravelerEntity w = null;
        var old = java.util.List.copyOf(data.memory.feared);
        try {
            data.memory.feared.clear();
            w = RoadsManager.spawn(level, t, t.fromX, t.fromZ);
            if (w == null) {
                h.fail("the peddler could not be put on the road");
                return;
            }
            if (RoadsManager.followers(t.id) != 0) {
                h.fail("on a road nobody fears a peddler walks alone");
                return;
            }
            RoadsManager.takeAway(level, t.id, w);
            RoadAgent.named(level, from);
            w = RoadsManager.spawn(level, t, t.fromX, t.fromZ);
            if (w == null) {
                h.fail("the peddler could not be put back on the road");
                return;
            }
            if (RoadsManager.followers(t.id) != 1) {
                h.fail("where the Legend was named a peddler takes one rider: " + RoadsManager.followers(t.id));
                return;
            }
            h.succeed();
        } finally {
            data.memory.feared.clear();
            data.memory.feared.addAll(old);
            data.travelers.remove(t);
            RoadsManager.takeAway(level, t.id, w);
        }
    }
}
