package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real registered owners, stale-owner rejection and passive reads; no native cycle is started. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DieselServiceReadoutGameTest {
    private DieselServiceReadoutGameTest() {}

    @GameTest(template = "empty", batch = "diesel_service_readout")
    public static void nativeOwners(GameTestHelper h) {
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        for (String path : new String[]{"bulk_fermenter", "large_diesel_engine"}) {
            var id = ResourceLocation.fromNamespaceAndPath("createdieselgenerators", path);
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            world.setBlock(at, block.defaultBlockState(), 2);
            var owner = world.getBlockEntity(at);
            h.assertTrue(owner != null, "Missing native owner: " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            h.assertTrue(DieselServiceReadout.read(id, owner) != null, "Wrong native owner: " + id);
            h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP, id, owner) != null,
                    "Missing service guidance: " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(at, block.defaultBlockState(), 2);
            h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP, id, owner) == null,
                    "Accepted replaced owner: " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
