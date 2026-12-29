package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.power.beam.BeamOptics;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Long Noon Reach (#3300): soft light rule, the Keeper's Hall's plan (#3454), mirror check, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LongNoonGameTest {
    private LongNoonGameTest() {}

    private static net.minecraft.world.level.block.Block altar() {
        return CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "noon_follow")
    public static void visitorsReadOneCollectorPulse(GameTestHelper h) {
        h.assertTrue(NoonWatch.reader(new ItemStack(ReachRegistry.STARLIT_LENS.get())), "Lens should read a pulse");
        h.assertTrue(NoonWatch.reader(new ItemStack(Items.AMETHYST_SHARD)), "a shard should still work");
        h.assertFalse(NoonWatch.reader(new ItemStack(Items.GLASS)), "ordinary glass is not a reader");
        h.assertTrue(LongNoonRule.isMirror(altar().defaultBlockState()), "Ritual Cairn should collect");
        ServerLevel level = h.getLevel();
        var at = new BlockPos(1, 1, 1);
        h.setBlock(at, altar());
        BlockPos source = h.absolutePos(at);
        var first = MockPlayers.join(h, "noon_first");
        var second = MockPlayers.join(h, "noon_second");
        try {
            var visited = new HashMap<BlockPos, NoonBeam.Pulse>();
            var sent = new NoonBeam.Pulse(777, NoonBeam.Stop.SENT, source.east(5));
            visited.put(source, sent);
            for (var reader : java.util.List.of(first, second)) {
                reader.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(source.east(19)));
                h.assertTrue(NoonWatch.toggle(reader, source, altar())
                        && NoonWatch.tick(reader, level, visited) == sent, "reader lost the existing pulse");
            }
            var cold = new HashMap<BlockPos, NoonBeam.Pulse>();
            var initial = NoonWatch.tick(second, level, cold);
            h.assertTrue(initial != null && cold.size() == 1 && cold.get(source) == initial
                    && NoonWatch.tick(first, level, cold) == initial && cold.size() == 1,
                    "two visitors ran the same collector twice on the first cycle");
            h.assertTrue(!NoonWatch.toggle(first, source, altar())
                    && NoonWatch.tick(first, level, visited) == null
                    && NoonWatch.tick(second, level, visited) == sent && visited.size() == 1,
                    "one reader changed the other reader or supplied a second pulse");
            h.setBlock(at, Blocks.AIR);
            h.assertTrue(NoonWatch.tick(second, level, visited) == null, "removed collector kept a pulse");
        } finally {
            MockPlayers.leave(second);
            MockPlayers.leave(first);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void longNoonRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(LongNoonRule.machineRate(level) == 1.0, "overworld runs at full rate");
        h.assertTrue(LongNoonRule.isMirror(altar().defaultBlockState()), "Ritual Cairn acts as noon reflector");
        h.assertTrue(LongNoonRule.isMirror(Blocks.END_ROD.defaultBlockState()), "end rod acts as noon reflector");

        // The hall is the Glass Belfry's size (#3454): 49 across, so it is checked as a plan, not built in this box.
        // Every site the Prism Choir's fight stands a mirror on is on the floor, and no column or lamp is on one.
        java.util.Set<Long> mirrors = new java.util.HashSet<>();
        for (int i = 0; i < 8; i++) {
            int[] inner = LongNoonHall.site(i * 2, 11), rim = LongNoonHall.site(i * 2 + 1, 20);
            h.assertTrue(LongNoonHall.onFloor(inner[0], inner[1]) && LongNoonHall.onFloor(rim[0], rim[1]),
                    "mirror sites " + i + " lie on the Belfry floor");
            mirrors.add(BlockPos.asLong(inner[0], 0, inner[1]));
            mirrors.add(BlockPos.asLong(rim[0], 0, rim[1]));
        }
        h.assertTrue(mirrors.size() == 16, "the sixteen mirror sites are sixteen columns");
        for (int i = 0; i < 8; i++) {
            int[] column = LongNoonHall.site(i * 2 + 1, LongNoonHall.COLUMNS);
            int[] lampIn = LongNoonHall.site(i * 2, LongNoonHall.LAMP_INNER), lampOut = LongNoonHall.site(i * 2 + 1, LongNoonHall.LAMP_OUTER);
            h.assertTrue(LongNoonHall.onFloor(column[0], column[1]), "column " + i + " stands on the floor's rim");
            h.assertTrue(!mirrors.contains(BlockPos.asLong(column[0], 0, column[1]))
                    && !mirrors.contains(BlockPos.asLong(lampIn[0], 0, lampIn[1]))
                    && !mirrors.contains(BlockPos.asLong(lampOut[0], 0, lampOut[1])), "no column or lamp is on a mirror's site");
            int far = column[0] * column[0] + column[1] * column[1];
            h.assertTrue(far > 21 * 21, "column " + i + " stands behind the rim mirrors");
        }
        BlockPos center = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos seat = LongNoonHall.seat(center);
        h.assertTrue(!LongNoonHall.onFloor(seat.getX() - center.getX(), seat.getZ() - center.getZ()),
                "the Lens-grinder sits outside the floor");

        h.assertTrue(ReachFauna.PRISM_GRAZER.get().create(level) != null, "Prism Grazer spawns");
        h.assertTrue(ReachFauna.GLINT_HUNTER.get().create(level) != null, "Glint Hunter spawns");
        h.assertTrue(ReachFauna.MIRROR_RAIDER.get().create(level) != null, "Mirror Raider spawns");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void noonPulseCannotDuplicateOrJumpADarkCell(GameTestHelper h) {
        BlockPos at = BlockPos.ZERO;
        Map<BlockPos, BlockState> path = new HashMap<>();
        BlockState solid = Blocks.STONE.defaultBlockState();
        path.put(at, Blocks.PRISMARINE.defaultBlockState());
        h.assertTrue(NoonBeam.route(at, path::get, (pos, face, fe) -> fe) == 0, "a similar name does not collect light");
        path.put(at, Blocks.END_ROD.defaultBlockState());
        path.put(at.east(), solid);
        path.put(at.west(16), solid);
        path.put(at.south(17), solid);
        path.put(at.north(3), solid);
        for (int i = 1; i <= 16; i++) path.put(at.south(i), Blocks.AIR.defaultBlockState());
        for (int i = 1; i < 16; i++) path.put(at.west(i), Blocks.AIR.defaultBlockState());
        path.put(at.north(), Blocks.WATER.defaultBlockState()); // Second cell deliberately absent.
        Set<BlockPos> served = new HashSet<>();
        int sent = NoonBeam.route(at, path::get, (pos, face, fe) -> {
            h.assertTrue(served.add(pos), "a partial adjacent sink cannot receive again along its ray");
            if (pos.equals(at.east())) {
                h.assertTrue(face == Direction.WEST && fe == LongNoonRule.NOON_BEAM_FE, "local sink goes first");
                return 17;
            }
            h.assertTrue(pos.equals(at.west(16)) && face == Direction.EAST, "within range and continuous");
            h.assertTrue(fe == LongNoonRule.NOON_BEAM_FE - 17, "only the unspent light can travel");
            return 11;
        });
        h.assertTrue(sent == 28 && served.size() == 2, "a pulse is counted once even when part remains");
        path.put(at.west(7), solid);
        sent = NoonBeam.route(at, path::get, (pos, face, fe) -> pos.equals(at.west(16)) ? fe : 0);
        h.assertTrue(sent == 0, "an opaque block stops even when it accepts no energy");
        h.assertTrue(NoonBeam.route(at, path::get, (pos, face, fe) -> Integer.MAX_VALUE)
                == LongNoonRule.NOON_BEAM_FE, "a bad reply cannot increase the accounted energy");
        h.assertTrue(NoonBeam.route(at, path::get, (pos, face, fe) -> -1) == 0, "a negative reply cannot mint energy");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void noonMirrorHasOneSelectableFace(GameTestHelper h) {
        var mirror = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("oritech", "laser_mirror"));
        if (mirror.isEmpty()) {
            h.succeed(); // Core-only fixtures still cover the Cairn and rod.
            return;
        }
        BlockState state = mirror.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        h.assertTrue(state.is(BeamOptics.MIRRORS) && LongNoonRule.isMirror(state), "the pack's mirror is a collector");
        DirectionProperty switched = (DirectionProperty) mirror.get().getStateDefinition().getProperty("switched");
        BlockPos at = BlockPos.ZERO;
        Map<BlockPos, BlockState> path = new HashMap<>();
        path.put(at, state.setValue(switched, Direction.SOUTH).setValue(BlockStateProperties.POWERED, false));
        path.put(at.east(), Blocks.STONE.defaultBlockState());
        path.put(at.south(), Blocks.STONE.defaultBlockState());
        NoonBeam.Receiver route = (pos, face, fe) -> pos.equals(at.east()) ? 1 : 2;
        h.assertTrue(NoonBeam.route(at, path::get, route) == 1, "only the normal face shines");
        path.put(at, path.get(at).setValue(BlockStateProperties.POWERED, true));
        h.assertTrue(NoonBeam.route(at, path::get, route) == 2, "power switches the target");
        path.put(at.south(), state);
        path.put(at.south().east(), state.setValue(BlockStateProperties.FACING, Direction.NORTH));
        path.put(at.east(), state.setValue(BlockStateProperties.FACING, Direction.WEST));
        h.assertTrue(NoonBeam.route(at, path::get, route) == 0, "a closed path cannot receive its own light");

        path.clear();
        path.put(at, Blocks.END_ROD.defaultBlockState());
        path.put(at.east(), Blocks.STONE.defaultBlockState());
        path.put(at.north(), state);
        path.put(at.north().east(), state.setValue(BlockStateProperties.FACING, Direction.SOUTH));
        Set<Direction> ports = new HashSet<>();
        int around = NoonBeam.route(at, path::get, (pos, face, fe) -> {
            h.assertTrue(pos.equals(at.east()) && ports.add(face), "try only each reachable face once");
            return face == Direction.NORTH ? 19 : 0;
        });
        h.assertTrue(around == 19 && ports.equals(Set.of(Direction.WEST, Direction.NORTH)),
                "a closed west port leaves the mirrored north port available");
        ports.clear();
        int direct = NoonBeam.route(at, path::get, (pos, face, fe) -> {
            ports.add(face);
            return 7;
        });
        h.assertTrue(direct == 7 && ports.equals(Set.of(Direction.WEST)), "a partial receipt closes every other port");
        // A player following this route walks beyond the ordinary sixteen-block collector scan.
        path.clear();
        path.put(at, state);
        for (int i = 1; i <= 16; i++) {
            path.put(at.east(i), Blocks.AIR.defaultBlockState());
            path.put(at.east(16).south(i), Blocks.AIR.defaultBlockState());
        }
        path.put(at.east(16), state.setValue(BlockStateProperties.FACING, Direction.SOUTH));
        path.put(at.east(16).south(16), state);
        for (int i = 17; i < 24; i++) path.put(at.east(i).south(16), Blocks.AIR.defaultBlockState());
        BlockPos sink = at.east(24).south(16);
        path.put(sink, Blocks.STONE.defaultBlockState());
        int[] writes = {0};
        var lit = NoonBeam.trace(at, path::get, (pos, face, fe) -> {
            h.assertTrue(pos.equals(sink) && face == Direction.WEST, "wrong receiver or face");
            writes[0]++;
            return fe;
        });
        h.assertTrue(lit.stop() == NoonBeam.Stop.SENT && lit.at().equals(sink)
                && lit.sent() == LongNoonRule.NOON_BEAM_FE && writes[0] == 1, "a receipt spent the pulse twice");
        var dark = NoonBeam.trace(at, path::get, (pos, face, fe) -> 0);
        h.assertTrue(dark.at().equals(sink) && dark.stop() == NoonBeam.Stop.BLOCKED && dark.sent() == 0,
                "closed receiver was credited");
        path.remove(at.east(16).south(4));
        var asleep = NoonBeam.trace(at, path::get, (pos, face, fe) -> { throw new AssertionError("skipped dark cell"); });
        h.assertTrue(asleep.stop() == NoonBeam.Stop.UNLOADED && asleep.at().equals(at.east(16).south(4)),
                "missing segment not identified");
        path.put(at.east(16), state.setValue(BlockStateProperties.FACING, Direction.WEST));
        var loop = NoonBeam.trace(at, path::get, (pos, face, fe) -> fe);
        h.assertTrue(loop.stop() == NoonBeam.Stop.LOOP && loop.sent() == 0, "back turn reported a receipt");
        h.succeed();
    }
}
