package com.cybersicilian.exile_core.budget;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerUpper;
import com.mojang.datafixers.types.Type;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.util.datafix.DataFixers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Lets DataFixerUpper's rewrite caches go when memory is short (#1047). Mods ship structure templates saved by older
 * game versions, and each one is upgraded as world generation first places it. DFU builds an optimised rewrite for every
 * (source version, type) pair it meets and keeps it in static maps for the life of the JVM: about half a gigabyte in a
 * singleplayer world of this pack. A measured 8 GB run (30 Nov) held 3.5 million DFU type objects (about 330 MB) in
 * fewer than 10,000 cache entries. Emptying them every minute regardless (the first version) cost more than it saved: a
 * fresh world exploring on 9 Dec refilled 175,000 to 363,000 rewrites between trims, so world generation kept rebuilding
 * the same rewrites while the server fell 2 to 10 seconds behind. So the caches are emptied (the rewrite cache, the
 * fixer's per-version rule cache and the two memo maps DFU's package-private {@code Fold} keeps for recursive types) only
 * when {@link HeapPressure} reads the tenured heap at least {@link #PRESSURE} full, checked every minute and once the
 * server has started, and always on leaving a world, where rebuilding costs no play. A template met later rebuilds what
 * it needs. In-flight rewrites are untouched: they live in DFU's separate pending map and re-enter the cache they
 * finish into.
 */
public final class DfuCacheTrim {
    /** A minute of server ticks between checks. */
    private static final int CHECK_TICKS = 20 * 60;
    /** Entries below this are left alone: rebuilding costs more than the few megabytes they hold. */
    private static final int MIN_ENTRIES = 500;
    /** The tenured heap's live share at which the rewrites are worth rebuilding to get the memory back. */
    private static final double PRESSURE = 0.75;

    /** The caches emptied together; the rewrite cache comes first and its size decides. */
    private static List<Map<?, ?>> caches;
    private static boolean broken;
    private static int ticks;

    private DfuCacheTrim() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (++ticks >= CHECK_TICKS) {
                ticks = 0;
                trimIfShort();
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> trimIfShort());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> trim(0));
    }

    /** Empties the caches when the heap is short and they hold enough to matter; returns how many were dropped. */
    static int trimIfShort() {
        double fill = HeapPressure.tenuredFill();
        if (fill < PRESSURE) return 0;
        int dropped = trim(MIN_ENTRIES);
        if (dropped > 0) ExileCore.LOGGER.info("Exile budget: tenured heap was {}% full", Math.round(fill * 100));
        return dropped;
    }

    /** Empties the caches when they hold at least {@code min} rewrites; returns how many were dropped. */
    static int trim(int min) {
        if (!bind()) return 0;
        int size = caches.get(0).size();
        if (size == 0 || size < min) return 0;
        caches.forEach(Map::clear);
        ExileCore.LOGGER.info("Exile budget: let {} DataFixerUpper rewrites go (#1047)", size);
        return size;
    }

    private static boolean bind() {
        if (caches != null) return true;
        if (broken) return false;
        try {
            List<Map<?, ?>> found = new ArrayList<>();
            found.add(staticMap(Type.class, "REWRITE_CACHE"));
            Class<?> fold = Class.forName("com.mojang.datafixers.functions.Fold", false, Type.class.getClassLoader());
            found.add(staticMap(fold, "HMAP_CACHE"));
            found.add(staticMap(fold, "HMAP_APPLY_CACHE"));
            DataFixer fixer = DataFixers.getDataFixer();
            if (fixer instanceof DataFixerUpper) found.add((Map<?, ?>) open(DataFixerUpper.class, "rules").get(fixer));
            caches = List.copyOf(found);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;
            ExileCore.LOGGER.warn("Exile budget: DataFixerUpper's caches are out of reach, so they stay ({})", ex.toString());
            return false;
        }
    }

    private static Map<?, ?> staticMap(Class<?> owner, String name) throws ReflectiveOperationException {
        return (Map<?, ?>) open(owner, name).get(null);
    }

    private static Field open(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
