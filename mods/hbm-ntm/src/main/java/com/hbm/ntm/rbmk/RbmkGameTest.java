package com.hbm.ntm.rbmk;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.api.ReactorUpgrades;
import com.hbm.ntm.rbmk.sim.Boost;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The RBMK's rules in a world (#2525's done-when, the port's half): a grid of columns under lids is opened as a reactor
 * directly (forming is Exile Core's, checked in play), then stepped. Every rod out melts it down into land
 * contamination; AZ-5 drives the rods in and holds them; a speed upgrade drives rods faster; a boiler column next to a
 * hot core shows Create a heater level. Breeders (#2775): a breeder rod between neutron sources comes out as the fuel it
 * bred, and breeds more under a yield upgrade. Shape (#2776): a strip core padded out to the square with blank columns
 * burns exactly as the bare strip, so the square templates lose no core shape. Crane (#2774): with nobody at the lid, the
 * fuel crane swaps a spent rod into storage for a fresh one from its rack, faster under a speed upgrade.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkGameTest {
    private RbmkGameTest() {}

    /** Builds a {@code types.length}-square grid at y 1 of the test, each column under a lid; returns the column cells. */
    private static List<BlockPos> build(GameTestHelper h, ColumnType[][] types) { return build(h, types, 0); }

    /** {@link #build(GameTestHelper, ColumnType[][])}, its first row at grid row {@code z0}. */
    private static List<BlockPos> build(GameTestHelper h, ColumnType[][] types, int z0) {
        List<BlockPos> cells = new ArrayList<>();
        for (int z = 0; z < types.length; z++)
            for (int x = 0; x < types[z].length; x++) {
                BlockPos rel = new BlockPos(x + 1, 1, z0 + z + 1);
                h.setBlock(rel, RbmkRegistry.COLUMNS.get(types[z][x]).get());
                h.setBlock(rel.above(), RbmkRegistry.LID.get());
                cells.add(h.absolutePos(rel));
            }
        return cells;
    }

    private static ColumnBlockEntity column(GameTestHelper h, int x, int z) {
        return (ColumnBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x + 1, 1, z + 1)));
    }

    private static void load(GameTestHelper h, int x, int z, RodSpec spec) {
        h.assertTrue(column(h, x, z).insertRod(new ItemStack(RbmkRegistry.ROD_ITEMS.get(spec).get())), "column took no rod");
    }

    private static RbmkReactor open(GameTestHelper h, List<BlockPos> cells) { return open(h, cells, 0); }

    /** Opens a reactor over {@code cells} whose console stands at grid row {@code z0} (one per reactor in a test). */
    private static RbmkReactor open(GameTestHelper h, List<BlockPos> cells, int z0) {
        ServerLevel level = h.getLevel();
        return RbmkReactors.open(level, h.absolutePos(new BlockPos(0, 1, z0)), cells, new CompoundTag());
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyRodOutMeltsDownIntoContamination(GameTestHelper h) {
        ColumnType F = ColumnType.FUEL;
        List<BlockPos> cells = build(h, new ColumnType[][] {{F, F, F}, {F, F, F}, {F, F, F}});
        for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) load(h, x, z, x == 1 && z == 1 ? RodSpec.RA226BE : RodSpec.MEU);
        double[] written = {0};
        ContaminationSink was = ContaminationSink.get();
        ContaminationSink.install(new ContaminationSink() {
            @Override
            public void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount) { written[0] += amount; }

            @Override
            public double levelAt(ServerLevel level, BlockPos pos) { return written[0]; }
        });
        try {
            RbmkReactor r = open(h, cells);
            r.lever(1);
            for (int t = 0; t < 20_000 && !r.melted(); t++) r.tick();
            h.assertTrue(r.melted(), "an uncontrolled core never melted down (hottest " + Math.round(r.last().hottest()) + " °C)");
            h.assertTrue(written[0] > 0, "the meltdown wrote no contamination");
            h.assertBlockPresent(RbmkRegistry.DEBRIS.get(), new BlockPos(2, 1, 2));
        } finally {
            ContaminationSink.install(was);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void az5DrivesEveryRodIn(GameTestHelper h) {
        ColumnType F = ColumnType.FUEL, C = ColumnType.CONTROL, A = ColumnType.CONTROL_AUTO;
        List<BlockPos> cells = build(h, new ColumnType[][] {{C, F, C}, {F, A, F}, {C, F, C}});
        RbmkReactor r = open(h, cells);
        r.lever(1);
        for (int t = 0; t < 600; t++) r.tick();
        h.assertTrue(column(h, 0, 0).state.level > 0.99, "the lever didn't draw the manual rods out");
        r.scram();
        for (int t = 0; t < 600; t++) r.tick();
        h.assertTrue(column(h, 0, 0).state.level < 0.01 && column(h, 1, 1).state.level < 0.01, "AZ-5 left a rod out");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void speedUpgradeDrivesRodsFaster(GameTestHelper h) {
        ColumnType C = ColumnType.CONTROL;
        List<BlockPos> cells = build(h, new ColumnType[][] {{C, C, C}, {C, C, C}, {C, C, C}});
        ReactorUpgrades was = ReactorUpgrades.get();
        try {
            RbmkReactor plain = open(h, cells);
            plain.lever(1);
            for (int t = 0; t < 100; t++) plain.tick();
            double slow = column(h, 0, 0).state.level;
            RbmkReactors.close(h.getLevel(), plain.console());
            for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) column(h, x, z).state.level = column(h, x, z).state.target = 0;
            ReactorUpgrades.install((level, console) -> new Boost(2, 1, 1, Boost.BASE_GRID, 1));
            RbmkReactor fast = open(h, cells);
            fast.lever(1);
            for (int t = 0; t < 100; t++) fast.tick();
            double quick = column(h, 0, 0).state.level;
            h.assertTrue(quick > slow * 1.5, "a speed upgrade drove rods to " + quick + ", without it " + slow);
        } finally {
            ReactorUpgrades.install(was);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boilerColumnShowsCreateAHeaterLevel(GameTestHelper h) {
        ColumnType F = ColumnType.FUEL, B = ColumnType.BOILER, M = ColumnType.MODERATOR;
        List<BlockPos> cells = build(h, new ColumnType[][] {{F, M, F}, {M, B, M}, {F, M, F}});
        load(h, 0, 0, RodSpec.RA226BE);
        load(h, 2, 0, RodSpec.MEU);
        load(h, 0, 2, RodSpec.MEU);
        load(h, 2, 2, RodSpec.MEU);
        RbmkReactor r = open(h, cells);
        for (int t = 0; t < 20_000 && column(h, 1, 1).state.boilerLevel < 1 && !r.melted(); t++) r.tick();
        h.assertTrue(column(h, 1, 1).state.boilerLevel >= 1, "the boiler column never reached boiling (" + Math.round(column(h, 1, 1).state.heat) + " °C)");
        h.succeed();
    }

    /** Loads {@code rod} (its state on the stack) into the fuel column at {@code x, z}. */
    private static void load(GameTestHelper h, int x, int z, Rod rod) {
        h.assertTrue(column(h, x, z).insertRod(FuelRodItem.stackOf(rod)), "column took no rod");
    }

    /** Sources either side of each breeder: {@code S U S T S}, one row. */
    private static List<BlockPos> breederRow(GameTestHelper h, double dose) {
        ColumnType F = ColumnType.FUEL;
        List<BlockPos> cells = build(h, new ColumnType[][] {{F, F, F, F, F}});
        for (int x = 0; x < 5; x += 2) load(h, x, 0, RodSpec.RA226BE);
        load(h, 1, 0, new Rod(RodSpec.U238, dose, 0, 20, 20));
        load(h, 3, 0, new Rod(RodSpec.TH232, dose, 0, 20, 20));
        return cells;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void breederRodComesOutAsBredFuel(GameTestHelper h) {
        RbmkReactor r = open(h, breederRow(h, 2_000));
        for (int t = 0; t < 400; t++) r.tick();
        h.assertTrue(!r.melted(), "two sources and two breeders melted down");
        ItemStack mox = column(h, 1, 0).takeRod(), heu = column(h, 3, 0).takeRod();
        h.assertTrue(mox.is(RbmkRegistry.ROD_ITEMS.get(RodSpec.MOX).get()), "the uranium-238 breeder came out as " + mox);
        h.assertTrue(heu.is(RbmkRegistry.ROD_ITEMS.get(RodSpec.HEU233).get()), "the thorium breeder came out as " + heu);
        h.assertTrue(FuelRodItem.rodOf(mox).enrichment() > 0.99, "the bred MOX rod was not fresh");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void yieldUpgradeBreedsMore(GameTestHelper h) {
        ReactorUpgrades was = ReactorUpgrades.get();
        try {
            List<BlockPos> cells = breederRow(h, RodSpec.BREED_DOSE);
            RbmkReactor plain = open(h, cells);
            for (int t = 0; t < 200; t++) plain.tick();
            double slow = plain.rodAt(cells.get(1)).bredShare();
            RbmkReactors.close(h.getLevel(), plain.console());
            column(h, 1, 0).takeRod();
            load(h, 1, 0, Rod.fresh(RodSpec.U238));
            ReactorUpgrades.install((level, console) -> new Boost(1, 1, 1, Boost.BASE_GRID, 2));
            RbmkReactor rich = open(h, cells);
            for (int t = 0; t < 200; t++) rich.tick();
            double quick = rich.rodAt(cells.get(1)).bredShare();
            h.assertTrue(slow > 0, "a breeder between two sources bred nothing");
            h.assertTrue(quick > slow * 1.8, "a yield upgrade bred " + quick + ", without it " + slow);
        } finally {
            ReactorUpgrades.install(was);
        }
        h.succeed();
    }

    /**
     * #2821: {@link RbmkReactor#breeding()} reports one entry per breeder kind loaded, in {@link RodSpec} order, with its
     * count and the mean share bred its rods report; a core with no breeders reports none.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void breedingReportsEachBreederKind(GameTestHelper h) {
        List<BlockPos> cells = breederRow(h, RodSpec.BREED_DOSE);
        RbmkReactor r = open(h, cells);
        for (int t = 0; t < 200; t++) r.tick();
        List<RbmkReactor.Breeding> bred = r.breeding();
        h.assertTrue(bred.size() == 2, "a row of one U-238 and one Th-232 breeder reported " + bred.size() + " kinds");
        h.assertTrue(bred.get(0).spec() == RodSpec.U238 && bred.get(1).spec() == RodSpec.TH232, "breeding() out of RodSpec order: " + bred);
        for (int i = 0; i < 2; i++) {
            RbmkReactor.Breeding b = bred.get(i);
            double rod = r.rodAt(cells.get(1 + 2 * i)).bredShare();
            h.assertTrue(b.rods() == 1, b.spec() + " counted " + b.rods() + " rods, not 1");
            h.assertTrue(b.bred() > 0 && b.bred() < 1, b.spec() + " read " + b.bred() + " bred after 200 ticks between sources");
            h.assertTrue(Math.abs(b.bred() - rod) <= 1e-9, b.spec() + " read " + b.bred() + ", its rod " + rod);
        }
        RbmkReactors.close(h.getLevel(), r.console());
        column(h, 1, 0).takeRod();
        column(h, 3, 0).takeRod();
        h.assertTrue(open(h, cells).breeding().isEmpty(), "a core of sources alone reported breeding");
        h.succeed();
    }

    /**
     * #2776: the templates are square, and a rectangular core is a square padded with blank columns. A stream that
     * crosses a blank reaches no rod, so the padded strip burns exactly the flux of the bare one.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void blankPaddedStripBurnsLikeTheBareStrip(GameTestHelper h) {
        ColumnType F = ColumnType.FUEL, B = ColumnType.BLANK;
        List<BlockPos> padded = build(h, new ColumnType[][] {{B, B, B}, {F, F, F}, {B, B, B}});
        List<BlockPos> bare = build(h, new ColumnType[][] {{F, F, F}}, 4);
        for (int z : new int[] {1, 4}) {
            load(h, 0, z, RodSpec.RA226BE);
            load(h, 1, z, RodSpec.MEU);
            load(h, 2, z, RodSpec.MEU);
        }
        RbmkReactor square = open(h, padded), strip = open(h, bare, 4);
        h.assertTrue(square.width() == 3 && square.depth() == 3 && strip.width() == 3 && strip.depth() == 1, "the grids opened at the wrong size");
        for (int t = 0; t < 200; t++) {
            square.tick();
            strip.tick();
        }
        double a = square.last().flux(), b = strip.last().flux();
        h.assertTrue(!square.melted() && !strip.melted(), "a three-rod strip melted down");
        h.assertTrue(b > 0 && Math.abs(a - b) <= b * 1e-9, "the blank-padded strip burned " + a + ", the bare strip " + b);
        h.succeed();
    }

    /**
     * #2774: with nobody at the lid, the fuel crane lifts a spent rod into the storage column and lowers a fresh one from
     * its rack into the emptied fuel column; a speed upgrade makes each move quicker.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void craneSwapsSpentRodFasterUnderSpeed(GameTestHelper h) {
        ColumnType F = ColumnType.FUEL, S = ColumnType.STORAGE;
        List<BlockPos> cells = build(h, new ColumnType[][] {{F, S}});
        BlockPos at = new BlockPos(0, 3, 0);
        h.setBlock(at, RbmkRegistry.CRANE.get());
        Crane.CraneEntity crane = (Crane.CraneEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        ReactorUpgrades was = ReactorUpgrades.get();
        try {
            int slow = craneSwapTicks(h, cells, crane);
            ReactorUpgrades.install((level, console) -> new Boost(2, 1, 1, Boost.BASE_GRID, 1));
            int quick = craneSwapTicks(h, cells, crane);
            h.assertTrue(slow > 0, "the crane never swapped the spent rod");
            h.assertTrue(quick > 0 && quick * 1.5 < slow, "a speed upgrade swapped in " + quick + " ticks, without it " + slow);
        } finally {
            ReactorUpgrades.install(was);
        }
        h.succeed();
    }

    /** Loads a spent rod and racks a fresh one, opens the reactor afresh, and counts crane ticks to the swap (-1 never). */
    private static int craneSwapTicks(GameTestHelper h, List<BlockPos> cells, Crane.CraneEntity crane) {
        ColumnBlockEntity fuel = column(h, 0, 0), store = column(h, 1, 0);
        fuel.takeRod();
        while (!store.takeRod().isEmpty()) store.setChanged();
        load(h, 0, 0, new Rod(RodSpec.MEU, 0, 0, 20, 20));
        h.assertTrue(crane.rack().insertItem(0, new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get()), false).isEmpty(), "the rack took no rod");
        RbmkReactors.close(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)));
        RbmkReactor r = open(h, cells);
        r.tick();
        for (int t = 1; t <= Crane.MOVE_TICKS * 6; t++) {
            crane.tick(h.getLevel());
            Rod now = fuel.peekRod();
            if (now != null && !Crane.spent(now) && store.peekRod() != null) {
                var log = r.activity().collect(h.getLevel().getGameTime());
                h.assertTrue(log.size() == 2, "the swap must record exactly two committed moves");
                var a = log.get(0);
                var b = log.get(1);
                h.assertTrue(a.kind() == ReactorActivity.Kind.SPENT && a.from().equals(fuel.getBlockPos())
                        && a.to().equals(store.getBlockPos()) && a.via().equals(crane.getBlockPos())
                        && a.count() == 1 && a.slot() == -1, "spent movement has the wrong endpoints");
                h.assertTrue(b.kind() == ReactorActivity.Kind.LOAD && b.from().equals(crane.getBlockPos())
                        && b.to().equals(fuel.getBlockPos()) && b.slot() == 0 && b.count() == 1,
                        "the rack did not supply the recorded slot");
                h.assertTrue(r.activity().collect(h.getLevel().getGameTime()).isEmpty(), "a swap replayed");
                h.assertTrue(crane.rack().getStackInSlot(0).isEmpty(), "a fresh rod was doubled");
                int draws = 0;
                while (store.peekRod() != null && draws++ < Crane.MOVE_TICKS * 2) crane.tick(h.getLevel());
                var unload = r.activity().collect(h.getLevel().getGameTime());
                h.assertTrue(unload.size() == 1 && unload.getFirst().kind() == ReactorActivity.Kind.UNLOAD
                        && unload.getFirst().from().equals(store.getBlockPos())
                        && unload.getFirst().to().equals(crane.getBlockPos())
                        && unload.getFirst().slot() == Crane.IN,
                        "the cooled rod never reached the first output slot");
                h.assertTrue(!crane.rack().extractItem(Crane.IN, 1, false).isEmpty()
                        && crane.rack().extractItem(Crane.IN, 1, false).isEmpty(), "wrong cooled output count");
                return t;
            }
        }
        return -1;
    }
}
