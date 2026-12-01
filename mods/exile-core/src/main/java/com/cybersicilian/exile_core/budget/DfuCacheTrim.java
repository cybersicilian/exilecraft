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
 * Lets DataFixerUpper's rewrite caches go (#1047). Mods ship structure templates saved by older game versions, and each
 * one is upgraded as world generation first places it. DFU builds an optimised rewrite for every (source version,
 * type) pair it meets and keeps it in static maps for the life of the JVM: about half a gigabyte in a singleplayer
 * world of this pack, held long after the templates themselves are cached upgraded. A measured 8 GB run (30 Nov) held
 * 3.5 million DFU type objects (about 330 MB) in fewer than 10,000 cache entries, so the size bar is low: every minute,
 * once the caches pass it, this empties them (the rewrite cache, the fixer's per-version rule cache and the two
 * memo maps DFU's package-private {@code Fold} keeps for recursive types); a template met later rebuilds what it needs. The spawn area's
 * generation fills them hardest, so they are emptied once the server has started, and again on leaving a world.
 * In-flight rewrites are untouched: they live in DFU's separate pending map and re-enter the cache they finish into.
 */
public final class DfuCacheTrim {
    /** A minute of server ticks between checks. */
    private static final int CHECK_TICKS = 20 * 60;
    /** Entries below this are left alone: rebuilding costs more than the few megabytes they hold. */
    private static final int MIN_ENTRIES = 500;

    /** The caches emptied together; the rewrite cache comes first and its size decides. */
    private static List<Map<?, ?>> caches;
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
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> trim(0));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> trim(0));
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
