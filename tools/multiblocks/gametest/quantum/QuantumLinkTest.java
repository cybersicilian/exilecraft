package com.cybersicilian.exile_core.power.quantum;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.block.entity.interaction.LaserArmBlockEntity;
import rearth.oritech.block.entity.laser.LaserReceiverBlockEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.util.Geometry;

@GameTestHolder("exile_quantum")
@PrefixGameTestTemplate(false)
public final class QuantumLinkTest {
    private static final String ADDRESS = "far-side";
    // Keep both Nether controllers in the same ticking chunk, above the roof.
    private static final BlockPos REMOTE = new BlockPos(65540, 150, 8);

    private static IlluminatorEntity build(GameTestHelper h, ServerLevel level, BlockPos pos, boolean output) {
        var pattern = MultiblockTable.INSTANCE.get(IlluminatorEntity.ID).orElseThrow().pattern();
        for (var cell : pattern.cells(0)) {
            var key = pattern.keys().get(cell.key()).getFirst().value();
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
            level.setBlockAndUpdate(pos.offset(cell.dx(), cell.dy(), cell.dz()), block.defaultBlockState());
        }
        level.setBlockAndUpdate(pos, QuantumIlluminator.BLOCK.get().defaultBlockState());
        var end = (IlluminatorEntity) level.getBlockEntity(pos);
        end.serverTick();
        h.assertTrue(end.online(), "failed to form " + level.dimension() + " at " + pos);
        end.configure(ADDRESS, output);
        return end;
    }

    private static void load(ServerLevel level, BlockPos center) {
        int x = center.getX() >> 4;
        int z = center.getZ() >> 4;
        level.setChunkForced(x, z, true);
        level.getChunk(x, z);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) level.getChunk(x + dx, z + dz);
    }

    private static LaserReceiverBlockEntity receiver(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, BlockContent.LASER_RECEIVER.defaultBlockState());
        return (LaserReceiverBlockEntity) level.getBlockEntity(pos);
    }

    private static void pulse(GameTestHelper h, ServerLevel level, BlockPos target) {
        var pos = target.south(5);
        for (BlockPos point : BlockPos.betweenClosed(target.south().below(), pos.above(2)))
            level.setBlockAndUpdate(point, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, BlockContent.LASER_ARM_BLOCK.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var arm = (LaserArmBlockEntity) level.getBlockEntity(pos);
        for (var core : arm.getCorePositions())
            level.setBlockAndUpdate(pos.offset(Geometry.rotatePosition(core, arm.getFacingForMultiblock())),
                    BlockContent.MACHINE_CORE_1.defaultBlockState());
        h.assertTrue(arm.initMultiblock(arm.getBlockState()), "laser assembly failed");
        h.assertTrue(arm.setTargetFromDesignator(target) && target.equals(arm.getCurrentTarget()),
                "laser missed the insertion: " + arm.getCurrentTarget());
        var store = arm.getEnergyStorage(null);
        store.setAmount(160);
        arm.serverTick(level, pos, arm.getBlockState(), arm);
        h.assertTrue(store.getAmount() == 0, "emitter did not pay exactly 160 FE");
        h.assertTrue(arm.energyRequiredToFire() == 128, "wrong pulse");
        var prism = (IlluminatorEntity) level.getBlockEntity(target);
        ExileCore.LOGGER.info("QUANTUM pulse {} target {} at {} reading {} online {}",
                level.dimension(), target, level.getGameTime(), prism.reading().getString(), prism.online());
    }

    @GameTest(template = "empty", batch = "quantum_link", timeoutTicks = 600)
    public static void twoBeamsAcrossThreeDimensions(GameTestHelper h) {
        var overworld = h.getLevel();
        var nether = overworld.getServer().getLevel(Level.NETHER);
        var end = overworld.getServer().getLevel(Level.END);
        h.assertTrue(QuantumGrid.available(), "private fork not loaded");
        var corner = h.absolutePos(new BlockPos(136, 2, 136));
        var origin = new BlockPos((corner.getX() & ~15) + 8, 150, (corner.getZ() & ~15) + 8);
        load(overworld, origin);
        load(nether, REMOTE);
        load(end, REMOTE);
        // A loaded chunk can still be waiting for its first entity tick.
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(overworld.isPositionEntityTicking(origin) && nether.isPositionEntityTicking(REMOTE) && nether.isPositionEntityTicking(REMOTE.east(8))
                    && end.isPositionEntityTicking(REMOTE), "waiting for all three chunks to tick");
        }).thenExecute(() -> {
            var a = build(h, overworld, origin, false);
            var b = build(h, nether, REMOTE, false);
            var c = build(h, nether, REMOTE.east(8), true);
            var d = build(h, end, REMOTE, true);
            var left = receiver(nether, c.getBlockPos().south(2));
            var right = receiver(end, d.getBlockPos().south(2));
            nether.setBlockAndUpdate(c.getBlockPos().south(), Blocks.AIR.defaultBlockState());
            end.setBlockAndUpdate(d.getBlockPos().south(), Blocks.AIR.defaultBlockState());
            h.assertTrue(QuantumGrid.of(overworld).peers(a) == 2, "missing remote outputs");
            h.assertTrue(QuantumGrid.of(overworld).peers(d) == 2, "missing input");
            h.runAfterDelay(10, () -> {
                for (var prism : java.util.List.of(a, b, c, d)) {
                    var level = (ServerLevel) prism.getLevel();
                    ExileCore.LOGGER.info("QUANTUM pre {} at {} online={} formed={} removed={} loaded={} same={} ticking={}",
                        level.dimension(), prism.getBlockPos(), prism.online(), prism.isFormed(), prism.isRemoved(),
                        MultiblockService.loaded(level, prism.getBlockPos(), prism.definition().orElseThrow()),
                        level.getBlockEntity(prism.getBlockPos()) == prism, level.isPositionEntityTicking(prism.getBlockPos()));
                }
                h.assertTrue(a.online() && b.online() && c.online() && d.online(), "not all online before firing");
                pulse(h, overworld, a.getBlockPos());
                pulse(h, nether, b.getBlockPos());
                h.runAfterDelay(2, () -> {
                    ExileCore.LOGGER.info("QUANTUM #3876 wire 2x160, light 2x128, Nether {} End {}", left.getStored(), right.getStored());
                    h.assertTrue(left.getStored() == 96 && right.getStored() == 96, "unbalanced or duplicated light");
                    d.configure("other", true);
                    h.assertTrue(a.receive(128) == 128, "remaining outlet lost");
                    h.runAfterDelay(2, () -> {
                        h.assertTrue(left.getStored() == 192 && right.getStored() == 96, "address isolation failed");
                        nether.setBlockAndUpdate(c.getBlockPos().above(2), Blocks.AIR.defaultBlockState());
                        c.recheck();
                        h.assertTrue(a.receive(128) == 0, "broken outlet drew power");
                        d.configure(ADDRESS, true);
                        end.setBlockAndUpdate(d.getBlockPos().south(), Blocks.STONE.defaultBlockState());
                        h.assertTrue(a.receive(128) == 128, "blocked outlet rejected a pulse");
                        h.runAfterDelay(2, () -> {
                            h.assertTrue(right.getStored() == 96, "beam passed through stone");
                            ExileCore.LOGGER.info("QUANTUM #3876 reroute 192/96, broken outlet rejected, stone stopped light");
                            h.succeed();
                        });
                    });
                });
                });
        });
    }
}
