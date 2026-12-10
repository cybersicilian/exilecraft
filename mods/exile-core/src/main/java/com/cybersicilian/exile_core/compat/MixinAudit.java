package com.cybersicilian.exile_core.compat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Which compat mixin injectors found their target (#1383). Compat mixins use {@code require = 0} so a mod update that
 * moves a method costs a feature, not the boot; the price is a silent miss. {@code CompatMixinPlugin.postApply} hands
 * every applied compat mixin here: each injector handler (an {@code @Inject}, {@code @Redirect}, {@code @Modify*} or
 * MixinExtras method) counts as applied when the transformed target calls it. A mixin with several targets applies a
 * handler if any target calls it. {@link #report()} logs one line at server start, and a warning per handler that no
 * loaded target calls. Only ASM and SLF4J here: this runs while classes are being transformed.
 *
 * <p>The check waits for the finished class (#1413). MixinExtras applies some injectors ({@code @WrapOperation},
 * {@code @ModifyExpressionValue} chained on one call) in its own extension's {@code postApply}, after the config
 * plugin's {@code postApply}, so a check made there missed handlers that did apply. {@link #applied} only queues the
 * mixin against its target node; {@link MixinAuditExtension}, registered after MixinExtras's extensions, hands the
 * finished node to {@link #settled}. Whatever it did not settle (the extension could not be registered, or a
 * MixinExtras extension runs after it) is checked on its own node, by then final, when the audit is read.
 */
public final class MixinAudit {
    private static final Logger LOG = LoggerFactory.getLogger("exile_core/mixin-audit");
    private static final List<String> INJECTORS = List.of(
            "Lorg/spongepowered/asm/mixin/injection/", "Lcom/llamalad7/mixinextras/injector/");
    /** Mixin class name to its handler names, and to the handlers some target calls. */
    private static final Map<String, Set<String>> HANDLERS = new ConcurrentHashMap<>();
    private static final Map<String, Set<String>> APPLIED = new ConcurrentHashMap<>();
    /** Target internal name to the compat mixins applied to it and not yet checked against the finished class. */
    private static final Map<String, List<Pending>> PENDING = new ConcurrentHashMap<>();

    private record Pending(String mixinClass, ClassNode mixin, ClassNode target) {}

    private MixinAudit() {}

    /**
     * One compat mixin was applied to {@code target}; {@code mixin} is the mixin class as written. Queued until the
     * target is finished: late MixinExtras injectors are not in {@code target} yet.
     */
    public static void applied(String mixinClass, ClassNode mixin, ClassNode target) {
        PENDING.computeIfAbsent(target.name, k -> new CopyOnWriteArrayList<>()).add(new Pending(mixinClass, mixin, target));
    }

    /** Every extension has run on {@code target}: checks the mixins queued against it, and lets their nodes go. */
    public static void settled(ClassNode target) {
        List<Pending> queued = PENDING.remove(target.name);
        if (queued == null) return;
        for (Pending p : queued) check(p.mixinClass(), p.mixin(), target);
    }

    /** Checks whatever was not settled, on the node it was queued with (the class is finished once it has loaded). */
    private static void flush() {
        for (String name : List.copyOf(PENDING.keySet())) {
            List<Pending> queued = PENDING.remove(name);
            if (queued != null) for (Pending p : queued) check(p.mixinClass(), p.mixin(), p.target());
        }
    }

    private static void check(String mixinClass, ClassNode mixin, ClassNode target) {
        Set<String> handlers = HANDLERS.computeIfAbsent(mixinClass, k -> ConcurrentHashMap.newKeySet());
        Set<String> found = APPLIED.computeIfAbsent(mixinClass, k -> ConcurrentHashMap.newKeySet());
        for (MethodNode m : mixin.methods) {
            if (!injector(m)) continue;
            handlers.add(m.name);
            if (called(target, m.name)) found.add(m.name);
        }
    }

    /** Handlers of the applied mixin {@code mixinClass} that no target calls; null if it has not been applied. */
    public static Set<String> missed(String mixinClass) {
        flush();
        Set<String> handlers = HANDLERS.get(mixinClass);
        if (handlers == null) return null;
        Set<String> out = new TreeSet<>(handlers);
        out.removeAll(APPLIED.getOrDefault(mixinClass, Set.of()));
        return out;
    }

    /** Every applied mixin with at least one handler that found nothing, to the handlers missed. */
    public static Map<String, Set<String>> misses() {
        flush();
        Map<String, Set<String>> out = new TreeMap<>();
        for (String mixin : HANDLERS.keySet()) {
            Set<String> m = missed(mixin);
            if (m != null && !m.isEmpty()) out.put(mixin, m);
        }
        return out;
    }

    /** Logs the audit so far: compat mixins load with their targets, so a class not loaded yet is not counted. */
    public static void report() {
        Map<String, Set<String>> misses = misses();
        misses.forEach((mixin, handlers) -> LOG.warn("Compat mixin {} injected nothing for {}", mixin, handlers));
        LOG.info("Compat mixin audit: {} mixins applied, {} with an injector that found no target", HANDLERS.size(), misses.size());
    }

    private static boolean injector(MethodNode m) {
        return annotated(m.visibleAnnotations) || annotated(m.invisibleAnnotations);
    }

    private static boolean annotated(List<AnnotationNode> annotations) {
        if (annotations == null) return false;
        for (AnnotationNode a : annotations) {
            for (String p : INJECTORS) if (a.desc.startsWith(p) && !a.desc.contains("/selector/")) return true;
        }
        return false;
    }

    /** Whether some method of {@code target} calls the merged handler (Mixin renames it to {@code prefix$name}). */
    private static boolean called(ClassNode target, String handler) {
        String suffix = "$" + handler;
        for (MethodNode m : target.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(target.name)
                        && (call.name.equals(handler) || call.name.endsWith(suffix))) return true;
            }
        }
        return false;
    }
}
