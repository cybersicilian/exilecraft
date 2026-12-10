package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.source.AbstractSourceMachine;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

/** Ritual of Cleansing bodies of {@code CleansingRitualGameTest} (#2989); only loaded when Ars Nouveau is. */
public final class CleansingChecks {
    private CleansingChecks() {}

    private static final BlockPos JAR = new BlockPos(1, 1, 1);
    private static final BlockPos BRAZIER = new BlockPos(3, 1, 3);
    private static final int FILLED = 1000;
    private static final double SMOKE = 200;

    /** Polluted air beside a filled jar: each pulse burns jar Resonance and the chunk's air falls by 0.5 per R. */
    public static void aPulseBurnsJarResonanceToClearTheAir(GameTestHelper h) {
        if (RitualRegistry.getRitual(CleansingRitual.ID) == null) throw new GameTestAssertException("the cleansing ritual is not registered");
        h.setBlock(JAR, BlockRegistry.SOURCE_JAR.get());
        if (!(h.getBlockEntity(JAR) instanceof AbstractSourceMachine jar)) throw new GameTestAssertException("no Source jar at the test spot");
        jar.setSource(FILLED);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BRAZIER);
        PollutionAccess air = ExileServices.pollution();
        air.addAir(level, at, SMOKE);
        h.runAfterDelay(2, () -> {
            try {
                double before = air.airAt(level, at);
                int burned = CleansingRitual.pulse(level, at);
                double after = air.airAt(level, at);
                h.assertTrue(burned == CleansingRitual.BURN, "a pulse over heavy air burns " + CleansingRitual.BURN + " R, not " + burned);
                h.assertTrue(jar.getSource() == FILLED - burned, "the jar paid for it: " + jar.getSource() + " left of " + FILLED);
                h.assertTrue(Math.abs(before - after - burned * CleansingRitual.AIR_PER_R) < 1e-6,
                        "the chunk's air fell by " + burned * CleansingRitual.AIR_PER_R + ": " + before + " -> " + after);
                jar.setSource(0);
                h.assertTrue(CleansingRitual.pulse(level, at) == 0, "dry jars burn nothing");
                h.assertTrue(air.airAt(level, at) == after, "and clear nothing");
            } finally {
                air.addAir(level, at, -1e9);
            }
            h.assertTrue(CleansingRitual.pulse(level, at) == 0, "clean air needs no pulse");
            h.succeed();
        });
    }
}
