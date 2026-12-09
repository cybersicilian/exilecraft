package com.cybersicilian.exile_portals.test;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.cybersicilian.exile_portals.ExilePortals;
import com.cybersicilian.exile_portals.PortalsBridge;
import com.cybersicilian.exile_portals.cross.Crossings;
import com.cybersicilian.exile_portals.far.BoxPlan;
import com.cybersicilian.exile_portals.window.Window;
import com.cybersicilian.exile_portals.window.Windows;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Exile Portals (#1572): windows pair and survive a save and load, crossings turn speed and heading by the window's
 * Turn (NONE, FLIP, YAW), an item crosses through the real server tick, and a window's far box lies behind its plane.
 */
@GameTestHolder(ExilePortals.MODID)
@PrefixGameTestTemplate(false)
public final class PortalsGameTest {
    private PortalsGameTest() {
    }

    private static Link link(ServerLevel level, Vec3 center, Vec3 dest, Turn turn, String tag) {
        return new Link(level, Face.floor(center, 3, 3), level.dimension(), dest, turn, true, false, tag, List.of());
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void windowsPairAndSurviveSaveLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PortalsBridge bridge = new PortalsBridge();
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 3, 2.5)), far = near.add(100, 40, 0);
        List<UUID> ids = bridge.open(link(level, near, far, Turn.FLIP, "exile_portals:test_pair"));
        Windows windows = Windows.get(level);
        Window fwd = windows.get(ids.get(0)), back = windows.get(ids.get(1));
        if (ids.size() != 2 || fwd == null || back == null) {
            helper.fail("A both-ways link should open two windows in this level, got " + ids);
            return;
        }
        if (!fwd.pair().equals(java.util.Optional.of(back.id())) || !back.pair().equals(java.util.Optional.of(fwd.id()))) {
            helper.fail("The two windows should name each other");
            return;
        }
        if (!back.center().equals(far) || back.turn() != Turn.FLIP || !back.farCenter().equals(near)) {
            helper.fail("The way back should stand at the far end and lead to the near one, turned back");
            return;
        }
        if (!back.normal().equals(fwd.farView())) {
            helper.fail("The way back should face into the far box: " + back.normal() + " vs " + fwd.farView());
            return;
        }
        if (!bridge.open(link(level, near, far, Turn.FLIP, "exile_portals:test_pair")).equals(ids)) {
            helper.fail("Opening the same link twice should return the same windows");
            return;
        }
        Windows loaded = Windows.load(windows.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        if (!loaded.get(fwd.id()).equals(fwd) || !loaded.get(back.id()).equals(back)) {
            helper.fail("Windows should come back from a save unchanged");
            return;
        }
        bridge.close(level, ids.get(0));
        if (windows.get(fwd.id()) != null || windows.get(back.id()) != null) {
            helper.fail("Closing a window should close its pair");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void crossingsTurnSpeedAndHeading(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = new Vec3(0.5, 200, 0.5), dest = new Vec3(100.5, 50, 100.5);
        Vec3 feet = new Vec3(0.5, 199.4, 0.7), v = new Vec3(0, -0.5, 0.1);
        Window none = Window.of(link(level, c, dest, Turn.NONE, "t"), UUID.randomUUID(), java.util.Optional.empty());
        Window flip = Window.of(link(level, c, dest, Turn.FLIP, "t"), UUID.randomUUID(), java.util.Optional.empty());
        Window yaw = Window.of(link(level, c, dest, Turn.YAW_90, "t"), UUID.randomUUID(), java.util.Optional.empty());
        Crossings.Arrival a = Crossings.arrival(none, feet, v, 30, 10);
        if (!close(a.pos(), 100.5, 49.4, 100.7) || !close(a.velocity(), 0, -0.5, 0.1) || a.yaw() != 30 || a.pitch() != 10) {
            helper.fail("NONE should only move the player: " + a);
            return;
        }
        a = Crossings.arrival(flip, feet, v, 30, 10);
        if (!close(a.pos(), 100.5, 50.6, 100.3) || !close(a.velocity(), 0, 0.5, -0.1) || a.yaw() != 150 || a.pitch() != -10) {
            helper.fail("FLIP should come up out of the far floor, still rising: " + a);
            return;
        }
        a = Crossings.arrival(yaw, feet, new Vec3(1, 0, 0), 30, 10);
        if (!close(a.velocity(), 0, 0, -1) || a.yaw() != -60 || a.pitch() != 10) {
            helper.fail("YAW_90 should send +x to -z and lower the yaw by 90: " + a);
            return;
        }
        if (!none.passes(new Vec3(0.5, 200.2, 0.5), new Vec3(0.5, 199.8, 0.5), 0) || none.passes(new Vec3(5.5, 200.2, 0.5),
                new Vec3(5.5, 199.8, 0.5), 0) || none.passes(new Vec3(0.5, 199.8, 0.5), new Vec3(0.5, 200.2, 0.5), 0)) {
            helper.fail("A move crosses front to back inside the hole only");
            return;
        }
        helper.succeed();
    }

    private static boolean close(Vec3 v, double x, double y, double z) {
        return v.distanceToSqr(x, y, z) < 1.0E-6;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anItemCrossesByTheServerTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PortalsBridge bridge = new PortalsBridge();
        Vec3 near = helper.absoluteVec(new Vec3(4, 3, 4)), far = near.add(12, 0, 0);
        UUID id = bridge.open(link(level, near, far, Turn.NONE, "exile_portals:test_item")).get(0);
        ItemEntity item = new ItemEntity(level, near.x, near.y + 2, near.z, new ItemStack(Items.STICK));
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        helper.onEachTick(() -> {
            if (!level.getEntitiesOfClass(ItemEntity.class, new AABB(far, far).inflate(4, 6, 4)).isEmpty()) {
                bridge.close(level, id);
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theFarBoxLiesBehindThePlane(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 dest = new Vec3(100.5, 50, 100.5);
        Window w = Window.of(link(level, new Vec3(0.5, 200, 0.5), dest, Turn.NONE, "t"), UUID.randomUUID(), java.util.Optional.empty());
        BoxPlan plan = BoxPlan.of(w, level.getMinBuildHeight(), level.getMaxBuildHeight());
        if (!plan.contains(new BlockPos(100, 40, 100)) || plan.contains(new BlockPos(100, 80, 100))) {
            helper.fail("A window looking down should box the sections below its far end, not above: " + plan);
            return;
        }
        if (plan.sectionCount() > 150) {
            helper.fail("The far box should stay small: " + plan.sectionCount() + " sections");
            return;
        }
        helper.succeed();
    }
}
