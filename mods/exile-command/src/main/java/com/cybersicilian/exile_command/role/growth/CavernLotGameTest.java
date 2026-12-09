package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cavern lots (#2829, on #2826): a new site in a cavern town is levelled on its chamber's floor, so a hollow in an uneven
 * floor is filled and the roof over the lot is not cut ({@link BuildWork#earthworks}), and no building is placed under a
 * roof lower than its top ({@link Sites#origin}). Each builds its own cavern past the field template (the street
 * tests' {@link StreetGrowthGameTest#ground}), so each runs in its own batch; the plans are the settlement test's.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CavernLotGameTest {
    private static final Blueprint HOUSE = SettlementGameTest.bp("cottage", 7, 7, 1, "farmer");
    /** Ten blocks tall: taller than the low chamber's roof. */
    private static final Blueprint TOWER = SettlementGameTest.bp("tower", 7, 10, 7, 1, "farmer");

    private CavernLotGameTest() {
    }

    /**
     * A chamber floor at y 2 with a pit two deep and a bump one high inside a house's lot, under a roof at y 11: the
     * site's earthworks fill the pit from its bottom, cut the bump, and touch nothing at the roof.
     */
    @GameTest(template = "field", timeoutTicks = 20, batch = "growth_cavern_earthworks")
    public static void aCavernLotIsFilledOnItsFloorAndItsRoofKept(GameTestHelper h) {
        StreetGrowthGameTest.ground(h, 0, 20, 0, 20, 1, 9);
        Set<Long> pit = new HashSet<>();
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++) {
                for (int y = 0; y <= 1; y++) {
                    h.setBlock(x, y, z, Blocks.AIR);
                    pit.add(h.absolutePos(new BlockPos(x, y, z)).asLong());
                }
            }
        }
        h.setBlock(7, 2, 3, Blocks.STONE);
        BlockPos bump = h.absolutePos(new BlockPos(7, 2, 3));
        ServerLevel level = h.getLevel();
        Blueprint.Variant v = HOUSE.variants().get(0);
        Blueprint.Stage stage = v.stage(0).orElseThrow();
        BlockPos origin = h.absolutePos(new BlockPos(2, 2 + stage.ground(), 2));
        TownBuilds.Site site = new TownBuilds.Town().add(HOUSE.id(), v.name(), origin, Rotation.NONE);
        int floor = h.absolutePos(new BlockPos(0, 2, 0)).getY();
        Optional<BuildWork.Earthworks> e = BuildWork.earthworks(level, site, new BuildWork.Job(HOUSE, v, stage, List.of()),
                LiveGround.cavern(level, floor));
        if (e.isEmpty()) {
            h.fail("the lot should be loaded");
            return;
        }
        Set<Long> fills = new HashSet<>();
        e.get().fills().forEach(p -> fills.add(p.asLong()));
        if (!fills.equals(pit)) {
            h.fail("the pit's " + pit.size() + " spots should be filled, and nothing else; got " + e.get().fills());
            return;
        }
        if (!e.get().cuts().equals(List.of(bump))) {
            h.fail("only the bump at " + bump + " should be cut (the roof kept), got " + e.get().cuts());
            return;
        }
        h.succeed();
    }

    /**
     * A cavern town under a roof at y 9 over its floor at y 2: a ten-block tower finds no lot anywhere (and opens no
     * street for one), while a six-block cottage lines the street as usual.
     */
    @GameTest(template = "field", timeoutTicks = 20, batch = "growth_cavern_headroom")
    public static void aLowRoofTurnsAwayATallBuilding(GameTestHelper h) {
        StreetGrowthGameTest.ground(h, 0, 40, 0, 40, 1, 7);
        ServerLevel level = h.getLevel();
        BlockPos hall = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Lowvault");
        UUID id = town.settlement.id;
        BlockPos a = h.absolutePos(new BlockPos(20, 1, 4)), b = h.absolutePos(new BlockPos(20, 1, 36));
        if (town.districts.road(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()}),
                Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ()).isEmpty()) {
            h.fail("the cavern street could not be drawn");
            return;
        }
        TownBuilds.Town t = TownBuilds.get(level).town(id);
        BlockPos lo = h.absolutePos(new BlockPos(0, 1, 0)), hi = h.absolutePos(new BlockPos(40, 9, 40));
        t.walls = new CavernRooms.Walls(BoundingBox.fromCorners(lo, hi), hall.getY(), Optional.empty(), List.of());
        Optional<Sites.Placement> tower = Sites.find(level, StreetGrowthGameTest.view(level, id), TOWER, TOWER.variants().get(0), List.of());
        if (tower.isPresent()) {
            h.fail("a tower taller than the roof should find no lot, got " + tower.get());
            return;
        }
        long roads = town.districts.all().stream().filter(d -> d.kind.crosses()).count();
        if (roads != 1) {
            h.fail("no street should be opened for a building that fits nowhere, got " + roads + " roads");
            return;
        }
        Optional<Sites.Placement> house = Sites.find(level, StreetGrowthGameTest.view(level, id), HOUSE, HOUSE.variants().get(0), List.of());
        if (house.isEmpty()) {
            h.fail("a cottage under the roof should still find a lot");
            return;
        }
        int roof = h.absolutePos(new BlockPos(0, 9, 0)).getY();
        if (house.get().origin().getY() + HOUSE.variants().get(0).stage(0).orElseThrow().size().getY() > roof) {
            h.fail("the cottage should stand under the roof at " + roof + ", origin " + house.get().origin());
            return;
        }
        h.succeed();
    }
}
