package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class FloorRouteGameTest {
    private FloorRouteGameTest() {}

    @GameTest(template = "empty")
    public static void searchAndPersistence(GameTestHelper h) {
        var start = new FloorRoute.Point(0, 0, 0);
        var end = new FloorRoute.Point(2, 0, 0);
        FloorRoute.Probe flat = (a, b) -> b.y() == 0 && b.z() == 0 && b.x() >= 0 && b.x() <= 2
                ? FloorRoute.Cell.OPEN : FloorRoute.Cell.BLOCKED;
        var search = new FloorRoute.Search(start, end, 10, flat);
        h.assertTrue(search.step(1).isEmpty(), "search yields between ticks");
        var found = search.step(10).orElseThrow();
        h.assertTrue(found.status() == FloorRoute.Status.FOUND && found.points().size() == 3, "flat route");
        var pending = FloorRoute.find(start, end, 10, (a, b) -> b.x() == 1 && b.y() == 0 && b.z() == 0
                ? FloorRoute.Cell.PENDING : flat.check(a, b));
        h.assertTrue(pending.status() == FloorRoute.Status.PENDING, "unloaded segment is pending");
        var blocked = FloorRoute.find(start, end, 10, (a, b) -> b.x() == 1 ? FloorRoute.Cell.BLOCKED : flat.check(a, b));
        h.assertTrue(blocked.status() == FloorRoute.Status.BLOCKED, "obstacle blocks route");
        h.assertTrue(FloorRoute.find(start, end, 1, flat).status() == FloorRoute.Status.LIMIT, "budget is not blocked");
        TreadRoutes routes = new TreadRoutes();
        var a = new BlockPos(0, 0, 0); var b = new BlockPos(2, 0, 0);
        List<BlockPos> path = List.of(a, new BlockPos(1, 0, 0), b);
        h.assertTrue(routes.put(path), "store route");
        h.assertFalse(routes.put(path.reversed()), "reverse duplicate refused");
        h.assertFalse(routes.put(List.of(a, b)), "gap refused");
        routes.remember(a, "Station");
        routes.remember(a, "Duplicate");
        var stationA = new BlockPos(-20, 0, 0); var stationB = new BlockPos(20, 0, 0);
        h.assertTrue(routes.putBetween(stationA, stationB, path), "station pair owns its approaches");
        h.assertFalse(routes.putBetween(stationB, stationA, path.reversed()), "station pair is idempotent");
        TreadRoutes.Road road = routes.roads().stream().filter(r -> r.from().equals(stationA)).findFirst().orElseThrow();
        routes.markInstalled(road, 1);
        routes.markCaravan(road);
        routes.rememberSign(road, true, a.north());
        routes.rememberSign(road, true, a.south());
        TreadRoutes restored = TreadRoutes.load(routes.save(new CompoundTag(), h.getLevel().registryAccess()),
                h.getLevel().registryAccess());
        h.assertTrue("Station".equals(restored.stations().get(a.asLong())), "station survives reload without duplication");
        h.assertTrue(restored.route(a, b).orElseThrow().equals(path), "reload forward");
        h.assertTrue(restored.route(b, a).orElseThrow().equals(path.reversed()), "reload reverse");
        h.assertTrue(restored.route(stationB, stationA).orElseThrow().equals(path.reversed()), "station pair reload");
        TreadRoutes.Road savedRoad = restored.roads().stream().filter(r -> r.from().equals(stationA)).findFirst().orElseThrow();
        h.assertTrue(restored.installed(savedRoad, 1) && !restored.installed(savedRoad, 0), "placement bits survive reload");
        h.assertTrue(restored.sign(savedRoad, true).orElseThrow().equals(a.north()), "sign identity survives reload");
        h.assertTrue(restored.hasCaravan(savedRoad), "caravan identity survives reload");
        h.succeed();
    }
}
