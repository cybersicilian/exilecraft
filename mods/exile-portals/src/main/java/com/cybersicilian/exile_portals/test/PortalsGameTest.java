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
 * Turn (NONE, FLIP, YAW), an item crosses through the real server tick, and a window's far box lies behind its plane;
 * a pool's way back keeps its cells and only light-moving changes resend far light (#2993).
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
    public static void descentReturnOnlyShowsTheShaft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 top = helper.absoluteVec(new Vec3(2.5, 3, 2.5)), below = top.add(0, -2, 0);
        PortalsBridge bridge = new PortalsBridge();
        Link descent = new Link(level, Face.floor(top, 3, 3), level.dimension(), below, Turn.NONE,
                true, false, "exile_portals:test_descent", List.of(), false);
        List<UUID> ids = bridge.open(descent);
        try {
            Windows windows = Windows.get(level);
            Window back = windows.get(ids.get(1));
            if (!windows.get(ids.get(0)).crosses() || back.crosses()) {
                helper.fail("Only the downward link should carry entities");
                return;
            }
            ItemEntity item = new ItemEntity(level, below.x, below.y, below.z, new ItemStack(Items.STONE));
            Vec3 velocity = item.getDeltaMovement();
            Crossings.cross(level.getServer(), back, item, new Vec3(0, 1, 0));
            if (!item.position().equals(below) || !item.getDeltaMovement().equals(velocity)) {
                helper.fail("A look back up the shaft moved an item");
                return;
            }
        } finally {
            bridge.close(level, ids.get(0));
        }
        helper.succeed();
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

    /** #2993: a pool's way back is cut to the pool's cells at the far end, not its bounding rectangle. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aPoolsWayBackKeepsItsCells(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // An L of three columns: its bounding box holds a fourth that is not part of the pool.
        java.util.Set<BlockPos> pool = java.util.Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(0, 0, 1));
        Face face = Face.floorCells(pool, 200);
        Vec3 dest = face.center().add(100, -150, 40);
        Window fwd = Window.of(new Link(level, face, level.dimension(), dest, Turn.NONE, true, false, "t", List.of()),
                UUID.randomUUID(), java.util.Optional.empty());
        Window back = fwd.reverse(UUID.randomUUID(), true);
        java.util.Set<BlockPos> want = java.util.Set.of(new BlockPos(100, 50, 40), new BlockPos(101, 50, 40), new BlockPos(100, 50, 41));
        if (!java.util.Set.copyOf(back.cells()).equals(want)) {
            helper.fail("The way back should be the pool's three columns at the far end: " + back.cells());
            return;
        }
        if (back.quads().size() != 3 || back.covers(new Vec3(101.5, 50, 41.5), 0) || !back.covers(new Vec3(100.5, 50, 41.5), 0)) {
            helper.fail("The way back should cover the pool's columns and not the corner the L leaves out");
            return;
        }
        Window turned = Window.of(new Link(level, face, level.dimension(), dest, Turn.YAW_90, true, false, "t", List.of()),
                UUID.randomUUID(), java.util.Optional.empty()).reverse(UUID.randomUUID(), true);
        if (turned.cells().size() != 3) {
            helper.fail("A turned pool keeps three columns on the way back: " + turned.cells());
            return;
        }
        Window offGrid = Window.of(new Link(level, face, level.dimension(), dest.add(0.25, 0, 0), Turn.NONE, true, false, "t",
                List.of()), UUID.randomUUID(), java.util.Optional.empty()).reverse(UUID.randomUUID(), true);
        if (!offGrid.cells().isEmpty()) {
            helper.fail("A far end off the block grid cannot be cut to columns; the way back stays a rectangle");
            return;
        }
        helper.succeed();
    }

    /** #2993: only a change that gives off or blocks light asks for the far light to be sent again. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void onlyLightMovingChangesResendLight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var torch = net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState();
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var deepslate = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
        if (!com.cybersicilian.exile_portals.far.FarViewers.movesLight(level, at, air, torch)
                || !com.cybersicilian.exile_portals.far.FarViewers.movesLight(level, at, stone, air)) {
            helper.fail("A torch set down and a wall opened both move light");
            return;
        }
        if (com.cybersicilian.exile_portals.far.FarViewers.movesLight(level, at, stone, deepslate)
                || com.cybersicilian.exile_portals.far.FarViewers.movesLight(level, at, stone, stone)) {
            helper.fail("Stone swapped for deepslate moves no light");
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
