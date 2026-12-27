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
        var found = FloorRoute.find(start, end, 10, flat);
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
        TreadRoutes restored = TreadRoutes.load(routes.save(new CompoundTag(), h.getLevel().registryAccess()),
                h.getLevel().registryAccess());
        h.assertTrue("Station".equals(restored.stations().get(a.asLong())), "station survives reload without duplication");
        h.assertTrue(restored.route(a, b).orElseThrow().equals(path), "reload forward");
        h.assertTrue(restored.route(b, a).orElseThrow().equals(path.reversed()), "reload reverse");
        h.succeed();
    }
}
