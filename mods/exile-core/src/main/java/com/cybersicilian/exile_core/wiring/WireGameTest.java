package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Exile Core's energy wires without Ender IO (#1230): four colours share a tile and never join, FE runs on each
 * colour alone at up to 10,000 FE a tick, and a facade hides the wire. Batteries are {@link TestBatteries}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WireGameTest {
    private static final BlockPos W = new BlockPos(1, 2, 2), M = new BlockPos(2, 2, 2), E = new BlockPos(3, 2, 2);
    /** Which side of W (source) and E (sink) each colour's battery sits on. */
    private static final Map<WireColour, Direction> SIDE = new EnumMap<>(Map.of(WireColour.RED, Direction.NORTH,
            WireColour.BLUE, Direction.SOUTH, WireColour.GREEN, Direction.UP, WireColour.YELLOW, Direction.DOWN));
    private static final Map<WireColour, Integer> SENT = new EnumMap<>(Map.of(WireColour.RED, 25_000,
            WireColour.BLUE, 2_000, WireColour.GREEN, 3_000, WireColour.YELLOW, 4_000));

    private WireGameTest() {}

    private static WireBundleBlockEntity tile(GameTestHelper h, BlockPos rel, WireColour... colours) {
        h.setBlock(rel, Wiring.BUNDLE.get());
        WireBundleBlockEntity be = (WireBundleBlockEntity) h.getBlockEntity(rel);
        for (WireColour c : colours) be.add(c);
        return be;
    }

    @GameTest(template = "empty")
    public static void aBulbFollowsTheStrandAtAnyRank(GameTestHelper h) {
        var look = tile(h, M, WireColour.values()).look();
        for (var colour : WireColour.values()) {
            var centre = new net.minecraft.world.phys.Vec3(WireGeometry.centre(colour, Direction.Axis.X),
                    WireGeometry.centre(colour, Direction.Axis.Y), WireGeometry.centre(colour, Direction.Axis.Z));
            var edge = centre.add(WireGeometry.HALF, 0, 0);
            for (boolean trained : new boolean[]{false, true}) {
                var exact = TestLamp.probe(look, edge, trained);
                h.assertTrue(exact != null && exact.colour() == colour, "exact contact on " + colour);
                h.assertTrue(TestLamp.probe(look, edge.add(0.6, 0, 0), trained) == null, "clear miss");
            }
            var near = edge.add(0.4, 0, 0);
            var assisted = TestLamp.probe(look, near, true);
            h.assertTrue(TestLamp.probe(look, near, false) == null && assisted != null && assisted.colour() == colour,
                    "a practiced probe steadies a near miss");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void substationsKeepStrandsAndFaultsSeparate(GameTestHelper h) {
        h.setBlock(W.below(), Blocks.COPPER_BLOCK);
        var a = tile(h, W, WireColour.RED);
        var b = tile(h, E, WireColour.BLUE);
        Substations.bind(a, b.getBlockPos(), true);
        Substations.bind(b, a.getBlockPos(), false);
        var level = h.getLevel();
        h.assertTrue(WireGrid.walk(level, a.getBlockPos(), WireColour.RED).tiles().length == 1, "mixed colours");
        b.setMode(WireColour.BLUE, Direction.UP, WireMode.OFF);
        h.assertTrue(b.splice(WireColour.BLUE, WireColour.RED), "replacement refused");
        h.assertTrue(b.mode(WireColour.RED, Direction.UP) == WireMode.OFF, "socket reset during live repair");
        var network = WireGrid.walk(level, a.getBlockPos(), WireColour.RED);
        h.assertTrue(network.tiles().length == 2, "remote tile missing");
        h.setBlock(W.below(), Blocks.AIR);
        h.assertTrue(network.stale(), "removed transformer kept a live link");
        h.assertTrue(WireGrid.walk(level, b.getBlockPos(), WireColour.RED).tiles().length == 1, "backfeed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void fourColoursShareATileAndNeverJoin(GameTestHelper h) {
        WireBundleBlockEntity m = tile(h, M, WireColour.values());
        WireBundleBlockEntity e = tile(h, E, WireColour.RED);
        h.assertFalse(m.add(WireColour.RED), "a second red wire fits in the tile");
        for (WireColour c : WireColour.values()) {
            h.assertTrue(m.has(c), c + " is missing from the shared tile");
            h.assertValueEqual(c == WireColour.RED, m.look().toWire(c, Direction.EAST), c + " joins the red-only tile");
        }
        h.assertTrue(e.look().toWire(WireColour.RED, Direction.WEST), "red does not join red");
        m.setMode(WireColour.RED, Direction.EAST, WireMode.OFF);
        h.assertFalse(e.look().toWire(WireColour.RED, Direction.WEST), "red stays joined across a side set off");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void powerRunsOnEachColourAlone(GameTestHelper h) {
        Arena.forceLoad(h, new BlockPos(0, 0, 0), new BlockPos(4, 4, 4));
        Map<WireColour, EnergyStorage> sources = new EnumMap<>(WireColour.class);
        Map<WireColour, EnergyStorage> sinks = new EnumMap<>(WireColour.class);
        for (WireColour c : WireColour.values()) {
            BlockPos src = W.relative(SIDE.get(c)), sink = E.relative(SIDE.get(c));
            sources.put(c, TestBatteries.put(h.absolutePos(src), 100_000, SENT.get(c)));
            sinks.put(c, TestBatteries.put(h.absolutePos(sink), 100_000, 0));
            h.setBlock(src, Blocks.LODESTONE);
            h.setBlock(sink, Blocks.LODESTONE);
        }
        WireBundleBlockEntity w = tile(h, W, WireColour.values());
        tile(h, M, WireColour.values());
        WireBundleBlockEntity e = tile(h, E, WireColour.values());
        for (WireColour c : WireColour.values()) {   // each battery is wired to its own colour only
            for (WireColour other : WireColour.values()) {
                w.setMode(other, SIDE.get(c), other == c ? WireMode.EXTRACT : WireMode.OFF);
                e.setMode(other, SIDE.get(c), other == c ? WireMode.INSERT : WireMode.OFF);
            }
        }
        IEnergyStorage push = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(W), Direction.NORTH);
        h.assertTrue(push != null, "the red source's side takes no energy in");
        h.assertValueEqual(Wiring.RATE, push.receiveEnergy(50_000, true), "FE one wire takes in a tick");
        int[] last = {0};
        h.onEachTick(() -> {
            int now = sinks.get(WireColour.RED).getEnergyStored();
            if (now - last[0] > Wiring.RATE) h.fail("red moved " + (now - last[0]) + " FE in one tick");
            last[0] = now;
        });
        h.succeedWhen(() -> {
            for (WireColour c : WireColour.values()) {
                h.assertValueEqual(SENT.get(c), sinks.get(c).getEnergyStored(), c + " sink");
                h.assertValueEqual(0, sources.get(c).getEnergyStored(), c + " source");
            }
        });
    }

    /** Two cables reaching the same last 37 FE of space must not withdraw 74 FE. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void twoFacesOneStore(GameTestHelper h) {
        var red = WireColour.RED;
        var source = TestBatteries.put(h.absolutePos(W.west()), 1000, 500);
        var target = TestBatteries.put(h.absolutePos(M.north()), 100, 63);
        TestBatteries.put(h.absolutePos(E.north()), target);
        for (var p : List.of(W.west(), M.north(), E.north())) h.setBlock(p, Blocks.LODESTONE);
        var w = tile(h, W, red);
        var m = tile(h, M, red);
        var e = tile(h, E, red);
        w.setMode(red, Direction.WEST, WireMode.EXTRACT);
        m.setMode(red, Direction.NORTH, WireMode.INSERT);
        e.setMode(red, Direction.NORTH, WireMode.INSERT);
        for (var be : List.of(w, m, e)) be.relink();
        h.runAfterDelay(5, () -> {
            h.assertValueEqual(100, target.getEnergyStored(), "shared sink");
            h.assertValueEqual(463, source.getEnergyStored(), "source overcharged");
            h.succeed();
        });
    }

    /** A side's mode reaches the look the client draws, so the socket plate shows it at rest (#1301). */
    @GameTest(template = "empty")
    public static void aSocketShowsItsSidesMode(GameTestHelper h) {
        BlockPos battery = M.north();
        TestBatteries.put(h.absolutePos(battery), 1_000, 0);
        h.setBlock(battery, Blocks.LODESTONE);
        WireBundleBlockEntity m = tile(h, M, WireColour.RED, WireColour.BLUE);
        m.relink();
        h.assertTrue(m.look().toBlock(WireColour.RED, Direction.NORTH), "red is not wired to the battery");
        Set<String> shapes = new HashSet<>();
        for (WireMode mode : List.of(WireMode.BOTH, WireMode.INSERT, WireMode.EXTRACT)) {
            m.setMode(WireColour.RED, Direction.NORTH, mode);
            h.assertValueEqual(mode, m.look().socket(WireColour.RED, Direction.NORTH), "red's socket mode");
            h.assertValueEqual(WireMode.BOTH, m.look().socket(WireColour.BLUE, Direction.NORTH), "blue's socket took red's mode");
            List<String> plates = WireGeometry.parts(m.look()).stream()
                    .filter(p -> p.socket() == mode && p.colour() == WireColour.RED).map(p -> Arrays.toString(p.box().at())).toList();
            h.assertFalse(plates.isEmpty(), mode + " socket draws no plate");
            shapes.add(String.join(";", plates));
        }
        h.assertValueEqual(3, shapes.size(), "socket shapes that differ by mode");
        m.setMode(WireColour.RED, Direction.NORTH, WireMode.OFF);
        h.assertFalse(m.look().toBlock(WireColour.RED, Direction.NORTH), "an off side still shows a socket");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aFacadeHidesTheWire(GameTestHelper h) {
        WireBundleBlockEntity m = tile(h, M, WireColour.RED, WireColour.BLUE);
        m.setFacade(Blocks.STONE_BRICKS.defaultBlockState(), FacadeKind.PLAIN);
        h.assertFalse(Shapes.joinIsNotEmpty(Shapes.block(), h.getBlockState(M).getShape(h.getLevel(), h.absolutePos(M),
                CollisionContext.empty()), BooleanOp.ONLY_FIRST), "a facade's shape is not a full block");
        h.assertFalse(m.look().showsWires(false), "wires show through a stone brick facade");
        h.assertTrue(m.look().showsWires(true), "a wrench does not reveal the wires");
        m.setFacade(Blocks.GLASS.defaultBlockState(), FacadeKind.PLAIN);
        h.assertTrue(m.look().showsWires(false), "a plain glass facade hides the wires");
        m.setFacade(Blocks.GLASS.defaultBlockState(), FacadeKind.TRANSPARENT_HARDENED);
        h.assertFalse(m.look().showsWires(false), "a transparent glass facade shows the wires");
        h.assertValueEqual(Blocks.OBSIDIAN.getExplosionResistance(),
                h.getBlockState(M).getExplosionResistance(h.getLevel(), h.absolutePos(M), null), "hardened blast resistance");
        List<ItemStack> drops = m.drops();
        h.assertValueEqual(3, drops.size(), "drops (two wires and the facade)");
        h.assertTrue(drops.get(2).get(Wiring.FACADE_PAINT.get()) == Blocks.GLASS, "the facade lost its paint");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aFacadeTakesABlocksLookAtTheBench(GameTestHelper h) {
        var recipe = new FacadePaintRecipe(CraftingBookCategory.MISC);
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Wiring.facade(FacadeKind.PLAIN)), new ItemStack(Items.STONE_BRICKS)));
        h.assertTrue(recipe.matches(input, h.getLevel()), "facade and stone bricks do not match");
        ItemStack out = recipe.assemble(input, h.getLevel().registryAccess());
        h.assertTrue(out.get(Wiring.FACADE_PAINT.get()) == Blocks.STONE_BRICKS, "facade painted as " + out.get(Wiring.FACADE_PAINT.get()));
        h.assertTrue(recipe.getRemainingItems(input).get(1).is(Items.STONE_BRICKS), "the stone bricks did not come back");
        var lone = CraftingInput.of(1, 1, List.of(new ItemStack(Wiring.facade(FacadeKind.PLAIN))));
        h.assertFalse(recipe.matches(lone, h.getLevel()), "a lone facade matched");
        h.succeed();
    }
}
