package com.cybersicilian.exile.compat.unload;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Finds the cut ids a mod's own code reaches, all in one run (#1297). Pruning ({@link CutIds}) leaves a cut id
 * unregistered, and the only way a mod then fails is {@code DeferredHolder.value()} on it: "Trying to access unbound
 * value". So with {@code -Dexile.unload.audit=true} nothing is refused, and {@code unload.DeferredHolderAuditMixin}
 * (applied only then) reports each would-be-refused id that is read, with the class that read it, to
 * {@code config/exile_compat/unload-reached.txt} as it happens, so a run that crashes keeps what it found.
 * {@code tools/progression/unload.py --keep-reached FILE} adds them to {@code keep} in {@code unload.json}.
 *
 * <p>Limits: it sees only code that runs, so boot a client into a world (creative tabs are filled on joining) and
 * visit what you can; a mod that keeps the object in a field of its own instead of a holder is not seen.
 */
public final class CutAudit {
    /** The JVM switch; also read by {@code CompatPatch.UNLOAD_AUDIT} before this class may load. */
    public static final String PROPERTY = "exile.unload.audit";
    private static final boolean ON = Boolean.getBoolean(PROPERTY);
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private CutAudit() {}

    public static boolean on() {
        return ON;
    }

    /** A {@code DeferredHolder} for {@code key} is being read: record it when pruning would have left it unbound. */
    public static void reached(ResourceKey<?> key) {
        ResourceKey<? extends Registry<?>> registry = ResourceKey.createRegistryKey(key.registry());
        if (!CutIds.isCut(registry, key.location())) return;
        String id = key.location().toString();
        if (!SEEN.add(id)) return;
        String caller = WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
                .filter(c -> !c.startsWith("net.neoforged.") && !c.startsWith("net.minecraft.")
                        && !c.startsWith("com.cybersicilian.exile.compat.") && !c.startsWith("java."))
                .findFirst().orElse("?"));
        LOG.info("Exile Compat audit: cut id {} reached by {}", id, caller);
        write(id + "\t" + caller + "\n");
    }

    private static synchronized void write(String line) {
        Path file = FMLPaths.CONFIGDIR.get().resolve("exile_compat/unload-reached.txt");
        try {
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.warn("Exile Compat audit: could not write {}", file, e);
        }
    }
}
