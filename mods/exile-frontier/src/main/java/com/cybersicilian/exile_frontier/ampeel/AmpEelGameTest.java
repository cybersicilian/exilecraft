package com.cybersicilian.exile_frontier.ampeel;

import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest for {@link AmpEelEntity} (#3377): an electric pulse drains an exposed battery/coil and spares a
 * bronze-cased one.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmpEelGameTest {
    private static final ResourceLocation BRONZE_CORE = ResourceLocation.fromNamespaceAndPath("exile_core", "bronze_machine_core");

    private AmpEelGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pulseDrainsUncasedBatteryAndSparesBronzeCasedOne(GameTestHelper helper) {
        EnergyStorage openBattery = new EnergyStorage(2000, 2000, 2000, 2000);
        EnergyStorage bronzeBattery = new EnergyStorage(2000, 2000, 2000, 2000);
        int takenOpen = AmpEelEntity.drainStorage(openBattery, false);
        int takenBronze = AmpEelEntity.drainStorage(bronzeBattery, true);
        helper.assertTrue(takenOpen == AmpEelEntity.DRAIN_PER_PULSE && openBattery.getEnergyStored() == 2000 - AmpEelEntity.DRAIN_PER_PULSE,
                "exposed battery must lose DRAIN_PER_PULSE FE");
        helper.assertTrue(takenBronze == 0 && bronzeBattery.getEnergyStored() == 2000,
                "bronze-cased battery must spare all FE");

        ServerLevel level = helper.getLevel();
        BlockPos openPos = new BlockPos(1, 2, 1);
        BlockPos casedPos = new BlockPos(5, 2, 1);
        BlockPos casingPos = casedPos.east();
        Block bronzeCore = BuiltInRegistries.BLOCK.getOptional(BRONZE_CORE).orElse(Blocks.STONE);

        helper.setBlock(openPos, ResonanceCoil.BLOCK.get());
        helper.setBlock(casedPos, ResonanceCoil.BLOCK.get());
        helper.setBlock(casingPos, bronzeCore);

        seedEnergy(level, helper.absolutePos(openPos), 2000);
        seedEnergy(level, helper.absolutePos(casedPos), 2000);

        AmpEelEntity eel = helper.spawnWithNoFreeWill(AmpEels.AMP_EEL.get(), new BlockPos(3, 2, 1));
        try {
            int drained = eel.pulse(level);
            helper.assertTrue(drained == AmpEelEntity.DRAIN_PER_PULSE,
                    "pulse must drain exactly the exposed Resonance Coil: drained " + drained);
            if (level.getBlockEntity(helper.absolutePos(openPos)) instanceof ResonanceCoilBlockEntity openCoil) {
                helper.assertTrue(openCoil.energy() == 2000 - AmpEelEntity.DRAIN_PER_PULSE,
                        "exposed Resonance Coil energy after pulse: " + openCoil.energy());
            } else {
                helper.fail("missing open ResonanceCoilBlockEntity");
                return;
            }
            if (level.getBlockEntity(helper.absolutePos(casedPos)) instanceof ResonanceCoilBlockEntity casedCoil) {
                helper.assertTrue(casedCoil.energy() == 2000,
                        "bronze-cased Resonance Coil must keep full FE, got " + casedCoil.energy());
            } else {
                helper.fail("missing cased ResonanceCoilBlockEntity");
                return;
            }
            helper.succeed();
        } finally {
            eel.discard();
        }
    }

    private static void seedEnergy(ServerLevel level, BlockPos pos, int fe) {
        if (level.getBlockEntity(pos) instanceof ResonanceCoilBlockEntity coil) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("energy", fe);
            coil.loadWithComponents(tag, level.registryAccess());
        }
    }
}
