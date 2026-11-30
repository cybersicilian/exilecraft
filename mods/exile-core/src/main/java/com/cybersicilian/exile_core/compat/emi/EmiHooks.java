package com.cybersicilian.exile_core.compat.emi;

/** Calls into EMI from code that runs whether or not EMI is installed (only called after a ModList check). */
public final class EmiHooks {
    private EmiHooks() {}

    /** Re-reads every plugin, after a remote client receives the server's tables. */
    public static void reload() {
        dev.emi.emi.runtime.EmiReloadManager.reload();
    }
}
