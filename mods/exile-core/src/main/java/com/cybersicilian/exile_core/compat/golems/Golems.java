package com.cybersicilian.exile_core.compat.golems;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Modular Golems' constructs, as Summoning's perks need them (pinned 3.2.1). By reflection, so Exile Core compiles
 * without it. What is used, read from the 3.2.1 jar:
 * <ul>
 *   <li>{@code AbstractGolemEntity.setMode(int, BlockPos)}: the command mode and the spot it keeps; the mode's number is
 *       {@code GolemModes.<MODE>.getID()} ({@code FOLLOW}, {@code GUARD}, {@code STAND}...).</li>
 *   <li>{@code AbstractGolemEntity.toItem(LivingEntity)}: packs the golem, as it is, into its holder item for that
 *       player and takes it out of the world.</li>
 * </ul>
 * Every call fails soft: a missing method (another version) logs once and answers nothing.
 */
public final class Golems {
    static final String GOLEM = "dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity",
            MODES = "dev.xkmc.modulargolems.content.entity.mode.GolemModes";
    private static boolean warned;

    private Golems() {}

    /** Whether {@code e} is one of Modular Golems' constructs. */
    public static boolean isGolem(Entity e) {
        for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) if (GOLEM.equals(c.getName())) return true;
        return false;
    }

    /** Sets a construct to keep {@code at} in the named mode ("GUARD", "FOLLOW", "STAND"); false if it can't. */
    public static boolean command(Entity golem, String mode, BlockPos at) {
        if (!isGolem(golem)) return false;
        try {
            Class<?> modes = Class.forName(MODES, true, golem.getClass().getClassLoader());
            Object m = modes.getField(mode).get(null);
            int id = (int) m.getClass().getMethod("getID").invoke(m);
            golem.getClass().getMethod("setMode", int.class, BlockPos.class).invoke(golem, id, at);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            warn(ex);
            return false;
        }
    }

    /** The construct packed into its holder for {@code owner} (and gone from the world), or empty if it can't be. */
    public static ItemStack pack(Entity golem, LivingEntity owner) {
        if (!isGolem(golem)) return ItemStack.EMPTY;
        try {
            Method toItem = golem.getClass().getMethod("toItem", LivingEntity.class);
            return toItem.invoke(golem, owner) instanceof ItemStack s ? s : ItemStack.EMPTY;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            warn(ex);
            return ItemStack.EMPTY;
        }
    }

    private static void warn(Exception ex) {
        if (warned) return;
        warned = true;
        ExileCore.LOGGER.warn("Modular Golems' API changed; Summoning's construct perks stay idle", ex);
    }
}
