package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SafetyInstrumentGameTest {
    private SafetyInstrumentGameTest() {}
    public static final class LaunchSample {
        public int partesGuardadas() { return 3; }
        public int unidadesEnDescarga() { return 17; }
    }
    public static final class DwarfSample {
        public int segundosDeVida() { return 42; }
        public boolean salidaLlena() { return true; }
    }
    public static final class BadSample {
        public int partesGuardadas() { return -1; }
        public int unidadesEnDescarga() { return 0; }
    }
    @GameTest(template="empty", batch="equipment_readout")
    public static void passiveSnapshots(GameTestHelper h) {
        h.assertTrue(LaunchDiagnostics.snapshot(new LaunchSample()).equals("; stored rocket parts 3; unloading hold 17 items"), "launch quantities");
        h.assertTrue(DwarfDiagnostics.snapshot(new DwarfSample()).equals("; native cell life 42 s; output full"), "reactor quantities");
        h.assertTrue(LaunchDiagnostics.snapshot(new BadSample()).isEmpty(), "negative quantity");
        h.assertTrue(DwarfDiagnostics.snapshot(new Object()).isEmpty(), "missing accessors");
        h.assertTrue(LaunchDiagnostics.read(null).isEmpty() && DwarfDiagnostics.read(null).isEmpty(), "missing owner");
        h.succeed();
    }
}
