package com.cybersicilian.exile_core.compat;

import java.util.List;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

/**
 * Hands {@link MixinAudit} each target class once every Mixin extension has run on it (#1413). MixinExtras applies its
 * late injectors in its own extension's {@code postApply}; registered after it, this one sees the finished class. It
 * settles nothing when a MixinExtras extension would run after it (MixinExtras registered later), and nothing at all if
 * it could not be registered: the audit then checks the queued nodes when it is read. Registered from
 * {@code CompatMixinPlugin.onLoad}, through the public {@link Extensions} API only.
 */
public final class MixinAuditExtension implements IExtension {
    private static final MixinAuditExtension INSTANCE = new MixinAuditExtension();
    private static volatile Extensions registry;

    private MixinAuditExtension() {}

    /** Adds the extension to the active transformer; false (and the audit falls back) where that is not possible. */
    public static boolean install() {
        if (registry != null) return true;
        try {
            Object active = MixinEnvironment.getDefaultEnvironment().getActiveTransformer();
            if (!(active instanceof IMixinTransformer transformer)) return false;
            if (!(transformer.getExtensions() instanceof Extensions extensions)) return false;
            extensions.add(INSTANCE);
            extensions.select(MixinEnvironment.getCurrentEnvironment());   // rebuild the active list with this last
            registry = extensions;
            return true;
        } catch (Throwable e) {   // LinkageError where the transformer package is not exported to mods: report-time check
            return false;
        }
    }

    @Override public boolean checkActive(MixinEnvironment environment) { return true; }
    @Override public void preApply(ITargetClassContext context) {}
    @Override public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {}

    @Override
    public void postApply(ITargetClassContext context) {
        try {
            if (mixinExtrasAfter()) return;   // its late injectors are still to come: leave this class to report time
            MixinAudit.settled(context.getClassNode());
        } catch (RuntimeException e) {
            // the audit only reports; it never stops a class from loading
        }
    }

    /** Whether an active MixinExtras extension runs after this one, so the class is not finished here. */
    private static boolean mixinExtrasAfter() {
        Extensions extensions = registry;
        if (extensions == null) return true;
        List<IExtension> active = extensions.getActiveExtensions();
        boolean after = false;
        for (IExtension e : active) {
            if (e == INSTANCE) after = true;
            else if (after && e.getClass().getName().contains("mixinextras")) return true;
        }
        return !after;
    }
}
