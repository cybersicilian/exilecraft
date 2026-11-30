package com.cybersicilian.exile_core.compat.bees;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bees read the room (#751), against the real Complicated Bees (run with {@code -PwithBees}): in a desert, a closed
 * glass room packed with ice is cold to a bee, while the open sand beside it stays the desert's heat. Registered only
 * by {@link BeeRooms#tests} when Complicated Bees is loaded: no {@code @GameTestHolder}, since NeoForge loads every
 * holder class it finds (as {@code Weather2GameTest}). The mod's enum is reached by name, as {@link BeeRooms} does.
 */
@PrefixGameTestTemplate(false)
public final class BeeRoomGameTest {
    private static final BlockPos INSIDE = new BlockPos(0, 2, 0), OUTSIDE = new BlockPos(6, 2, 0);
    private static final MethodHandle AT = fromPosition();

    private BeeRoomGameTest() {}

    /** A bee in an iced glass room in the desert feels the room's cold; one on the open sand outside feels the desert. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_bees", timeoutTicks = 100)
    public static void aBeeInAColdRoomFeelsTheRoom(GameTestHelper h) {
        if (AT == null) { h.fail("Complicated Bees' EnumTemperature.getFromPosition not found"); return; }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 1; y <= 4; y++) {
            boolean shell = Math.abs(x) == 3 || Math.abs(z) == 3 || y == 4;
            boolean ice = !shell && y == 1 && (x != 0 || z != 0);
            if (shell) h.setBlock(new BlockPos(x, y, z), Blocks.GLASS);
            else if (ice) h.setBlock(new BlockPos(x, y, z), Blocks.PACKED_ICE);
        }
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(new BlockPos(-8, -6, -8)), to = h.absolutePos(new BlockPos(12, 10, 8));
        Holder<Biome> before = level.getBiome(h.absolutePos(INSIDE));
        FillBiomeCommand.fill(level, from, to, level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.DESERT));
        try {
            Enum<?> room = at(level, h.absolutePos(INSIDE)), open = at(level, h.absolutePos(OUTSIDE));
            if (room == null || open == null) h.fail("No bee temperature read (room " + room + ", open " + open + ")");
            else if (open.ordinal() <= room.ordinal())
                h.fail("The iced room (" + room + ") is not colder to a bee than the open desert (" + open + ")");
            else h.succeed();
        } finally {
            FillBiomeCommand.fill(level, from, to, before);
        }
    }

    private static Enum<?> at(Level level, BlockPos pos) {
        try {
            return (Enum<?>) AT.invoke(level, pos);
        } catch (Throwable t) {
            return null;
        }
    }

    private static MethodHandle fromPosition() {
        try {
            Class<?> c = Class.forName("com.accbdd.complicated_bees.bees.gene.enums.EnumTemperature", false,
                    BeeRoomGameTest.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(c, "getFromPosition", MethodType.methodType(c, Level.class, BlockPos.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
