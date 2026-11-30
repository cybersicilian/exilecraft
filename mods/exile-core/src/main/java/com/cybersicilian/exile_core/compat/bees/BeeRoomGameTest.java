package com.cybersicilian.exile_core.compat.bees;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ByName;
import com.cybersicilian.exile_core.gametest.Arena;
import java.lang.invoke.MethodHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bees read the room (#751), against the real Complicated Bees (run with {@code -PwithBees}): in a desert, a closed
 * glass room packed with ice is cold to a bee, while the open sand beside it stays the desert's heat. Registered only
 * by {@link BeeRooms#tests} when Complicated Bees is loaded: no {@code @GameTestHolder}, since NeoForge loads every
 * holder class it finds (as {@code Weather2GameTest}). The mod's classes are reached by name, as {@link BeeRooms} does.
 */
@PrefixGameTestTemplate(false)
public final class BeeRoomGameTest {
    private static final BlockPos INSIDE = new BlockPos(0, 2, 0), OUTSIDE = new BlockPos(6, 2, 0);
    private static final String CB = "com.accbdd.complicated_bees.";
    private static final MethodHandle AT = ByName.method(CB + "bees.gene.enums.EnumTemperature", "getFromPosition", true,
            CB + "bees.gene.enums.EnumTemperature", Level.class, BlockPos.class);
    private static final MethodHandle LOGIC = ByName.method(CB + "block.entity.BaseBeeHousing", "getLogic", false,
            CB + "bees.BeeLogic");
    private static final MethodHandle SET_LEVEL = ByName.method(CB + "bees.BeeLogic", "setLevel", false, void.class, Level.class);
    private static final MethodHandle LOGIC_TEMPERATURE = ByName.method(CB + "bees.BeeLogic", "getTemperature", false,
            CB + "bees.gene.enums.EnumTemperature");

    private BeeRoomGameTest() {}

    /** A bee in an iced glass room in the desert feels the room's cold; one on the open sand outside feels the desert. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_bees", timeoutTicks = 100)
    public static void aBeeInAColdRoomFeelsTheRoom(GameTestHelper h) {
        if (AT == null) { h.fail("Complicated Bees' EnumTemperature.getFromPosition not found"); return; }
        Arena.icedGlassRoom(h);
        Arena.inBiome(h, Biomes.DESERT, 12, () -> {
            Enum<?> room = at(h.getLevel(), h.absolutePos(INSIDE)), open = at(h.getLevel(), h.absolutePos(OUTSIDE));
            if (room == null || open == null) h.fail("No bee temperature read (room " + room + ", open " + open + ")");
            else if (open.ordinal() <= room.ordinal())
                h.fail("The iced room (" + room + ") is not colder to a bee than the open desert (" + open + ")");
            else h.succeed();
        });
    }

    /**
     * The apiary screen shows the room (#826): its climate comes from the server's {@code BeeLogic.getTemperature()},
     * synced to the screen through the housing's container data, so the room's reading reaches it with no client look.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_bees", timeoutTicks = 100)
    public static void anApiaryInAColdRoomShowsTheRoom(GameTestHelper h) {
        if (AT == null || LOGIC == null || SET_LEVEL == null || LOGIC_TEMPERATURE == null) {
            h.fail("Complicated Bees' housing logic not found");
            return;
        }
        Block apiary = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("complicated_bees", "apiary"));
        Arena.icedGlassRoom(h);
        h.setBlock(INSIDE, apiary);
        Arena.inBiome(h, Biomes.DESERT, 12, () -> {
            BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(INSIDE));
            Enum<?> shown, room = at(h.getLevel(), h.absolutePos(INSIDE)), open = at(h.getLevel(), h.absolutePos(OUTSIDE));
            try {
                Object logic = LOGIC.invoke(be);
                SET_LEVEL.invoke(logic, h.getLevel());
                shown = (Enum<?>) LOGIC_TEMPERATURE.invoke(logic);
            } catch (Throwable t) {
                h.fail("The apiary's logic could not be read: " + t);
                return;
            }
            if (shown == null || room == null || open == null) h.fail("No reading (apiary " + shown + ", room " + room + ")");
            else if (shown != room || open.ordinal() <= shown.ordinal())
                h.fail("The apiary reads " + shown + "; the room is " + room + " and the open desert " + open);
            else h.succeed();
        });
    }

    private static Enum<?> at(Level level, BlockPos pos) {
        try {
            return (Enum<?>) AT.invoke(level, pos);
        } catch (Throwable t) {
            return null;
        }
    }

}
