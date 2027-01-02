package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind;
import com.cybersicilian.exile.rules.units.ResonancePower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks one native liquid account across the distributor and coil; no frame creates power. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GridCoilBoundaryGameTest {
    private GridCoilBoundaryGameTest() {}
    private static final BlockPos HUB = new BlockPos(2, 2, 2);

    private static GridEntity place(GameTestHelper h, BlockPos pos, Kind kind, int liquid) {
        h.setBlock(pos, ResonanceWorks.MACHINES.get(kind).get());
        var be = (GridEntity) h.getBlockEntity(pos);
        var tag = new CompoundTag();
        tag.putUUID("Operator", new UUID(3845, 49));
        tag.putInt("Liquid", liquid);
        be.loadAdditional(tag, h.getLevel().registryAccess());
        return be;
    }
    private static CompoundTag saved(GameTestHelper h, GridEntity be) {
        return be.saveWithoutMetadata(h.getLevel().registryAccess());
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @GameTest(template = "empty", batch = "resonance_grid", timeoutTicks = 140)
    public static void sourceDistributorCoilConserveAndBlock(GameTestHelper h) {
        if (!ModList.get().isLoaded(LiquidResonance.MOD)) { h.succeed(); return; }
        var source = place(h, HUB.north(), Kind.SOLAR, 40);
        var distributor = place(h, HUB, Kind.DISTRIBUTOR, 0);
        h.runAfterDelay(15, () -> {
            require(saved(h, source).getInt("Liquid") == 40, "blocked outlet must not pull");
            h.setBlock(HUB.below(), ResonanceCoil.BLOCK.get());
            var coil = (ResonanceCoilBlockEntity) h.getBlockEntity(HUB.below());
            h.runAfterDelay(80, () -> {
                var grid = saved(h, distributor);
                int held = 0;
                for (int i = 0; i < 6; i++) held += grid.getInt("Held" + i);
                int energy = coil.energy();
                require(energy % ResonancePower.FE_PER_MB == 0, "whole conversion");
                require(saved(h, source).getInt("Liquid") + held + coil.resonance()
                        + energy / ResonancePower.FE_PER_MB == 40, "one conserved account");
                require(energy > 0, "native coil converted delivered liquid");
                h.succeed();
            });
        });
    }
}
