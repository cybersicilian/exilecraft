package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Streets that grow with a town (#2826, on #2816): a town whose every road is lined opens a new street off one, drawn as
 * its road together with the house that first lines it ({@link StreetGrowth}); and a cavern town lines its drawn street
 * on its chamber's floor, not on the surface over its roof ({@link LiveGround}). Each builds its own ground past the
 * field template, so each runs in its own batch; the house is the settlement test's own 7 by 7 plan, so neither needs
 * the converted data.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class StreetGrowthGameTest {
    private static final Blueprint HOUSE = SettlementGameTest.bp("cottage", 7, 7, 1, "farmer");

    private StreetGrowthGameTest() {
    }

    /**
     * A road of 15 whose flanks and ends are fields but for a gap of five north of its middle: growth's next house finds
     * no roadside lot, so a narrow street branches off the road through the gap and is drawn with it, and the house
     * stands beside that street past the fields, off it, its front to it, on the ground's level.
     */
    @GameTest(template = "field", timeoutTicks = 20, batch = "growth_street_opens")
    public static void aFullTownOpensANewStreetWithItsFirstHouse(GameTestHelper h) {
        ground(h, 0, 44, 2, 56, 1, -1);
        ServerLevel level = h.getLevel();
        BlockPos hall = h.absolutePos(new BlockPos(20, 2, 50));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Branchley");
        BlockPos a = h.absolutePos(new BlockPos(14, 1, 40)), b = h.absolutePos(new BlockPos(26, 1, 40));
        Optional<Districts.District> road = town.districts.road(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()}),
                Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ());
        if (road.isEmpty()) {
            h.fail("the old road could not be drawn");
            return;
        }
        // Fields along both flanks and past both ends, leaving x 18..22 open north of the road: too narrow for a lot.
        for (int[] f : new int[][] {{8, 28, 17, 38}, {23, 28, 36, 38}, {8, 42, 36, 52}, {28, 39, 36, 41}, {8, 39, 12, 41}}) {
            BlockPos p = h.absolutePos(new BlockPos(f[0], 1, f[1])), q = h.absolutePos(new BlockPos(f[2], 1, f[3]));
            town.districts.paint(DistrictKind.FIELD, p.getX(), p.getZ(), q.getX(), q.getZ(), (x, z) -> true, hall.getX(), hall.getZ());
        }
        CommonsTowns.View view = view(level, town.settlement.id);
        List<Sites.Rect> taken = List.of();
        BlockPos mid = h.absolutePos(new BlockPos(20, 1, 30));
        Blueprint.Stage stage = HOUSE.variants().get(0).stage(0).orElseThrow();
        int orientation = HOUSE.variants().get(0).orientation();
        TownPlan.Ground ground = LiveGround.of(level, view);
        int[] centre = {mid.getX(), mid.getZ()};
        if (Sites.roadside(level, view, stage, orientation, taken, DistrictKind.RESIDENTIAL, false, centre, ground).isPresent()) {
            h.fail("the old road's flanks should be full");
            return;
        }
        Optional<Sites.Placement> at = StreetGrowth.open(level, view, stage, orientation, taken, DistrictKind.RESIDENTIAL, false, centre, ground);
        if (at.isEmpty()) {
            h.fail("a full town should open a new street with its next house");
            return;
        }
        List<Districts.District> roads = town.districts.all().stream().filter(d -> d.kind.crosses()).toList();
        Optional<Districts.District> opened = roads.stream().filter(d -> d.id != road.get().id).findFirst();
        if (roads.size() != 2 || opened.isEmpty()) {
            h.fail("the new street should be drawn as the town's second road, got " + roads.size() + " roads");
            return;
        }
        lines(h, at.get(), stage, orientation, opened.get().cells, List.of(road.get().cells, opened.get().cells), hall.getY() - 1);
    }

    /**
     * A cavern town under a roof of rock: its drawn street lies on the chamber's floor, and growth's next house lines it
     * there, at the floor's level, not on the roof the heightmap reads.
     */
    @GameTest(template = "field", timeoutTicks = 20, batch = "growth_street_cavern")
    public static void aCavernTownLinesItsStreetOnItsFloor(GameTestHelper h) {
        ground(h, 0, 40, 0, 40, 1, 9);
        ServerLevel level = h.getLevel();
        BlockPos hall = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Underlane");
        UUID id = town.settlement.id;
        BlockPos a = h.absolutePos(new BlockPos(20, 1, 4)), b = h.absolutePos(new BlockPos(20, 1, 36));
        Optional<Districts.District> road = town.districts.road(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()}),
                Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ());
        if (road.isEmpty()) {
            h.fail("the cavern street could not be drawn");
            return;
        }
        TownBuilds.Town t = TownBuilds.get(level).town(id);
        BlockPos lo = h.absolutePos(new BlockPos(0, 1, 0)), hi = h.absolutePos(new BlockPos(40, 11, 40));
        t.walls = new CavernRooms.Walls(BoundingBox.fromCorners(lo, hi), hall.getY(), Optional.empty(), List.of());
        Optional<Sites.Placement> at = Sites.find(level, view(level, id), HOUSE, HOUSE.variants().get(0), List.of());
        if (at.isEmpty()) {
            h.fail("no lot for the cavern town's house by its street");
            return;
        }
        Blueprint.Stage stage = HOUSE.variants().get(0).stage(0).orElseThrow();
        lines(h, at.get(), stage, HOUSE.variants().get(0).orientation(), road.get().cells, List.of(road.get().cells), hall.getY() - 1);
    }

    /** Checks the house stands off every road, its front's doorstep on {@code street}, its origin at {@code y}; succeeds. */
    private static void lines(GameTestHelper h, Sites.Placement at, Blueprint.Stage stage, int orientation, Cells street,
                              List<Cells> roads, int y) {
        int[] fp = StageSteps.footprint(stage.size(), at.rotation());
        Sites.Rect lot = new Sites.Rect(at.origin().getX(), at.origin().getZ(), at.origin().getX() + fp[0], at.origin().getZ() + fp[1]);
        if (Sites.onRoad(lot, roads)) {
            h.fail("the house stands on a road: " + lot);
            return;
        }
        int[] door = Sites.ahead(lot, Sites.faces(orientation, at.rotation()), 1 + Sites.GAP);
        if (!street.contains(door[0], door[1])) {
            h.fail("the house should face the street: " + lot + " " + at.rotation());
            return;
        }
        if (at.origin().getY() != y) {
            h.fail("the house should stand on the ground's level, origin y " + y + ", got " + at.origin().getY());
            return;
        }
        h.succeed();
    }

    /**
     * Stone to {@code floor}, air over it; with {@code roof} past 0, two courses of stone {@code roof} blocks up, over
     * the whole of x0..x1, z0..z1 (relative, inclusive).
     */
    private static void ground(GameTestHelper h, int x0, int x1, int z0, int z1, int floor, int roof) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = -1; y <= floor + (roof > 0 ? roof + 2 : 8); y++) {
                    boolean rock = y <= floor || roof > 0 && y > floor + roof;
                    h.setBlock(x, y, z, rock ? Blocks.STONE : Blocks.AIR);
                }
                if (roof <= 0) h.setBlock(x, floor, z, Blocks.DIRT);
            }
        }
    }

    private static CommonsTowns.View view(ServerLevel level, UUID id) {
        return CommonsTowns.in(level).stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
    }
}
