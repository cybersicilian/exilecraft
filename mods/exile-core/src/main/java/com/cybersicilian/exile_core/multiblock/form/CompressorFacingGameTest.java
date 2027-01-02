package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CompressorFacingGameTest {
    private CompressorFacingGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void compressorOrientation(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3,2,3));
        for (String name : new String[]{"neutron_compressor", "dense_neutron_compressor",
                "denser_neutron_compressor", "densest_neutron_compressor"}) {
            var id = ResourceLocation.fromNamespaceAndPath("avaritia", name);
            var block = BuiltInRegistries.BLOCK.get(id);
            h.assertTrue(!block.defaultBlockState().isAir(), "Missing " + name);
            for (Direction front : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front);
                level.setBlock(pos, state, 2);
                var owner = level.getBlockEntity(pos);
                h.assertTrue(owner != null, "Missing compressor tile " + name);
                var before = owner.saveWithoutMetadata(level.registryAccess());
                for (Direction side : Direction.values()) {
                    String expected = "Compressor front " + front.getName() + " • Viewed face " + side.getName();
                    h.assertTrue(expected.equals(CompressorFacing.read(level, pos, side)), "Wrong orientation " + name);
                }
                h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())), "Read changed " + name);
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.assertTrue(CompressorFacing.read(level, pos, Direction.NORTH) == null, "Reported air");
        h.assertTrue(CompressorFacing.read(level, pos, null) == null, "Accepted missing face");
        h.succeed();
    }
}
