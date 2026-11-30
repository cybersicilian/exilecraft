package com.cybersicilian.exile_core.compat.bees;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;

/**
 * Bees read the room (#751, #436 step 4): a hive or apiary in a closed room judges its bees' temperature and
 * humidity tolerance by the room's climate ({@link RoomClimates#inRoom}), so a heated, glazed bee house keeps warm
 * bees in the snow. Outside a room, and in the Nether (which Complicated Bees reads by its own tag), the mod's biome
 * reading stands. Complicated Bees' climate enums are reached by name ({@code getFromValue(float)} on vanilla's scale,
 * {@link RoomClimate#biomeTemperatureOf}), so Core has no compile dependency; the mixins are
 * {@code BeeRoomTemperatureMixin} and {@code BeeRoomHumidityMixin}.
 */
public final class BeeRooms {
    private static final String ENUMS = "com.accbdd.complicated_bees.bees.gene.enums.";
    private static final MethodHandle TEMPERATURE = fromValue("EnumTemperature");
    private static final MethodHandle HUMIDITY = fromValue("EnumHumidity");
    private static final MethodHandle TEMPERATURE_AT = atPosition("EnumTemperature");
    private static final MethodHandle HUMIDITY_AT = atPosition("EnumHumidity");

    private BeeRooms() {}

    /** Registers {@link BeeRoomGameTest} and {@link WildBeesGameTest}; called by ExileCompat only when Complicated Bees is loaded. */
    public static void tests(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(BeeRoomGameTest.class);
            e.register(WildBeesGameTest.class);
        });
    }

    /** The bee temperature of the room at {@code pos}, or null to keep the mod's own. */
    public static Object temperature(Level level, BlockPos pos) {
        RoomClimate.Reading r = reading(level, pos);
        return r == null ? null : call(TEMPERATURE, RoomClimate.biomeTemperatureOf(r.tempC()));
    }

    /** The bee humidity of the room at {@code pos} (vanilla downfall's 0 to 1 scale), or null to keep the mod's own. */
    public static Object humidity(Level level, BlockPos pos) {
        RoomClimate.Reading r = reading(level, pos);
        return r == null ? null : call(HUMIDITY, (float) r.humidity());
    }

    /**
     * What a bee at {@code pos} feels, as Complicated Bees' own lang keys ({@code gene.complicated_bees.temperature.*},
     * {@code .humidity.*}): its position reading, so a room's through the mixins. Null without the mod. Server only;
     * the Ledger's climate readout shows it in place of the mod's meter (#807).
     */
    public static String[] bandKeys(Level level, BlockPos pos) {
        if (TEMPERATURE_AT == null || HUMIDITY_AT == null) return null;
        try {
            Object t = TEMPERATURE_AT.invoke(level, pos), h = HUMIDITY_AT.invoke(level, pos);
            return new String[] {"gene.complicated_bees.temperature." + t, "gene.complicated_bees.humidity." + h};
        } catch (Throwable e) {
            return null;
        }
    }

    private static RoomClimate.Reading reading(Level level, BlockPos pos) {
        if (level == null || level.isClientSide() || level.getBiome(pos).is(BiomeTags.IS_NETHER)) return null;
        return RoomClimates.inRoom(level, pos);
    }

    private static Object call(MethodHandle h, float value) {
        if (h == null) return null;
        try {
            return h.invoke(value);
        } catch (Throwable t) {
            return null;
        }
    }

    private static MethodHandle atPosition(String type) {
        return com.cybersicilian.exile_core.compat.ByName.method(ENUMS + type, "getFromPosition", true, ENUMS + type, Level.class, BlockPos.class);
    }

    private static MethodHandle fromValue(String type) {
        try {
            Class<?> c = Class.forName(ENUMS + type, false, BeeRooms.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(c, "getFromValue", MethodType.methodType(c, float.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.debug("Complicated Bees' {} not found; bees keep the biome's climate", type);
            return null;
        }
    }
}
