package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_command.role.work.TradeStations;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.work.WorkCrates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Districts D9 (#2451, docs/plans/districts.md § 6): a town lacking a smithy, with iron in its stores, raises one in its
 * workshop quarter and a smith works it. The smithy is the smallest converted workshop housing the smith's trade whose
 * first stage takes a fitting ({@link Fittings}: the smith's station goal fits a bench vise by the work spot, with an in
 * and an out Work Crate). A town short of a trade's goods weighs every stage housing that trade up
 * ({@code VillageGrowth.weight} with {@code Needs.shortTrades}, JUnit {@code needsWeighCandidates}); the smithy is placed
 * where growth places it ({@link Sites#find}), wholly inside the painted quarter; the town's builders raise it, fittings
 * and all, from the barrels; the in crate is chalked with iron; a hauler stocks it from the stores; and a smith takes the
 * vise as their own trade's station and does real work there ({@code TradeStations}). Runs in its own batch: the smithy
 * stands past the field template.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class WorkshopGameTest {
    /** The quarter's corner, east of the hall's clearing. */
    private static final int X0 = 14, Z0 = 0;
    private static final int BUILDERS = 6;
    private static final String SMITH = "smith";

    private WorkshopGameTest() {
    }

    /** A workshop blueprint's variant housing the smith whose first stage takes a fitting, and its plan. */
    private record Smithy(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, Fittings.Plan plan) {
    }

    @GameTest(template = "field", timeoutTicks = 14000, batch = "growth_workshop")
    public static void aTownLackingASmithyRaisesOneInItsWorkshopQuarterAndASmithWorksIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<Smithy> found = smithy(level);
        if (found.isEmpty()) {
            h.fail("no converted workshop housing the smith whose first stage loads and takes a fitting");
            return;
        }
        Smithy smithy = found.get();
        int side = 2 * Math.max(smithy.stage().size().getX(), smithy.stage().size().getZ()) + 4;

        // Flat ground: dirt over stone, open at y 2, from the hall to past the quarter.
        for (int x = 0; x <= X0 + side + 2; x++) {
            for (int z = Z0 - 2; z <= Z0 + side + 2; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : Blocks.AIR);
                h.setBlock(x, 1, z, Blocks.DIRT);
            }
        }

        // The town: no smithy yet; a workshop quarter painted east of the hall.
        BlockPos hall = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Anvilford");
        UUID id = town.settlement.id;
        BlockPos a = h.absolutePos(new BlockPos(X0, 1, Z0)), b = h.absolutePos(new BlockPos(X0 + side, 1, Z0 + side));
        Optional<Districts.District> quarter = town.districts.paint(DistrictKind.WORKSHOP, a.getX(), a.getZ(), b.getX(), b.getZ(),
                (x, z) -> true, hall.getX(), hall.getZ());
        if (quarter.isEmpty()) {
            h.fail("the workshop quarter could not be painted");
            return;
        }
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town t = book.town(id);
        boolean hasSmithy = t.sites.values().stream().anyMatch(s -> Blueprints.INSTANCE.get(s.blueprint)
                .filter(bp -> bp.trades().contains(SMITH)).isPresent());
        if (hasSmithy) {
            h.fail("a fresh town should have no smithy");
            return;
        }
        if (!smithy.blueprint().growth(smithy.variant(), smithy.stage()).trades().contains(SMITH)) {
            h.fail("the smithy's stage should house the smith, so a town short of smith's goods weighs it up");
            return;
        }

        // Placed as growth places it: wholly inside the quarter.
        CommonsTowns.View view = CommonsTowns.in(level).stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
        t.growth.noProjectsUntil = Long.MAX_VALUE;   // the test starts the smithy; growth chooses nothing else
        Optional<Sites.Placement> at = Sites.find(level, view, smithy.blueprint(), smithy.variant(), t.sites.values());
        if (at.isEmpty()) {
            h.fail("no lot for the smithy in the workshop quarter");
            return;
        }
        TownBuilds.Site site = book.start(t, smithy.blueprint().id(), smithy.variant().name(), at.get().origin(), at.get().rotation());
        Sites.Rect lot = Sites.rect(site).orElseThrow();
        for (int x = lot.x0(); x < lot.x1(); x++) {
            for (int z = lot.z0(); z < lot.z1(); z++) {
                if (town.districts.at(x, z).stream().noneMatch(d -> d.kind == DistrictKind.WORKSHOP)) {
                    h.fail("the smithy stands outside the workshop quarter at " + x + ", " + z);
                    return;
                }
            }
        }

        // The stores (the smithy, its fittings, and iron), the builders, and a hauler to stock the smith's in crate.
        List<ItemStack> stock = new ArrayList<>();
        smithy.plan().steps().cost().forEach((item, n) -> RaiseGameTest.stacks(stock, item, n + 2));
        RaiseGameTest.stacks(stock, Items.IRON_INGOT, 64);
        RaiseGameTest.barrels(h, stock);
        for (int i = 0; i < BUILDERS; i++) h.spawn(RoleGameTest.townsperson(), new BlockPos(8, 2, 1 + i)).setOutfit("builder");
        h.spawn(RoleGameTest.townsperson(), new BlockPos(12, 2, 8)).setOutfit("farmer");

        Fittings.Fit fit = smithy.plan().fits().get(0);
        TownspersonEntity[] smith = {null};
        h.succeedWhen(() -> {
            if (t.works.containsKey(site.id) || !site.complete) h.fail("the smithy is still going up");
            BlockPos station = StageSteps.place(site.origin, site.rotation, smithy.stage().size(), fit.station());
            BlockPos in = StageSteps.place(site.origin, site.rotation, smithy.stage().size(), fit.in());
            if (!CoreWork.stationSkill(level, station).filter("smithing"::equals).isPresent()) {
                h.fail("the smithy should be fitted with a smithing station by its work spot at " + station);
            }
            if (!WorkCrates.sample(level, in).is(fit.sample())) h.fail("the station's in crate should be chalked for " + fit.sample());
            if (smith[0] == null) {   // the smith comes once the smithy stands, so their first look finds it
                smith[0] = h.spawn(RoleGameTest.townsperson(), new BlockPos(12, 2, 6));
                smith[0].setOutfit(SMITH);
            }
            if (!TradeStations.workedToday(level, town.center, SMITH)) h.fail("the smith should do real work at the smithy");
            if (!TradeStations.holder(level, station).filter(smith[0].getUUID()::equals).isPresent()) {
                h.fail("the smith should hold the smithy's station");
            }
        });
    }

    /**
     * A settlement laid out at generation (#2750): its smithy's piece sets the vise and both crates by the work spot as
     * it sets the template, and founding the town chalks the in crate for iron ({@link SettlementFounding} makes the same
     * {@link Fittings#chalk} call; Commons' founding itself is not needed to see it).
     */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aGeneratedSmithyHasItsViseAndBothCratesAndItsInCrateChalkedForIron(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<Smithy> found = smithy(level);
        if (found.isEmpty()) {
            h.fail("no converted workshop housing the smith whose first stage loads and takes a fitting");
            return;
        }
        Smithy smithy = found.get();
        int side = Math.max(smithy.stage().size().getX(), smithy.stage().size().getZ()) + 2;
        for (int x = X0 - 1; x <= X0 + side; x++) {   // flat ground open at y 2, as TownPlan lays a lot on it
            for (int z = Z0 - 1; z <= Z0 + side; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 1 ? (y == 1 ? Blocks.DIRT : Blocks.STONE) : Blocks.AIR);
            }
        }
        BlockPos origin = h.absolutePos(new BlockPos(X0, 2 + smithy.stage().ground(), Z0));
        TownPlan.Lot lot = new TownPlan.Lot(smithy.blueprint().id(), smithy.variant().name(), smithy.stage(), origin,
                Rotation.CLOCKWISE_90, VillageGrowth.Tier.CORE);
        SettlementPiece piece = new SettlementPiece(lot, false, ExileCommand.id("test/layout"), Settlements.Size.HAMLET, false);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                piece.getBoundingBox(), new ChunkPos(origin), origin);
        Fittings.chalk(level, smithy.blueprint(), smithy.variant(), smithy.stage(), origin, Rotation.CLOCKWISE_90);

        Fittings.Fit fit = smithy.plan().fits().get(0);
        BlockPos station = StageSteps.place(origin, Rotation.CLOCKWISE_90, smithy.stage().size(), fit.station());
        BlockPos in = StageSteps.place(origin, Rotation.CLOCKWISE_90, smithy.stage().size(), fit.in());
        BlockPos out = StageSteps.place(origin, Rotation.CLOCKWISE_90, smithy.stage().size(), fit.out());
        h.assertTrue(CoreWork.stationSkill(level, station).filter("smithing"::equals).isPresent(),
                "the generated smithy should have its smithing station (the bench vise) by its work spot at " + station);
        h.assertTrue(CoreWork.isInCrate(level, in), "the generated smithy should have an in Work Crate at " + in);
        h.assertTrue(CoreWork.isOutCrate(level, out), "the generated smithy should have an out Work Crate at " + out);
        h.assertTrue(WorkCrates.sample(level, in).is(Items.IRON_INGOT), "the generated smithy's in crate should be chalked for iron");
        h.succeed();
    }

    /** The smallest workshop (fewest blocks in its first stage) housing the smith whose first stage takes a fitting. */
    private static Optional<Smithy> smithy(ServerLevel level) {
        Smithy best = null;
        for (Blueprint bp : Blueprints.INSTANCE.all()) {
            if (DistrictKind.of(bp.district()).orElse(DistrictKind.RESIDENTIAL) != DistrictKind.WORKSHOP || !bp.trades().contains(SMITH)) continue;
            for (Blueprint.Variant v : bp.variants()) {
                Optional<Blueprint.Stage> st = v.stage(0);
                if (st.isEmpty() || st.get().size().getX() > 12 || st.get().size().getZ() > 12) continue;
                Optional<Fittings.Plan> plan = Fittings.plan(level, bp, v, st.get());
                if (plan.isEmpty() || plan.get().fits().isEmpty()) continue;
                if (best == null || plan.get().steps().steps().size() < best.plan().steps().steps().size()) {
                    best = new Smithy(bp, v, st.get(), plan.get());
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
