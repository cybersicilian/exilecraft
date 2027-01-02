package rearth.oritech.neoforge.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.Oritech;
import rearth.oritech.block.blocks.laser.LaserMirrorBlock;
import rearth.oritech.block.entity.accelerator.AcceleratorMotorBlockEntity;
import rearth.oritech.block.entity.interaction.LaserArmBlockEntity;
import rearth.oritech.block.entity.laser.LaserMirrorBlockEntity;
import rearth.oritech.block.entity.laser.LaserReceiverBlockEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.util.Geometry;

import static rearth.oritech.block.base.block.MultiblockMachine.ASSEMBLED;

/**
 * The laser grid (pack change 13, #1104): a beam bends off a mirror into a receiver, which keeps 75% and gives it only
 * to wires; a block in the path stops it; an ordinary battery gets nothing; the accelerator's motor takes only a beam;
 * a signal swings a mirror's beam to its second face and back (#1346).
 * Run: {@code ./gradlew :neoforge:runGameTestServer} (through tools/game-slot).
 */
@GameTestHolder(Oritech.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LaserGridGameTest {
    private static final BlockPos LASER = new BlockPos(2, 2, 2);
    private static final int TICKS = 40;
    
    private LaserGridGameTest() {}
    
    /** A laser pointing up, assembled on its machine core as a player would, kept full of energy. */
    private static LaserArmBlockEntity laser(GameTestHelper h) {
        h.setBlock(LASER, BlockContent.LASER_ARM_BLOCK.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        var be = (LaserArmBlockEntity) h.getBlockEntity(LASER);
        for (var core : be.getCorePositions())
            h.setBlock(LASER.offset(Geometry.rotatePosition(core, be.getFacingForMultiblock())), BlockContent.MACHINE_CORE_1);
        if (!be.initMultiblock(h.getBlockState(LASER)) || !h.getBlockState(LASER).getValue(ASSEMBLED))
            h.fail("the laser would not assemble on its core");
        var store = be.getEnergyStorage(null);
        h.onEachTick(() -> store.setAmount(store.getCapacity()));
        store.setAmount(store.getCapacity());
        return be;
    }
    
    /** What the laser is doing, for failure messages. */
    private static String state(GameTestHelper h, LaserArmBlockEntity be) {
        return " [laser " + be.getBlockState() + ", head " + be.laserHead + ", target " + be.getCurrentTarget()
          + ", firing " + be.isFiring() + ", energy " + be.getEnergyStorage(null).getAmount() + "]";
    }
    
    private static void aim(GameTestHelper h, LaserArmBlockEntity be, BlockPos target) {
        if (!be.setTargetFromDesignator(h.absolutePos(target))) h.fail("the laser would not take its target" + state(h, be));
        if (!h.absolutePos(target).equals(be.getCurrentTarget()))
            h.fail("aimed at " + h.absolutePos(target) + " (" + h.getBlockState(target) + ") but the raycast chose another" + state(h, be));
    }
    
    /** A spot straight out from the laser's head along +Z, {@code ahead} blocks on. */
    private static BlockPos ahead(GameTestHelper h, LaserArmBlockEntity be, int ahead) {
        var head = BlockPos.containing(be.laserHead);
        // not h.relativePos: in 1.21.1 it turns the position 180 degrees even for an unrotated test
        return head.offset(0, 0, ahead).subtract(h.absolutePos(BlockPos.ZERO));
    }
    
    /** Tick synchronously so the fixture's automatic refill cannot hide a wrong debit. */
    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void aStockBeamPaysForBothConversions(GameTestHelper h) {
        var emitter = laser(h);
        var target = ahead(h, emitter, 5);
        h.setBlock(target, BlockContent.LASER_RECEIVER);
        var receiver = (LaserReceiverBlockEntity) h.getBlockEntity(target);
        aim(h, emitter, target);
        var wire = emitter.getEnergyStorage(null);
        var beam = receiver.getEnergyStorage(null);
        Runnable pulse = () -> emitter.serverTick(h.getLevel(), emitter.getBlockPos(), emitter.getBlockState(), emitter);

        h.assertValueEqual(emitter.energyRequiredToFire(), 128, "beam output");
        h.assertValueEqual(emitter.wireCost(), 160L, "wire cost");
        h.assertValueEqual(emitter.getDefaultInsertRate(), 1280L, "supply for a 1024-unit beam");
        wire.setAmount(159);
        pulse.run();
        h.assertValueEqual(wire.getAmount(), 159L, "insufficient power stays buffered");
        h.assertValueEqual(receiver.getStored(), 0L, "no underfunded shot");
        wire.setAmount(160);
        pulse.run();
        h.assertValueEqual(wire.getAmount(), 0L, "one full shot paid");
        h.assertValueEqual(receiver.getStored(), 96L, "60% wire return");

        beam.setAmount(beam.getCapacity() - 1);
        h.assertValueEqual(beam.insert(128, true), 2L, "two beam units buy the last wire unit");
        h.assertValueEqual(receiver.getStored(), beam.getCapacity() - 1, "simulation preserves the store");
        wire.setAmount(320);
        pulse.run();
        h.assertValueEqual(receiver.getStored(), beam.getCapacity(), "the last unit fits");
        h.assertValueEqual(wire.getAmount(), 160L, "a partial hit costs one pulse");
        pulse.run();
        h.assertValueEqual(wire.getAmount(), 160L, "a full receiver costs nothing");
        h.succeed();
    }

    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void aFullReceiverReportsOnlyTheArrivalTick(GameTestHelper h) {
        var target = new BlockPos(4, 2, 4);
        h.setBlock(target, BlockContent.LASER_RECEIVER);
        var receiver = (LaserReceiverBlockEntity) h.getBlockEntity(target);
        var beam = receiver.getEnergyStorage(null);
        beam.setAmount(beam.getCapacity());
        var level = h.getLevel();
        var pos = h.absolutePos(target);
        h.runAtTickTime(2, () -> {
            h.assertValueEqual(level.getSignal(pos, Direction.UP), 0, "stored energy stays quiet");
            rearth.oritech.api.laser.BeamOutlet.emit(level, pos.west(), Direction.EAST, 128);
        });
        h.runAtTickTime(3, () -> {
            receiver.serverTick(level, pos, receiver.getBlockState(), receiver);
            h.assertValueEqual(level.getSignal(pos, Direction.UP), 15, "a full receiver still detects a pulse");
        });
        h.runAtTickTime(4, () -> {
            receiver.serverTick(level, pos, receiver.getBlockState(), receiver);
            h.assertValueEqual(level.getSignal(pos, Direction.UP), 0, "the pulse ends");
            h.assertValueEqual(receiver.getStored(), beam.getCapacity(), "the store remains full");
            h.succeed();
        });
    }

    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void aBeamBendsOffAMirrorIntoAReceiver(GameTestHelper h) {
        var probe = laser(h);
        var mirror = ahead(h, probe, 6);
        var receiver = mirror.east(4);
        h.setBlock(mirror, BlockContent.LASER_MIRROR.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(receiver, BlockContent.LASER_RECEIVER);
        aim(h, probe, mirror);
        
        h.runAfterDelay(TICKS, () -> {
            var rec = (LaserReceiverBlockEntity) h.getBlockEntity(receiver);
            var kept = rec.getStored();
            h.assertTrue(kept > 0, "the receiver got nothing through the mirror" + state(h, probe));
            h.assertValueEqual(kept % LaserReceiverBlockEntity.received(128), 0L, "the receiver keeps 75% of each 128 FE shot");
            var m = (LaserMirrorBlockEntity) h.getBlockEntity(mirror);
            h.assertTrue(m.isLit(h.getLevel().getGameTime()), "the mirror is lit");
            h.assertValueEqual(m.beamTo(), h.absolutePos(receiver), "the mirror's beam ends at the receiver");
            var wire = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(receiver), Direction.UP);
            if (wire == null) h.fail("a wire finds no energy face on the receiver");
            h.assertValueEqual(wire.receiveEnergy(1000, false), 0, "FE a wire pushes into the receiver");
            h.assertTrue(wire.extractEnergy(64, false) > 0, "a wire draws energy out");
            h.succeed();
        });
    }
    
    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void aBlockInThePathStopsTheBeam(GameTestHelper h) {
        var probe = laser(h);
        var mirror = ahead(h, probe, 6);
        var receiver = mirror.east(4);
        h.setBlock(mirror, BlockContent.LASER_MIRROR.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(mirror.east(2), Blocks.OBSIDIAN);
        h.setBlock(receiver, BlockContent.LASER_RECEIVER);
        aim(h, probe, mirror);
        
        h.runAfterDelay(TICKS, () -> {
            var rec = (LaserReceiverBlockEntity) h.getBlockEntity(receiver);
            h.assertValueEqual(rec.getStored(), 0L, "energy past the obsidian");
            h.assertValueEqual(((LaserMirrorBlockEntity) h.getBlockEntity(mirror)).beamTo(), h.absolutePos(mirror.east(2)), "the beam ends at the obsidian");
            h.succeed();
        });
    }
    
    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void anOrdinaryBatteryGetsNothing(GameTestHelper h) {
        var probe = laser(h);
        var battery = ahead(h, probe, 5);
        h.setBlock(battery, BlockContent.SMALL_STORAGE_BLOCK);
        aim(h, probe, battery);
        
        h.runAfterDelay(TICKS, () -> {
            var store = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(battery), null);
            h.assertTrue(store == null || store.getEnergyStored() == 0, "a battery outside #oritech:laser_powered took a beam");
            h.succeed();
        });
    }
    
    @GameTest(template = "laser_room", timeoutTicks = 100)
    public static void theAcceleratorMotorTakesOnlyABeam(GameTestHelper h) {
        var probe = laser(h);
        var motor = ahead(h, probe, 5);
        h.setBlock(motor, BlockContent.ACCELERATOR_MOTOR);
        var side = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(motor), Direction.UP);
        h.assertTrue(side == null, "a wire found an energy face on the accelerator motor");
        aim(h, probe, motor);
        
        h.runAfterDelay(TICKS, () -> {
            var be = (AcceleratorMotorBlockEntity) h.getBlockEntity(motor);
            h.assertTrue(be.getEnergyStorage(null).getAmount() > 0, "the motor got nothing from the beam" + state(h, probe));
            h.succeed();
        });
    }
    
    /** The switched mirror (#1346): a redstone block moves the beam from receiver A to receiver B; taking it away moves it back. */
    @GameTest(template = "laser_room", timeoutTicks = 200)
    public static void aSignalSwingsTheMirrorBetweenItsFaces(GameTestHelper h) {
        var probe = laser(h);
        var mirror = ahead(h, probe, 6);
        var a = mirror.east(4);
        var b = mirror.south(4);
        var signal = mirror.above();
        h.setBlock(mirror, BlockContent.LASER_MIRROR.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST)
          .setValue(LaserMirrorBlock.SWITCHED, Direction.SOUTH));
        h.setBlock(a, BlockContent.LASER_RECEIVER);
        h.setBlock(b, BlockContent.LASER_RECEIVER);
        aim(h, probe, mirror);
        var heldA = new long[1];
        
        h.startSequence()
          .thenIdle(TICKS)
          .thenExecute(() -> {
              h.assertValueEqual(beamTo(h, mirror), h.absolutePos(a), "an unpowered mirror's beam ends at A");
              h.assertTrue(stored(h, a) > 0, "A got nothing" + state(h, probe));
              h.assertValueEqual(stored(h, b), 0L, "B's energy before the signal");
              h.setBlock(signal, Blocks.REDSTONE_BLOCK);
          })
          .thenIdle(5)
          .thenExecute(() -> {
              h.assertTrue(h.getBlockState(mirror).getValue(LaserMirrorBlock.POWERED), "the signal never reached the mirror");
              heldA[0] = stored(h, a);
          })
          .thenIdle(TICKS)
          .thenExecute(() -> {
              h.assertValueEqual(beamTo(h, mirror), h.absolutePos(b), "a powered mirror's beam ends at B");
              h.assertTrue(stored(h, b) > 0, "B got nothing" + state(h, probe));
              h.assertValueEqual(stored(h, a), heldA[0], "A's energy while the beam went to B");
              h.setBlock(signal, Blocks.AIR);
          })
          .thenIdle(TICKS)
          .thenExecute(() -> {
              h.assertFalse(h.getBlockState(mirror).getValue(LaserMirrorBlock.POWERED), "the mirror stayed powered");
              h.assertValueEqual(beamTo(h, mirror), h.absolutePos(a), "the beam went back to A");
              h.assertTrue(stored(h, a) > heldA[0], "A got nothing after the signal went");
          })
          .thenSucceed();
    }
    
    private static long stored(GameTestHelper h, BlockPos receiver) {
        return ((LaserReceiverBlockEntity) h.getBlockEntity(receiver)).getStored();
    }
    
    private static BlockPos beamTo(GameTestHelper h, BlockPos mirror) {
        return ((LaserMirrorBlockEntity) h.getBlockEntity(mirror)).beamTo();
    }
}
