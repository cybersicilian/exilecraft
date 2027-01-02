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

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DwarfReadingGameTest {
    private DwarfReadingGameTest() {}

    public static final class Full { public int segundosDeVida() { return 42; } public boolean salidaLlena() { return true; } }
    public static final class Empty { public int segundosDeVida() { return 0; } public boolean salidaLlena() { return false; } }
    public static final class Negative { public int segundosDeVida() { return -1; } public boolean salidaLlena() { return false; } }
    public static final class Missing { public int segundosDeVida() { return 1; } }
    public static final class WrongType { public long segundosDeVida() { return 1; } public boolean salidaLlena() { return false; } }

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void dwarfReadOnly(GameTestHelper h) throws ReflectiveOperationException {
        h.assertTrue(DwarfDiagnostics.snapshot(new Full()).equals("; native cell life 42 s; output full"), "full sample");
        h.assertTrue(DwarfDiagnostics.snapshot(new Empty()).equals("; native cell life 0 s; output not full"), "empty sample");
        h.assertTrue(DwarfDiagnostics.snapshot(new Negative()).isEmpty(), "negative life");
        h.assertTrue(DwarfDiagnostics.snapshot(new Missing()).isEmpty(), "missing getter");
        h.assertTrue(DwarfDiagnostics.snapshot(new WrongType()).isEmpty(), "wrong getter type");
        h.assertTrue(DwarfDiagnostics.read(null).isEmpty(), "missing owner");

        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var id = ResourceLocation.parse("celestech:dwarf_reactor");
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(), "missing registered dwarf reactor");
        world.setBlock(pos, state, 2);
        var owner = world.getBlockEntity(pos);
        h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.generador.GeneradorBE"), "wrong native owner");
        var before = owner.saveWithoutMetadata(world.registryAccess());
        var seconds = owner.getClass().getMethod("segundosDeVida").invoke(owner);
        var full = owner.getClass().getMethod("salidaLlena").invoke(owner);
        h.assertTrue(seconds instanceof Integer && (Integer) seconds >= 0 && full instanceof Boolean, "native getters unavailable");
        var suffix = "; native cell life " + seconds + " s; output " + ((Boolean) full ? "full" : "not full");
        h.assertTrue(suffix.equals(DwarfDiagnostics.read(owner)), "native counters");
        var reading = EquipmentInstruments.read(world, pos, Direction.UP, id, owner);
        h.assertTrue(reading != null && reading.startsWith("Energy ") && reading.contains("; state ")
                && reading.contains("; output ") && reading.endsWith(suffix), "combined equipment reading");
        h.assertTrue(reading.equals(NativeRoutes.instrument(world, pos, Direction.UP, id.toString())), "native route reading");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "reading changed native state");
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(pos, state, 2);
        h.assertTrue(DwarfDiagnostics.read(owner).isEmpty(), "accepted stale owner");
        h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null, "accepted stale equipment owner");
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        h.succeed();
    }
}
