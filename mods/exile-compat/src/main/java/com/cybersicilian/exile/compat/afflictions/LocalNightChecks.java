package com.cybersicilian.exile.compat.afflictions;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkyContext;
import java.lang.reflect.Method;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.fml.ModList;

/**
 * The body of {@link LocalNightGameTest}: at a full-moon world clock it finds one column under night and one under
 * day, sets each as the ticked place ({@link SkyContext}, as a player's or mob's tick does) and asks Werewolves'
 * {@code Helper.isNight} and {@code isFullMoon} and Vampirism's {@code Helper.isDay} (its sun damage's test) there.
 * The two answers differ at one world clock, which the world clock alone could not give. Both mods are reached
 * by reflection: neither is on the compile path.
 */
final class LocalNightChecks {
    private static final int SPAN = 10_000, STEP = 500;

    private LocalNightChecks() {}

    static void twoLongitudes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (LocalSky.frame(level) == null) {
            h.succeed();   // a test level off the globe keeps the world clock, which is Werewolves' own rule
            return;
        }
        long was = level.getDayTime();
        try {
            Method night = method("de.teamlapen.werewolves.util.Helper", "isNight", Level.class);
            Method full = method("de.teamlapen.werewolves.util.Helper", "isFullMoon", Level.class);
            Method day = ModList.get().isLoaded("vampirism")
                    ? method("de.teamlapen.vampirism.util.Helper", "isDay", LevelAccessor.class) : null;
            level.setDayTime(Math.floorDiv(was, 192_000L) * 192_000L + 6_000L);   // moon phase 0, the full moon
            h.assertTrue(level.getMoonPhase() == 0, "the clock is on a full-moon day");
            int[] dark = null, lit = null;
            for (int x = -SPAN; x <= SPAN && (dark == null || lit == null); x += STEP) {
                for (int z = -SPAN; z <= SPAN; z += STEP) {
                    double t = LocalSky.timeOfDayAt(level, x, z);
                    if (dark == null && t > 0.3 && t < 0.7) dark = new int[]{x, z};
                    if (lit == null && (t < 0.2 || t > 0.8)) lit = new int[]{x, z};
                }
            }
            h.assertTrue(dark != null && lit != null, "the globe has a night side and a day side at one clock");
            h.assertTrue(ask(night, level, dark), "Werewolves sees night under the night side");
            h.assertTrue(ask(full, level, dark), "and the full moon there: the turn comes");
            h.assertTrue(!ask(night, level, lit), "Werewolves sees day under the day side at the same clock");
            h.assertTrue(!ask(full, level, lit), "and no full-moon turn there");
            if (day != null) {
                h.assertTrue(ask(day, level, lit), "Vampirism's sun burns on the day side");
                h.assertTrue(!ask(day, level, dark), "and not on the night side at the same clock");
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Werewolves' or Vampirism's helper moved: " + e, e);
        } finally {
            level.setDayTime(was);
        }
        h.succeed();
    }

    private static Method method(String owner, String name, Class<?> param) throws ReflectiveOperationException {
        return Class.forName(owner).getMethod(name, param);
    }

    /** The helper's answer with the column set as the ticked place. */
    private static boolean ask(Method m, ServerLevel level, int[] column) throws ReflectiveOperationException {
        SkyContext.push(level, column[0], column[1]);
        try {
            return (Boolean) m.invoke(null, level);
        } finally {
            SkyContext.pop();
        }
    }
}
