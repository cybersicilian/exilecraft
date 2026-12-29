package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** While the player holds the multi-mine key its shape owns the swing, including all secondary breaks. */
public final class UltimineKey {
    private static final Predicate<Player> PRESSED = bind();

    private UltimineKey() {}

    public static boolean held(Player player) {
        return PRESSED.test(player);
    }

    private static Predicate<Player> bind() {
        if (ModList.get() == null || !ModList.get().isLoaded("ftbultimine")) return player -> false;
        try {
            Class<?> mod = Class.forName("dev.ftb.mods.ftbultimine.FTBUltimine");
            Object instance = mod.getMethod("getInstance").invoke(null);
            Method data = mod.getMethod("getOrCreatePlayerData", Player.class);
            Method pressed = data.getReturnType().getMethod("isPressed");
            return player -> {
                try {
                    return Boolean.TRUE.equals(pressed.invoke(data.invoke(instance, player)));
                } catch (ReflectiveOperationException ex) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException | LinkageError ex) {
            ExileCore.LOGGER.warn("Cannot read Ultimine input. Skipping extra pickaxe breaks.", ex);
            return player -> true;
        }
    }
}
