package com.cybersicilian.exile_core.client.prep;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * Which mod the server thread is running right now, from a look at its stack a few times a second: the innermost
 * frame that belongs to a mod's jar names it. That's the live answer to "what is it doing" while a world is made,
 * when a mod works for half a minute without a word (MineTorio laying its oil, a structure placing itself).
 */
final class ModAtWork {
    private static final long EVERY_MS = 300;
    private static final Set<String> PLATFORM = Set.of("minecraft", "neoforge");
    private static @Nullable Map<String, String> byModule;
    private static long next;
    private static @Nullable String last;

    private ModAtWork() {
    }

    /** The display name of the mod whose code {@code thread} is in, or null when it's in the game's own. */
    static @Nullable String of(@Nullable Thread thread) {
        long now = Util.getMillis();
        if (thread == null || now < next) {
            return thread == null ? null : last;
        }
        next = now + EVERY_MS;
        Map<String, String> mods = modules();
        String found = null;
        for (StackTraceElement frame : thread.getStackTrace()) {
            String module = frame.getModuleName();
            if (module != null && (found = mods.get(module)) != null) {
                break;
            }
        }
        last = found;
        return found;
    }

    /** Module name to display name, for every mod jar but the game's and the loader's. */
    private static Map<String, String> modules() {
        Map<String, String> m = byModule;
        if (m != null) {
            return m;
        }
        m = new HashMap<>();
        for (IModFileInfo file : ModList.get().getModFiles()) {
            if (file.getMods().isEmpty()) {
                continue;
            }
            IModInfo mod = file.getMods().get(0);
            if (PLATFORM.contains(mod.getModId())) {
                continue;
            }
            try {
                m.put(file.getFile().getSecureJar().name(), mod.getDisplayName());
            } catch (RuntimeException ex) { // a jar without a module name: that mod just isn't named
                // skip
            }
        }
        byModule = m;
        return m;
    }
}
