package com.cybersicilian.exile_tinkers.upgrade;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Verifies Tinkers heaters read fuel-free Blazing/Starfire heat from a closed Pyrrhium coil ring and lose it when the
 * ring is broken (#3297).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class PyrrhiumFoundryGameTest {
    private static final BlockPos CENTRE = new BlockPos(3, 2, 3);

    private PyrrhiumFoundryGameTest() {}

    @GameTest(template = "empty")
    public static void closedCoilRingHeatsTinkersHeaterWithoutFuel(GameTestHelper h) {
        Block melter = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "seared_melter"));
        Block coil = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "pyrrhium_coil"));
        h.assertTrue(melter != Blocks.AIR, "no Tinkers seared_melter");
        h.assertTrue(coil != Blocks.AIR, "no exile_core:pyrrhium_coil");

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                h.setBlock(CENTRE.offset(dx, 0, dz), coil);
            }
        }
        BlockPos melterPos = CENTRE.above();
        h.setBlock(melterPos, melter);
        BlockEntity be = h.getBlockEntity(melterPos);
        h.assertTrue(be != null, "melter has no block entity");

        PyrrhiumFoundry.invalidate(be);
        h.assertTrue(PyrrhiumFoundry.heat(be).equals(java.util.Optional.of(HeatLevel.STARFIRE)),
                "closed coil ring should heat melter to STARFIRE, got " + PyrrhiumFoundry.heat(be));
        h.assertTrue(PyrrhiumFoundry.temperature(be) >= PyrrhiumFoundry.toTemperature(HeatLevel.BLAZING),
                "closed coil ring temperature should reach Blazing rung (>=1500), got " + PyrrhiumFoundry.temperature(be));

        // Break one coil -> heat drops to empty.
        h.setBlock(CENTRE.east(), Blocks.AIR);
        PyrrhiumFoundry.invalidate(be);
        h.assertTrue(PyrrhiumFoundry.heat(be).isEmpty() && PyrrhiumFoundry.temperature(be) == 0,
                "broken coil ring should give no heat, got " + PyrrhiumFoundry.heat(be));
        h.succeed();
    }
}
