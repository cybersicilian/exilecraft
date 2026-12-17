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
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.keep.KeptState;
import com.cybersicilian.exile_core.work.WorkCrates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 * vise as their own trade's station and does real work there ({@code TradeStations}). Each raise runs in a batch of its
 * own, on ground cleared of earlier tests ({@code RaiseGameTest.ownGround}): the quarter runs forty blocks past the
 * field template, over the plots beside it, and the three raises once shared a batch, where each laid its ground, its
 * barrels and its town's hall on the lot of the one before while the generated workshops of the same batch were set
 * down in their quarters (rerun pass 5 of 2026-12-14: 44 and 167 steps skipped, builders at the next test's site). The cook's kitchen (#2754) goes the same way: its prep table is chalked for wheat in
 * and bread out, comes inlaid for bread's row of three (#2800), and the cook works it.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class WorkshopGameTest {
    /** The quarter's corner, east of the hall's clearing. */
    private static final int X0 = 14, Z0 = 0;
    private static final int BUILDERS = 6;
    private static final String SMITH = "smith", COOK = "cook", BREWER = "brewer";
    /** The brewer's workshop is the Norman large orchard (19 by 23), the one workshop-quarter building housing the trade. */
    private static final int BREWERY_SIDE = 23;
    /** The two fitted kitchens housing the cook (#2754, #2800); each gets its own cases (#2802). */
    private static final ResourceLocation SELJUK_KITCHEN = ExileCommand.id("seljuk/kitchen"),
            INUIT_PREP_HOUSE = ExileCommand.id("inuits/foodprephouse");

    private WorkshopGameTest() {
    }

    /** A workshop blueprint's variant housing a trade whose first stage takes a fitting, and its plan. */
    private record Shop(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, Fittings.Plan plan) {
    }

    @GameTest(template = "field", timeoutTicks = 14000, batch = "growth_workshop_smithy")
    public static void aTownLackingASmithyRaisesOneInItsWorkshopQuarterAndASmithWorksIt(GameTestHelper h) {
        raiseAndWork(h, SMITH, "smithing", Items.IRON_INGOT, 12);
    }

    /**
     * The cook's kitchen (#2754): the Seljuk kitchen, its work spot re-marked on open floor, is raised with its prep table
     * and both crates, the in crate chalked for wheat and the out crate for bread (#2749); the prep table comes inlaid for
     * bread's row of three (#2800), so the cook does real work there from the crates alone. Each fitted kitchen has its
     * own case (#2802), so the smallest one never hides the other.
     */
    @GameTest(template = "field", timeoutTicks = 16000, batch = "growth_workshop_kitchen")
    public static void aTownLackingAKitchenRaisesOneFittedWithAPrepTableAndACookWorksIt(GameTestHelper h) {
        raiseAndWork(h, COOK, "cooking", Items.WHEAT, 16, List.of(), false, Optional.of(SELJUK_KITCHEN));
    }

    /** The Inuit food prep house (#2800), fitted like the Seljuk kitchen: raised, its prep table worked by the cook (#2802). */
    @GameTest(template = "field", timeoutTicks = 16000, batch = "growth_workshop_prep_house")
    public static void aTownLackingAFoodPrepHouseRaisesOneFittedWithAPrepTableAndACookWorksIt(GameTestHelper h) {
        raiseAndWork(h, COOK, "cooking", Items.WHEAT, 16, List.of(), false, Optional.of(INUIT_PREP_HOUSE));
    }

    /**
     * The brewery (#2806): the raised workshop gets Brewin' and Chewin's keg, a station training Fermentation, with its
     * in crate chalked for wheat and its out crate for beer, and the brewer does real work at it (lays the wheat in).
     * With beer's other inputs and tankards in the stores, the hauler brings each to the in crate as the keg asks for
     * it, not only the chalked wheat (#2809), and the brewer pours beer. Passes without Brewin' and Chewin', whose keg
     * is the station. The budget is the raise (the kitchens' 16000) plus the keg's own ferment, which no test hook
     * shortens (KegWorkGameTest allows it 30000 alone, #2824).
     */
    @GameTest(template = "field", timeoutTicks = 48000, batch = "growth_workshop_brewery")
    public static void aTownLackingABreweryRaisesOneFittedWithAKegAndABrewerWorksIt(GameTestHelper h) {
        if (!brewin()) {
            h.succeed();
            return;
        }
        List<ItemStack> beer = new ArrayList<>(List.of(new ItemStack(Items.WHEAT_SEEDS, 8), new ItemStack(Items.BROWN_MUSHROOM, 8),
                new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.WATER_BUCKET)));
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("brewinandchewin:tankard"))
                .ifPresent(t -> beer.add(new ItemStack(t, 16)));
        raiseAndWork(h, BREWER, "fermentation", Items.WHEAT, BREWERY_SIDE, beer, true);
    }

    /** Whether the order lies in the out crate at {@code out} or in the stores round the town's centre. */
    private static boolean madeAny(ServerLevel level, BlockPos out, BlockPos center, Item order) {
        if (level.getBlockEntity(out) instanceof net.minecraft.world.Container crate) {
            for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(order)) return true;
        }
        return com.cybersicilian.exile_command.compat.CoreStores.count(level, center, 48, order) > 0;
    }

    private static boolean brewin() {
        return net.neoforged.fml.ModList.get().isLoaded("brewinandchewin");
    }

    /**
     * A town lacking a workshop for {@code trade} raises the smallest one (at most {@code max} a side) that takes a fitting,
     * with {@code goods} in its stores; the station of {@code skill} stands by the work spot, its crates are chalked, and a
     * tradesperson holds it and does real work there.
     */
    private static void raiseAndWork(GameTestHelper h, String trade, String skill, Item goods, int max) {
        raiseAndWork(h, trade, skill, goods, max, List.of(), false);
    }

    /**
     * As above, with {@code extra} in the stores too (an order's other inputs, #2809); when {@code made}, the station
     * must also turn out its order, into its out crate or (carried off by the hauler) the stores.
     */
    private static void raiseAndWork(GameTestHelper h, String trade, String skill, Item goods, int max, List<ItemStack> extra, boolean made) {
        raiseAndWork(h, trade, skill, goods, max, extra, made, Optional.empty());
    }

    /** As above, in the workshop {@code only} when given rather than the smallest (#2802). */
    private static void raiseAndWork(GameTestHelper h, String trade, String skill, Item goods, int max, List<ItemStack> extra, boolean made,
            Optional<ResourceLocation> only) {
        ServerLevel level = h.getLevel();
        Optional<Shop> found = shop(level, trade, max, only);
        if (found.isEmpty()) {
            h.fail("no converted workshop housing the " + trade + " whose first stage loads and takes a fitting");
            return;
        }
        Shop shop = found.get();
        int side = 2 * Math.max(shop.stage().size().getX(), shop.stage().size().getZ()) + 4;
        // The quarter lies past the field template, whose chunks alone the runner keeps ticking: builders and the
        // tradesperson froze where they walked off them. All the test's ground ticks.
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, new BlockPos(-16, -2, Z0 - 18), new BlockPos(X0 + side + 18, 16, Z0 + side + 18));   // and where folk wander off it
        RaiseGameTest.ownGround(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + side + 2, 16, Z0 + side + 2));
        RaiseGameTest.fence(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + side + 2, 16, Z0 + side + 2));

        // Flat ground: dirt over stone, open at y 2, from the hall to past the quarter.
        for (int x = 0; x <= X0 + side + 2; x++) {
            for (int z = Z0 - 2; z <= Z0 + side + 2; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : Blocks.AIR);
                h.setBlock(x, 1, z, Blocks.DIRT);
            }
        }

        // The town: no such workshop yet; a workshop quarter painted east of the hall.
        BlockPos hall = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Anvilford");
        RoleGameTest.workingHours(town);   // the trade is worked by the hour, and a raise outlasts a day's light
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
        boolean hasShop = t.sites.values().stream().anyMatch(s -> Blueprints.INSTANCE.get(s.blueprint)
                .filter(bp -> bp.trades().contains(trade)).isPresent());
        if (hasShop) {
            h.fail("a fresh town should have no workshop for the " + trade);
            return;
        }
        if (!shop.blueprint().growth(shop.variant(), shop.stage()).trades().contains(trade)) {
            h.fail("the workshop's stage should house the " + trade + ", so a town short of their goods weighs it up");
            return;
        }

        // Placed as growth places it: wholly inside the quarter.
        CommonsTowns.View view = CommonsTowns.in(level).stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
        t.growth.noProjectsUntil = Long.MAX_VALUE;   // the test starts the workshop; growth chooses nothing else
        Optional<Sites.Placement> at = Sites.find(level, view, shop.blueprint(), shop.variant(), t.sites.values());
        if (at.isEmpty()) {
            h.fail("no lot for the workshop in the workshop quarter");
            return;
        }
        TownBuilds.Site site = book.start(t, shop.blueprint().id(), shop.variant().name(), at.get().origin(), at.get().rotation());
        Sites.Rect lot = Sites.rect(site).orElseThrow();
        for (int x = lot.x0(); x < lot.x1(); x++) {
            for (int z = lot.z0(); z < lot.z1(); z++) {
                if (town.districts.at(x, z).stream().noneMatch(d -> d.kind == DistrictKind.WORKSHOP)) {
                    h.fail("the workshop stands outside the workshop quarter at " + x + ", " + z);
                    return;
                }
            }
        }

        // The stores (the workshop, its fittings, and the trade's goods), the builders, and a hauler to stock the in crate.
        List<ItemStack> stock = new ArrayList<>();
        shop.plan().steps().cost().forEach((item, n) -> RaiseGameTest.stacks(stock, item, n + 2));
        RaiseGameTest.stacks(stock, goods, 64);
        extra.forEach(e -> stock.add(e.copy()));
        RaiseGameTest.barrels(h, stock);
        List<net.minecraft.world.entity.PathfinderMob> builders = new ArrayList<>();
        for (int i = 0; i < BUILDERS; i++) builders.add(RaiseGameTest.builder(h, new BlockPos(8, 2, 1 + i)));
        TownspersonEntity hauler = h.spawn(RoleGameTest.townsperson(), new BlockPos(12, 2, 8));
        hauler.setOutfit("farmer");

        Fittings.Fit fit = shop.plan().fits().get(0);
        TownspersonEntity[] worker = {null};
        int[] held = {-1};
        h.succeedWhen(() -> {
            int now = com.cybersicilian.exile_command.compat.CoreStores.count(level, town.center, 48, goods);
            if (now != held[0]) {   // where the trade's goods went, should they go missing
                com.mojang.logging.LogUtils.getLogger().info("{}: {} {} in stores, was {}; in crates {}; hauler{}", trade, now, goods, held[0],
                        CoreWork.crates(level, town.center, 64), RoleGameTest.doing(h, hauler));
                held[0] = now;
            }
            if (t.works.containsKey(site.id) || !site.complete) h.fail("the workshop is still going up" + RaiseGameTest.progress(h, t, site, builders));
            BlockPos station = StageSteps.place(site.origin, site.rotation, shop.stage().size(), fit.station());
            BlockPos in = StageSteps.place(site.origin, site.rotation, shop.stage().size(), fit.in());
            BlockPos out = StageSteps.place(site.origin, site.rotation, shop.stage().size(), fit.out());
            if (!CoreWork.stationSkill(level, station).filter(skill::equals).isPresent()) {
                h.fail("the workshop should be fitted with a " + skill + " station by its work spot at " + station);
            }
            if (!WorkCrates.sample(level, in).is(goods)) h.fail("the station's in crate should be chalked for " + goods);
            fit.order().ifPresent(o -> {
                if (!WorkCrates.sample(level, out).is(o)) h.fail("the station's out crate should be chalked with its order, " + o);
                if (!CoreWork.takesOrder(level, station)) h.fail("the station should take its order, " + o + ", not refuse it");
                if (made && !madeAny(level, out, town.center, o)) {
                    h.fail("the station should turn out its order, " + o + ", from every input the hauler brought");
                }
            });
            if (worker[0] == null) {   // the tradesperson comes once the workshop stands, so their first look finds it
                worker[0] = h.spawn(RoleGameTest.townsperson(), new BlockPos(12, 2, 6));
                worker[0].setOutfit(trade);
            }
            if (SMITH.equals(trade) && !net.neoforged.fml.ModList.get().isLoaded("createaddition")) {
                // The vise draws what the rolling mill's recipes do (MetalStock); without them it takes no iron, so the
                // most there is to see is the iron in its crate.
                h.assertTrue(CoreWork.crates(level, town.center, 64).stream().anyMatch(c -> c.pos().equals(in) && c.holds()),
                        "the hauler should bring the smith's iron to the vise's in crate" + RoleGameTest.doing(h, hauler));
                return;
            }
            if (!TradeStations.workedToday(level, town.center, trade)) {
                h.fail("the " + trade + " should do real work at the station" + RoleGameTest.doing(h, worker[0]) + ", hauler"
                        + RoleGameTest.doing(h, hauler) + ", goods in stores "
                        + com.cybersicilian.exile_command.compat.CoreStores.count(level, town.center, 48, goods) + ", the station short of "
                        + CoreWork.wants(level, in).stream().map(w -> w.count() + " " + w.ghost()).toList()
                        + ", lying about " + level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                new net.minecraft.world.phys.AABB(town.center).inflate(64)).stream()
                                .map(e -> e.getItem() + " at " + h.relativePos(e.blockPosition()).toShortString()).limit(12).toList());
            }
            if (!TradeStations.holder(level, station).filter(worker[0].getUUID()::equals).isPresent()) {
                h.fail("the " + trade + " should hold the workshop's station");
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
        generated(h, SMITH, "smithing", Items.IRON_INGOT, 12);
    }

    /**
     * A generated kitchen (#2754): its prep table and both crates stand by the work spot, chalked wheat in and bread out,
     * and the prep table takes the order (#2800: inlaid for bread's row of three, so it asks for wheat, not refuses).
     */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aGeneratedKitchenHasItsPrepTableAndBothCratesChalkedWheatInAndBreadOut(GameTestHelper h) {
        generatedStation(h, COOK, "cooking", Items.WHEAT, 16, false, Optional.of(SELJUK_KITCHEN));
        h.succeed();
    }

    /** A generated Inuit food prep house (#2802): its prep table and crates as the Seljuk kitchen's, and it takes the order. */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aGeneratedFoodPrepHouseHasItsPrepTableAndBothCratesChalkedWheatInAndBreadOut(GameTestHelper h) {
        generatedStation(h, COOK, "cooking", Items.WHEAT, 16, false, Optional.of(INUIT_PREP_HOUSE));
        h.succeed();
    }

    /**
     * A town's prep table comes inlaid free for its order (#2800), but the gift stays with the town (#2802): broken, the
     * table's item carries no inlaid cells, and carried off its spot whole (Carry On) it sheds them.
     */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aTownsPrepTableKeepsItsFreeInlayWhenBrokenOrCarriedOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos station = generatedStation(h, COOK, "cooking", Items.WHEAT, 16, false, Optional.of(INUIT_PREP_HOUSE));
        if (!(level.getBlockEntity(station) instanceof CraftingStumpBlockEntity grid)) {
            h.fail("the town's prep table should stand at " + station);
            return;
        }
        if (grid.kind().tray()) {
            // The prep table is a parts tray now (#2129; Ian, 2026-12-03: the artisan stations get a tray, not the
            // grid; docs/crafting-stations.md): it has places, not cells, so the town has nothing to inlay, and its
            // order must lie on the places it starts with (generatedStation saw it take the order).
            h.assertFalse(grid.upgraded(), "a tray has no cells for a town to inlay");
            h.assertTrue(grid.places() >= 3, "the town's prep table should have places for bread's three wheat, has " + grid.places());
        } else {
            h.assertTrue(grid.upgraded(), "the town's prep table should come inlaid for its order");
        }
        ItemStack dropped = KeptState.stackFor(grid, level.registryAccess());
        h.assertFalse(dropped.has(CraftingRegistry.CELLS.get()), "breaking the town's prep table should not hand over its free inlay");
        BlockEntity moved = BlockEntity.loadStatic(station.above(8), grid.getBlockState(),
                grid.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        h.assertTrue(moved instanceof CraftingStumpBlockEntity off && !off.upgraded(),
                "the town's prep table carried off its spot should shed its free inlay");
        h.succeed();
    }

    /** A generated brewery (#2806): its keg and both crates by the work spot, chalked wheat in and beer out, and the keg takes the order. */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aGeneratedBreweryHasItsKegAndBothCratesChalkedWheatInAndBeerOut(GameTestHelper h) {
        if (!brewin()) {
            h.succeed();
            return;
        }
        generated(h, BREWER, "fermentation", Items.WHEAT, BREWERY_SIDE);
    }

    /**
     * A generated smithy whose crates' chunk was not loaded when its town was founded (#2796): its site is marked
     * unchalked with its crates standing bare, as founding leaves it, and the town's next work pass chalks the in crate
     * for iron and clears the mark.
     */
    @GameTest(template = "field", timeoutTicks = 100, batch = "growth_workshop")
    public static void aGeneratedSmithyFoundedWithItsCratesUnloadedIsChalkedOnTheNextWorkPass(GameTestHelper h) {
        generated(h, SMITH, "smithing", Items.IRON_INGOT, 12, true);
    }

    private static void generated(GameTestHelper h, String trade, String skill, Item sample, int max) {
        generated(h, trade, skill, sample, max, false);
    }

    private static void generated(GameTestHelper h, String trade, String skill, Item sample, int max, boolean late) {
        generatedStation(h, trade, skill, sample, max, late, Optional.empty());
        h.succeed();
    }

    /**
     * A generated workshop for {@code trade} (the smallest, or {@code only} when given): its {@code skill} station and
     * both crates set, the in crate chalked for {@code sample}; when {@code late}, by the town's work pass over an
     * unchalked site rather than at founding. Returns the station's spot; a failed check throws.
     */
    private static BlockPos generatedStation(GameTestHelper h, String trade, String skill, Item sample, int max, boolean late,
            Optional<ResourceLocation> only) {
        ServerLevel level = h.getLevel();
        Shop shop = shop(level, trade, max, only).orElseThrow(() -> new GameTestAssertException(
                "no converted workshop housing the " + trade + " whose first stage loads and takes a fitting"));
        int side = Math.max(shop.stage().size().getX(), shop.stage().size().getZ()) + 2;
        for (int x = X0 - 1; x <= X0 + side; x++) {   // flat ground open at y 2, as TownPlan lays a lot on it
            for (int z = Z0 - 1; z <= Z0 + side; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 1 ? (y == 1 ? Blocks.DIRT : Blocks.STONE) : Blocks.AIR);
            }
        }
        BlockPos origin = h.absolutePos(new BlockPos(X0, 2 + shop.stage().ground(), Z0));
        TownPlan.Lot lot = new TownPlan.Lot(shop.blueprint().id(), shop.variant().name(), shop.stage(), origin,
                Rotation.CLOCKWISE_90, VillageGrowth.Tier.CORE);
        SettlementPiece piece = new SettlementPiece(lot, false, ExileCommand.id("test/layout"), Settlements.Size.HAMLET, false);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                piece.getBoundingBox(), new ChunkPos(origin), origin);
        Fittings.Fit fit = shop.plan().fits().get(0);
        BlockPos station = StageSteps.place(origin, Rotation.CLOCKWISE_90, shop.stage().size(), fit.station());
        BlockPos in = StageSteps.place(origin, Rotation.CLOCKWISE_90, shop.stage().size(), fit.in());
        BlockPos out = StageSteps.place(origin, Rotation.CLOCKWISE_90, shop.stage().size(), fit.out());
        if (late) {   // founded while the crates' chunk was unloaded: the site stands marked, its crates bare
            TownBuilds.Town town = new TownBuilds.Town();
            TownBuilds.Site site = town.add(shop.blueprint().id(), shop.variant().name(), origin, Rotation.CLOCKWISE_90);
            site.complete = true;
            site.unchalked = true;
            h.assertTrue(WorkCrates.sample(level, in).isEmpty(), "the in crate should stand bare before the work pass");
            TownGrowth.work(level, town);
            h.assertFalse(site.unchalked, "the work pass should clear the site's unchalked mark once its crates are loaded");
        } else {
            Fittings.chalk(level, shop.blueprint(), shop.variant(), shop.stage(), origin, Rotation.CLOCKWISE_90);
        }
        h.assertTrue(CoreWork.stationSkill(level, station).filter(skill::equals).isPresent(),
                "the generated " + trade + "'s workshop should have its " + skill + " station by its work spot at " + station);
        h.assertTrue(CoreWork.isInCrate(level, in), "the generated workshop should have an in Work Crate at " + in);
        h.assertTrue(CoreWork.isOutCrate(level, out), "the generated workshop should have an out Work Crate at " + out);
        h.assertTrue(WorkCrates.sample(level, in).is(sample), "the generated workshop's in crate should be chalked for " + sample);
        fit.order().ifPresent(o -> {
            h.assertTrue(WorkCrates.sample(level, out).is(o), "the generated workshop's out crate should be chalked with its order, " + o);
            h.assertTrue(CoreWork.takesOrder(level, station), "the generated workshop's station should take its order, " + o + ", not refuse it");
        });
        return station;
    }

    /**
     * The smallest workshop (fewest blocks in its first stage, at most {@code max} a side) housing {@code trade} whose
     * first stage takes a fitting; only the blueprint {@code only} when given (#2802).
     */
    private static Optional<Shop> shop(ServerLevel level, String trade, int max, Optional<ResourceLocation> only) {
        Shop best = null;
        for (Blueprint bp : Blueprints.INSTANCE.all()) {
            if (DistrictKind.of(bp.district()).orElse(DistrictKind.RESIDENTIAL) != DistrictKind.WORKSHOP || !bp.trades().contains(trade)) continue;
            if (only.isPresent() ? !only.get().equals(bp.id()) : !bp.standsAlone()) continue;
            for (Blueprint.Variant v : bp.variants()) {
                Optional<Blueprint.Stage> st = v.stage(0);
                if (st.isEmpty() || st.get().size().getX() > max || st.get().size().getZ() > max) continue;
                Optional<Fittings.Plan> plan = Fittings.plan(level, bp, v, st.get());
                if (plan.isEmpty() || plan.get().fits().isEmpty()) continue;
                if (best == null || plan.get().steps().steps().size() < best.plan().steps().steps().size()) {
                    best = new Shop(bp, v, st.get(), plan.get());
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
