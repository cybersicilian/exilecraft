package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile.rules.world.MineAir;
import com.cybersicilian.exile.rules.world.MineAir.Canary;
import com.cybersicilian.exile.rules.world.MineAir.Pocket;
import com.cybersicilian.exile.rules.world.MineAir.Rules;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The deep mine (#321) in a sealed stone working built inside the 7x8x7 room: gas found at mine time, the canary
 * falling quiet, a torch setting firedamp off, an opening to the sky sweeping it out, and a timber prop holding a wide
 * roof that otherwise falls. The depth line is moved above the room, so the working counts as deep wherever the test
 * runs. Nothing here waits on a tick: every check is the mine-time read itself.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DeepMineGameTest {
    private DeepMineGameTest() {}

    /** The face, in the middle of the working. */
    private static final BlockPos FACE = new BlockPos(3, 2, 3);

    /** Stone all round the room's 5x2x5 middle (floor at 1, roof at 4), so no air reaches the sky. */
    private static void seal(GameTestHelper h) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                for (int y = 1; y <= 4; y++) {
                    boolean inside = x > 0 && x < 6 && z > 0 && z < 6 && y > 1 && y < 4;
                    h.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
                }
            }
        }
    }

    /**
     * Waits until the light engine has the roof (or the opening in it): ventilation asks {@code canSeeSky}, which reads sky
     * light, and the threaded light engine works that out a tick or more after the blocks are set. Checked the same tick,
     * a freshly sealed working can still read as open to the sky, and the seam's gas is swept out as it gathers.
     */
    private static Runnable lightIs(GameTestHelper h, BlockPos rel, boolean sky) {
        return () -> h.assertTrue(h.getLevel().canSeeSky(h.absolutePos(rel)) == sky,
                (sky ? "the sky's light reaches " : "the roof's shadow reaches ") + rel);
    }

    /**
     * Waits until no cell of the sealed working reads the sky. {@link Ventilation#ventilated} walks every open cell and
     * asks {@code canSeeSky} of each, and the light engine takes the old sky light out on its own thread, cell by cell:
     * the face alone going dark (what the tests waited for before) says nothing of the corners, and one cell still at
     * full sky light sweeps the whole pocket out ("the sealed working holds gas: Pocket[methane=0.0, ...]", pass 5).
     * Once the roof is on a cell that has gone dark never reads full sky light again.
     */
    private static Runnable dark(GameTestHelper h) {
        return () -> {
            String lit = seesSky(h);
            h.assertTrue(lit.isEmpty(), "the roof's shadow has not reached all of the working:" + lit);
        };
    }

    /** The cells of the working's 5x2x5 middle that read open sky now, with their sky light; empty when none does. */
    private static String seesSky(GameTestHelper h) {
        StringBuilder lit = new StringBuilder();
        for (int x = 1; x <= 5; x++) for (int y = 2; y <= 3; y++) for (int z = 1; z <= 5; z++) {
            BlockPos at = h.absolutePos(new BlockPos(x, y, z));
            if (h.getLevel().canSeeSky(at)) {
                lit.append(' ').append(x).append(',').append(y).append(',').append(z).append('=')
                        .append(h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, at));
            }
        }
        return lit.toString();
    }

    /** The world's rules with the depth line above the test, so the room is deep. */
    private static Rules deep(GameTestHelper h) {
        return MineAirData.withDepthLine(MineAirData.INSTANCE.rules(), h.absolutePos(FACE).getY() + 64);
    }

    /** Mines {@code times} coal seam faces at {@link #FACE}: the pocket after the last. */
    private static Pocket gas(GameTestHelper h, Rules r, int times) {
        ServerLevel level = h.getLevel();
        BlockPos face = h.absolutePos(FACE);
        GasPockets.get(level).set(level, face, Pocket.EMPTY);
        Pocket p = Pocket.EMPTY;
        for (int i = 0; i < times; i++) p = MineGas.sample(level, face, Blocks.COAL_ORE.defaultBlockState(), r);
        return p;
    }

    @GameTest(template = "room7")
    public static void sealedSeamGathersFiredamp(GameTestHelper h) {
        seal(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    Rules r = deep(h);
                    Pocket p = gas(h, r, 1);
                    h.assertTrue(p.methane() >= r.seamMethane(), "a coal face in still air lets out firedamp: " + p);
                    h.assertTrue(p.blackdamp() > 0, "deep rock in still air gathers blackdamp: " + p);
                    Pocket read = GasPockets.get(h.getLevel()).at(h.getLevel(), h.absolutePos(FACE));
                    h.assertTrue(read.methane() > 0, "the pocket is kept with the level: " + read);
                })
                .thenSucceed();
    }

    @GameTest(template = "room7")
    public static void canaryFallsQuiet(GameTestHelper h) {
        seal(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    Rules r = deep(h);
                    h.assertTrue(MineAir.canary(Pocket.EMPTY, r) == Canary.SINGS, "a canary sings in good air");
                    Pocket p = gas(h, r, 2);
                    h.assertTrue(MineAir.canary(p, r) == Canary.QUIET, "two coal faces in still air quiet the canary: " + p);
                    CompoundTag cage = new CompoundTag(), mob = new CompoundTag(), data = new CompoundTag();
                    // Naturalist 2 uses a variant of the shared bird type. Older releases used separate ids.
                    boolean legacy = BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("naturalist:canary"));
                    data.putString("id", legacy ? "naturalist:canary" : "naturalist:bird");
                    ListTag list = new ListTag();
                    list.add(data);
                    mob.put("entities", list);
                    cage.put("MobHolder", mob);
                    boolean naturalist = ModList.get().isLoaded("naturalist");
                    h.assertTrue(Canaries.holds(cage) == naturalist, "a cage holding a Naturalist songbird is read as one");
                    data.putString("id", "minecraft:rabbit");
                    h.assertFalse(Canaries.holds(cage), "a caged rabbit is not a songbird");
                })
                .thenSucceed();
    }

    @GameTest(template = "room7")
    public static void torchSetsFiredampOff(GameTestHelper h) {
        seal(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    Rules r = deep(h);
                    Pocket p = gas(h, r, (int) Math.ceil(r.explodeAt() / r.seamMethane()) + 1);
                    h.assertTrue(MineAir.explodes(p, r), "enough coal faces make the working explosive: " + p);
                    ServerLevel level = h.getLevel();
                    BlockPos torch = new BlockPos(1, 2, 1);
                    h.setBlock(torch, Blocks.TORCH.defaultBlockState());
                    ServerPlayer miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DeepMiner"));
                    miner.setGameMode(GameType.SURVIVAL);
                    Vec3 flame = MineGas.flameAt(level, miner, h.absolutePos(FACE));
                    h.assertTrue(Vec3.atCenterOf(h.absolutePos(torch)).equals(flame), "the placed torch was not the ignition point: " + flame);
                    MineGas.ignite(level, h.absolutePos(FACE), flame, p, r);
                    h.assertTrue(GasPockets.get(level).at(level, h.absolutePos(FACE)).empty(), "the blast spends the pocket");
                    h.assertTrue(!h.getBlockState(torch).is(Blocks.TORCH), "the blast takes the torch");
                })
                .thenSucceed();
    }

    @GameTest(template = "room7")
    public static void skyOpeningSweepsGasOut(GameTestHelper h) {
        seal(h);
        Rules r = deep(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    Pocket p = gas(h, r, 2);
                    h.assertTrue(p.methane() > 0, "the sealed working holds gas: " + p + " (air moves at the face "
                            + Ventilation.ventilated(h.getLevel(), h.absolutePos(FACE), r.ventReach()) + ", reach " + r.ventReach()
                            + ", depth line " + r.depthLine() + ", face y " + h.absolutePos(FACE).getY() + ", coal ore is a seam "
                            + Blocks.COAL_ORE.defaultBlockState().is(DeepMine.SEAMS) + ", cells that read the sky:" + seesSky(h) + ")");
                    h.setBlock(new BlockPos(3, 4, 3), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(lightIs(h, FACE.above(), true))
                .thenExecute(() -> {
                    Pocket after = MineGas.sample(h.getLevel(), h.absolutePos(FACE), Blocks.STONE.defaultBlockState(), r);
                    h.assertTrue(after.empty(), "air from the sky sweeps the working clean at the next face: " + after);
                })
                .thenSucceed();
    }

    /** Fresh sampling, then a real held-lamp break; the item keeps its last reading until another cut. */
    @GameTest(template = "room7")
    public static void lampReadsFreshCuts(GameTestHelper h) {
        seal(h);
        ServerLevel level = h.getLevel();
        BlockPos face = h.absolutePos(FACE);
        Rules r = deep(h);
        ServerPlayer miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DeepMiner"));
        miner.setGameMode(GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.OFF_HAND;
        var lamp = new net.minecraft.world.item.ItemStack(DeepMine.DAVY_LAMP.get());
        miner.setItemInHand(hand, lamp);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    GasPockets.get(level).set(level, face, Pocket.EMPTY);
                    Pocket p = MineGas.sample(level, face, Blocks.STONE.defaultBlockState(), r);
                    h.assertTrue(MineAir.lamp(p, r) == MineAir.Flame.STEADY, "first stone cut is steady");
                    for (int i = 1; i < 12; i++) p = MineGas.sample(level, face, Blocks.STONE.defaultBlockState(), r);
                    h.assertTrue(MineAir.lamp(p, r) == MineAir.Flame.LOW, "deep stone cuts reach low: " + p);
                    p = MineGas.sample(level, face, Blocks.COAL_ORE.defaultBlockState(), r);
                    h.assertTrue(MineAir.lamp(p, r) == MineAir.Flame.BLUE, "seam makes blue win over low: " + p);
                    h.assertTrue(DavyLampItem.flame(lamp) == MineAir.Flame.STEADY, "sampling alone does not update a held lamp");
                    h.setBlock(FACE, Blocks.COAL_ORE.defaultBlockState());
                    h.assertTrue(miner.gameMode.destroyBlock(face), "the miner breaks the seam");
                    h.assertTrue(DavyLampItem.flame(lamp) == MineAir.Flame.BLUE, "the actual break updates the held lamp");
                    h.setBlock(new BlockPos(3, 4, 3), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(lightIs(h, FACE.above(), true))
                .thenExecute(() -> {
                    h.assertTrue(DavyLampItem.flame(lamp) == MineAir.Flame.BLUE, "opening the roof leaves the last reading stored");
                    h.setBlock(FACE, Blocks.STONE.defaultBlockState());
                    h.assertTrue(miner.gameMode.destroyBlock(face), "the miner makes a new ventilated cut");
                    h.assertTrue(DavyLampItem.flame(lamp) == MineAir.Flame.STEADY, "the new cut returns the held lamp to steady");
                })
                .thenSucceed();
    }

    @GameTest(template = "room7")
    public static void ventilationClearsGasAboveDepthLine(GameTestHelper h) {
        seal(h);
        Rules deep = deep(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    h.assertTrue(gas(h, deep, 2).methane() > 0, "the seam fills the sealed working");
                    h.setBlock(new BlockPos(3, 4, 3), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(lightIs(h, FACE.above(), true))
                .thenExecute(() -> {
                    Rules shallow = MineAirData.withDepthLine(deep, h.absolutePos(FACE).getY() - 1);
                    Pocket after = MineGas.sample(h.getLevel(), h.absolutePos(FACE), Blocks.STONE.defaultBlockState(), shallow);
                    h.assertTrue(after.empty(), "ventilation clears a seam pocket even above the depth line");
                })
                .thenSucceed();
    }

    @GameTest(template = "room7")
    public static void wideRoofFallsUnpropped(GameTestHelper h) {
        seal(h);
        ServerLevel level = h.getLevel();
        BlockPos face = h.absolutePos(FACE);
        BlockPos roof = CaveIns.roofOver(level, face);
        h.assertTrue(roof != null, "the stone roof is found over the face");
        int span = CaveIns.span(level, face, roof);
        h.assertTrue(span >= MineAirData.INSTANCE.rules().caveSpan(), "the 5-wide room is a wide span: " + span);
        h.assertTrue(CaveIns.collapse(level, face, roof, MineAirData.INSTANCE.rules()) > 0, "an unpropped wide roof falls");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void timberPropHoldsTheRoof(GameTestHelper h) {
        seal(h);
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        h.setBlock(new BlockPos(2, 2, 3), log);
        h.setBlock(new BlockPos(2, 3, 3), log);
        ServerLevel level = h.getLevel();
        BlockPos face = h.absolutePos(FACE);
        BlockPos roof = CaveIns.roofOver(level, face);
        h.assertTrue(roof != null, "the stone roof is found over the face");
        h.assertTrue(CaveIns.collapse(level, face, roof, MineAirData.INSTANCE.rules()) == 0, "a prop under the roof holds it");
        h.assertTrue(h.getBlockState(new BlockPos(3, 4, 3)).is(Blocks.STONE), "the roof over the face still stands");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void onlyUprightColumnsBridgeFloorAndRoof(GameTestHelper h) {
        seal(h);
        ServerLevel level = h.getLevel();
        BlockPos face = h.absolutePos(FACE);
        BlockPos roof = face.above(2);
        BlockPos foot = new BlockPos(2, 2, 3);
        BlockPos top = foot.above();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState sideways = log.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        BlockState air = Blocks.AIR.defaultBlockState();
        int reach = MineAirData.INSTANCE.rules().propReach();

        h.setBlock(top, log);
        h.assertTrue(CaveIns.span(level, face, roof) == 5, "a dangling log cannot narrow the span");
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "a hanging log has no footing");
        h.assertTrue(!CaveIns.completesProp(level, h.absolutePos(top)), "a hanging log earns no discovery");
        h.setBlock(foot, sideways);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "a sideways base is not a floor");
        h.setBlock(foot, log);
        h.setBlock(top, sideways);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "a sideways top cannot brace the roof");
        h.setBlock(top, air);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "a short post misses the roof");

        h.setBlock(foot.below().below(), Blocks.STONE.defaultBlockState());
        h.setBlock(foot.below(), log);
        h.setBlock(top, log);
        h.setBlock(foot, air);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "a middle gap breaks the column");
        h.setBlock(foot, sideways);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "the middle must be upright too");
        h.setBlock(foot, log);
        h.assertTrue(CaveIns.completesProp(level, h.absolutePos(foot)), "filling the gap earns discovery");
        h.assertTrue(CaveIns.propped(level, face, roof, reach, null), "the repaired column holds");
        h.setBlock(foot.below().below(), air);
        h.assertTrue(!CaveIns.propped(level, face, roof, reach, null), "no floor under the bottom log");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void breakingAndReplacingAPropRechecksTheColumn(GameTestHelper h) {
        seal(h);
        ServerLevel level = h.getLevel();
        BlockPos foot = FACE;
        BlockPos face = h.absolutePos(foot);
        BlockPos roof = face.above(2);
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        Rules rules = MineAirData.INSTANCE.rules();
        h.setBlock(foot.above(), fence);
        h.setBlock(foot, fence);
        h.assertTrue(CaveIns.completesProp(level, face), "placing the bottom fence last earns discovery");
        h.assertTrue(roof.equals(CaveIns.roofOver(level, face)), "the upper fence cannot hide the roof");
        h.assertTrue(!CaveIns.propped(level, face, roof, rules.propReach(), face), "mined fence no longer counts");
        h.assertTrue(!CaveIns.propped(level, face.below(), roof, rules.propReach(), face.below()), "mined floor no longer counts");
        h.assertTrue(CaveIns.collapse(level, face, roof, rules) == 0, "the replacement counts at collapse time");
        h.setBlock(foot, Blocks.AIR.defaultBlockState());
        h.assertTrue(CaveIns.collapse(level, face.east(), roof.east(), rules) > 0, "a broken column cannot stop the fall");
        h.succeed();
    }

    /** A torch carried in hand is a naked flame at the face, as one set down is. */
    @GameTest(template = "room7")
    public static void heldTorchIsANakedFlame(GameTestHelper h) {
        seal(h);
        h.startSequence()
                .thenWaitUntil(dark(h))
                .thenExecute(() -> {
                    Rules r = deep(h);
                    Pocket p = gas(h, r, (int) Math.ceil(r.explodeAt() / r.seamMethane()) + 1);
                    ServerLevel level = h.getLevel();
                    // Keep this torch off the shared fake player's hands. It would ignite another test's pocket.
                    ServerPlayer miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DeepMiner"));
                    miner.setGameMode(GameType.SURVIVAL);
                    miner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Blocks.TORCH));
                    BlockPos face = h.absolutePos(FACE);
                    h.assertTrue(MineAir.explodes(p, r) && MineGas.flameAt(level, miner, face) != null, "a held torch is a naked flame");
                })
                .thenSucceed();
    }
}
