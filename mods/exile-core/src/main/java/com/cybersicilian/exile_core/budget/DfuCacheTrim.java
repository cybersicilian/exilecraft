package com.cybersicilian.exile_core.budget;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerUpper;
import com.mojang.datafixers.types.Type;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.util.datafix.DataFixers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Lets DataFixerUpper's rewrite caches go (#1047). Mods ship structure templates saved by older game versions, and each
 * one is upgraded as world generation first places it. DFU builds an optimised rewrite for every (source version,
 * type) pair it meets and keeps it in static maps for the life of the JVM: about half a gigabyte in a singleplayer
 * world of this pack, held long after the templates themselves are cached upgraded. Every few minutes, once the cache
 * passes a size worth having back, this empties it (and the fixer's per-version rule cache); a template met later
 * rebuilds what it needs. Leaving a world empties it too. In-flight rewrites are untouched: they live in DFU's separate
 * pending map and simply re-enter the cache they finish into.
 */
public final class DfuCacheTrim {
    /** Five minutes of server ticks between checks. */
    private static final int CHECK_TICKS = 20 * 60 * 5;
    /** Entries below this are left alone: rebuilding costs more than the few megabytes they hold. */
    private static final int MIN_ENTRIES = 10_000;

    private static Map<?, ?> rewriteCache;
    private static Map<?, ?> rules;
    private static boolean broken;
    private static int ticks;

    private DfuCacheTrim() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (++ticks >= CHECK_TICKS) {
                ticks = 0;
                trim(MIN_ENTRIES);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> trim(0));
    }

    /** Empties the caches when they hold at least {@code min} rewrites; returns how many were dropped. */
    static int trim(int min) {
        if (!bind()) return 0;
        int size = rewriteCache.size();
        if (size == 0 || size < min) return 0;
        rewriteCache.clear();
        if (rules != null) rules.clear();
        ExileCore.LOGGER.info("Exile budget: let {} DataFixerUpper rewrites go (#1047)", size);
        return size;
    }

    private static boolean bind() {
        if (rewriteCache != null) return true;
        if (broken) return false;
        try {
            rewriteCache = (Map<?, ?>) open(Type.class, "REWRITE_CACHE").get(null);
            DataFixer fixer = DataFixers.getDataFixer();
            if (fixer instanceof DataFixerUpper) rules = (Map<?, ?>) open(DataFixerUpper.class, "rules").get(fixer);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;
            ExileCore.LOGGER.warn("Exile budget: DataFixerUpper's caches are out of reach, so they stay ({})", ex.toString());
            return false;
        }
    }

    private static Field open(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
