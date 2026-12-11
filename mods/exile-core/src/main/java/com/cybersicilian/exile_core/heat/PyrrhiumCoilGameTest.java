package com.cybersicilian.exile_core.heat;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for Pyrrhium coil rings (#448, #3297): eight coils closed round a forge-height centre block each read
 * {@link HeatLevel#STARFIRE}; breaking one coil drops every remaining coil's heat to empty.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PyrrhiumCoilGameTest {
    private static final BlockPos CENTRE = new BlockPos(3, 2, 3);

    private PyrrhiumCoilGameTest() {}

    @GameTest(template = "empty")
    public static void closedRingReadsStarfireAndBrokenRingReadsEmpty(GameTestHelper h) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                h.setBlock(CENTRE.offset(dx, 0, dz), PyrrhiumCoil.BLOCK.get());
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos abs = h.absolutePos(CENTRE.offset(dx, 0, dz));
                Optional<HeatLevel> got = Heat.at(h.getLevel(), abs);
                if (!got.equals(Optional.of(HeatLevel.STARFIRE))) {
                    h.fail("Coil at offset (" + dx + "," + dz + ") read " + got + " instead of STARFIRE");
                    return;
                }
            }
        }
        // Break one coil: every remaining coil must read empty.
        h.setBlock(CENTRE.east(), Blocks.AIR);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx == 0 && dz == 0) || (dx == 1 && dz == 0)) continue;
                BlockPos abs = h.absolutePos(CENTRE.offset(dx, 0, dz));
                Optional<HeatLevel> got = Heat.at(h.getLevel(), abs);
                if (got.isPresent()) {
                    h.fail("Broken ring coil at offset (" + dx + "," + dz + ") still read " + got);
                    return;
                }
            }
        }
        h.succeed();
    }
}
