package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Districts D8 (#2450, docs/plans/districts.md § 6): a town short a bedroom raises a house in its residential district,
 * and a newcomer moves in. The house is the smallest converted building of the residential kind whose first stage holds
 * a bed. The town has no free bedroom, so growth reads it as short and weighs every stage with beds up
 * ({@code VillageGrowth.weight}, JUnit {@code needsWeighCandidates}); the house is placed where growth places it
 * ({@link Sites#find}), wholly inside the painted quarter; the town's builders raise it from the barrels; the room ledger
 * then counts its bedroom free, and a newcomer takes it, as the daily step's arrivals do ({@code Settlement.settle}).
 * A road is drawn north to south through the quarter's middle (#2748): the house goes on a lot beside it, off its cells,
 * within {@link Sites#MARGIN} of it and with its front turned to it ({@link Sites#roadside}).
 * Runs in its own batch: the house stands past the field template.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class ResidentialGameTest {
    /** The quarter's corner, east of the hall's clearing. */
    private static final int X0 = 14, Z0 = 0;
    private static final int BUILDERS = 6;

    private ResidentialGameTest() {
    }

    /** A residential blueprint's variant whose first stage holds a bed, and that stage's steps. */
    private record House(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, StageSteps.Steps steps) {
    }

    @GameTest(template = "field", timeoutTicks = 12000, batch = "growth_residential")
    public static void aTownShortABedroomRaisesAHouseInItsQuarterAndANewcomerMovesIn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<House> found = house(level);
        if (found.isEmpty()) {
            h.fail("no converted residential blueprint whose first stage holds a bed and loads");
            return;
        }
        House house = found.get();
        int side = 2 * Math.max(house.stage().size().getX(), house.stage().size().getZ()) + 4;
        // The quarter lies past the field template, whose chunks alone the runner keeps ticking: all the test's ground ticks.
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + side + 2, 16, Z0 + side + 2));
        RaiseGameTest.ownGround(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + side + 2, 16, Z0 + side + 2));

        // Flat ground: dirt over stone, open at y 2, from the hall to past the quarter.
        for (int x = 0; x <= X0 + side + 2; x++) {
            for (int z = Z0 - 2; z <= Z0 + side + 2; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : Blocks.AIR);
                h.setBlock(x, 1, z, Blocks.DIRT);
            }
        }

        // The town: nobody housed and no bedroom free, so short; a residential quarter painted east of the hall.
        BlockPos hall = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Roofton");
        UUID id = town.settlement.id;
        town.settlement.freeBedrooms = 0;
        BlockPos a = h.absolutePos(new BlockPos(X0, 1, Z0)), b = h.absolutePos(new BlockPos(X0 + side, 1, Z0 + side));
        Optional<Districts.District> quarter = town.districts.paint(DistrictKind.RESIDENTIAL, a.getX(), a.getZ(), b.getX(), b.getZ(),
                (x, z) -> true, hall.getX(), hall.getZ());
        if (quarter.isEmpty()) {
            h.fail("the residential quarter could not be painted");
            return;
        }
        int roadX = h.absolutePos(new BlockPos(X0 + side / 2, 1, Z0)).getX();
        Optional<Districts.District> road = town.districts.road(List.of(new int[] {roadX, a.getZ()}, new int[] {roadX, b.getZ()}),
                Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ());
        if (road.isEmpty()) {
            h.fail("the road through the quarter could not be drawn");
            return;
        }
        CommonsTowns.View view = CommonsTowns.in(level).stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
        if (view.needs().bedroomsShort() <= 0) {
            h.fail("a town with no free bedroom should read as short of one: " + view.needs());
            return;
        }
        if (house.blueprint().growth(house.variant(), house.stage()).beds() <= 0) {
            h.fail("the house's stage should count its beds for growth's weighing");
            return;
        }

        // Placed as growth places it: wholly inside the quarter.
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town t = book.town(id);
        t.growth.noProjectsUntil = Long.MAX_VALUE;   // the test starts the house; growth chooses nothing else
        Optional<Sites.Placement> at = Sites.find(level, view, house.blueprint(), house.variant(), t.sites.values());
        if (at.isEmpty()) {
            h.fail("no lot for the house in the residential quarter");
            return;
        }
        TownBuilds.Site site = book.start(t, house.blueprint().id(), house.variant().name(), at.get().origin(), at.get().rotation());
        Sites.Rect lot = Sites.rect(site).orElseThrow();
        for (int x = lot.x0(); x < lot.x1(); x++) {
            for (int z = lot.z0(); z < lot.z1(); z++) {
                if (town.districts.at(x, z).stream().noneMatch(d -> d.kind == DistrictKind.RESIDENTIAL)) {
                    h.fail("the house stands outside the residential quarter at " + x + ", " + z);
                    return;
                }
            }
        }

        // Beside the road, not on it, and facing it: east if the lot lies west of the road, else west.
        Districts.District street = road.get();
        boolean onRoad = false, beside = false;
        for (int x = lot.x0() - Sites.MARGIN; x < lot.x1() + Sites.MARGIN; x++) {
            for (int z = lot.z0() - Sites.MARGIN; z < lot.z1() + Sites.MARGIN; z++) {
                if (!street.cells.contains(x, z)) continue;
                if (x >= lot.x0() && x < lot.x1() && z >= lot.z0() && z < lot.z1()) onRoad = true;
                else beside = true;
            }
        }
        if (onRoad || !beside) {
            h.fail("the house should stand beside the road, not on it or away from it: lot " + lot + ", road x " + roadX);
            return;
        }
        int want = lot.x1() <= roadX ? 1 : 3, faces = Sites.faces(house.variant().orientation(), at.get().rotation());
        if (faces != want) {
            h.fail("the house should face the road (side " + want + "), not side " + faces);
            return;
        }

        // The stores and the builders.
        List<ItemStack> stock = new ArrayList<>();
        house.steps().cost().forEach((item, n) -> RaiseGameTest.stacks(stock, item, n + 2));
        RaiseGameTest.barrels(h, stock);
        List<net.minecraft.world.entity.PathfinderMob> builders = new ArrayList<>();
        for (int i = 0; i < BUILDERS; i++) builders.add(RaiseGameTest.builder(h, new BlockPos(8, 2, 1 + i)));

        boolean[] movedIn = {false};
        h.succeedWhen(() -> {
            if (t.works.containsKey(site.id) || !site.complete) h.fail("the house is still going up" + RaiseGameTest.progress(h, t, site, builders));
            if (!movedIn[0]) {
                loadTown(level, hall);
                TownRooms.refresh(level, town);
                // Its own bedroom, not one in a neighbouring test's build: a free room standing on the house's lot.
                boolean own = town.placedRooms.stream().anyMatch(r -> r.freeBed() && r.min().getX() >= lot.x0() && r.max().getX() < lot.x1()
                        && r.min().getZ() >= lot.z0() && r.max().getZ() < lot.z1());
                if (town.settlement.freeBedrooms <= 0 || !own) {
                    // What the ledger read instead: rooms are found from doors, so say whether the house has one standing.
                    int doors = 0, beds = 0;
                    for (BlockPos p : BlockPos.betweenClosed(new BlockPos(lot.x0(), site.origin.getY() - 1, lot.z0()),
                            new BlockPos(lot.x1() - 1, site.origin.getY() + house.stage().size().getY(), lot.z1() - 1))) {
                        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(p);
                        if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) doors++;
                        if (s.is(net.minecraft.tags.BlockTags.BEDS)) beds++;
                    }
                    // The lot's own count first: a cut message must still say whether the house has a door and a bed.
                    h.fail("the raised house should give the room ledger a free bedroom on its lot: the lot holds " + doors
                            + " door halves and " + beds + " bed halves, " + town.settlement.freeBedrooms + " free in town of "
                            + town.placedRooms.size() + " rooms read, the ledger whole " + TownRooms.loaded(level, town) + ", lot " + lot
                            + " of " + house.blueprint().id() + "; rooms read: " + town.placedRooms);
                }
                Townsperson newcomer = new Townsperson(UUID.randomUUID(), null);
                if (!town.settlement.settle(newcomer)) h.fail("a newcomer should take the house's bedroom");
                movedIn[0] = true;
            }
            loadTown(level, hall);
            TownRooms.refresh(level, town);
            if (town.settlement.people.stream().noneMatch(p -> p.housed)) h.fail("the newcomer should be housed in the new house");
        });
    }

    /** Loads every chunk of the town's ground, which the room ledger reads only whole. */
    private static void loadTown(ServerLevel level, BlockPos hall) {
        int r = SettlementData.TOWN_RADIUS;
        for (int cx = (hall.getX() - r) >> 4; cx <= (hall.getX() + r) >> 4; cx++) {
            for (int cz = (hall.getZ() - r) >> 4; cz <= (hall.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
        }
    }

    /** The smallest residential blueprint (fewest blocks in its first stage) whose first stage holds a bed. */
    private static Optional<House> house(ServerLevel level) {
        House best = null;
        for (Blueprint bp : Blueprints.INSTANCE.all()) {
            if (DistrictKind.of(bp.district()).orElse(DistrictKind.RESIDENTIAL) != DistrictKind.RESIDENTIAL || !bp.standsAlone()) continue;
            for (Blueprint.Variant v : bp.variants()) {
                Optional<Blueprint.Stage> st = v.stage(0);
                if (st.isEmpty() || st.get().beds() <= 0 || st.get().size().getX() > 12 || st.get().size().getZ() > 12) continue;
                Optional<StageSteps.Steps> steps = Fittings.steps(level, bp, v, st.get()); // with any fittings (#2451)
                if (steps.isEmpty()) continue;
                // A bedroom is a room with a door: a house left open to the street has beds but nowhere to lodge.
                if (steps.get().steps().stream().noneMatch(p -> p.state().getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) continue;
                if (best == null || steps.get().steps().size() < best.steps().steps().size()) best = new House(bp, v, st.get(), steps.get());
            }
        }
        return Optional.ofNullable(best);
    }
}
