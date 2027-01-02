package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passive observation of the four native controllers; no formation or operation claim. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ElectrodynamicsReadoutGameTest {
    private ElectrodynamicsReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void compressorObservations(GameTestHelper h) throws ReflectiveOperationException {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String path : new String[]{"compressor", "decompressor", "advancedcompressor", "advanceddecompressor"}) {
            var id = ResourceLocation.fromNamespaceAndPath("electrodynamics", path);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(pos, state, 2);
            var owner = world.getBlockEntity(pos);
            h.assertTrue(owner != null, "Missing controller " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            double multiplier = (double) owner.getClass().getMethod("getPressureMultiplier").invoke(owner);
            String expected = String.format(Locale.ROOT, "Pressure multiplier %.3f ×", multiplier);
            for (Direction side : Direction.values()) {
                h.assertTrue(expected.equals(EquipmentInstruments.read(world, pos, side, id, owner)),
                        "Wrong multiplier " + id + " side " + side);
            }
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read mutated " + id);
            // Exercise the adapter directly: the router already rejects this stale state.
            owner.setBlockState(Blocks.STONE.defaultBlockState());
            try {
                h.assertTrue(ElectrodynamicsReadout.read(world, pos, Direction.UP) == null,
                        "Accepted stale controller state " + id);
            } finally {
                owner.setBlockState(state);
            }
            h.assertTrue(EquipmentInstruments.read(world, pos, null, id, owner) == null, "Accepted null side");
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, ResourceLocation.parse("minecraft:air"), owner) == null,
                    "Accepted wrong block ID");
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(pos, state, 2);
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null,
                    "Accepted replaced controller " + id);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
