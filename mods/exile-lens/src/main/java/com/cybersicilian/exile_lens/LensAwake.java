package com.cybersicilian.exile_lens;

import java.nio.ByteBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.system.macosx.ObjCRuntime;

/**
 * Keeps macOS from napping a test client that is not the frontmost app. A tour's window is usually behind the tester's
 * own windows, and App Nap then throttles it: the 1 Dec perf tours sat at a flat ~14.9 fps at any profile whenever the
 * window was unfocused, Dynamic FPS off or not (#1333). This holds one {@code NSProcessInfo} activity, user-initiated
 * and latency-critical (what a game or audio app holds while it runs), for the rest of the process. It takes no focus:
 * the tester's typing never lands in the game. LensPerf's unfocused_pct column still flags rows to check.
 */
final class LensAwake {
    /** NSActivityUserInitiated | NSActivityLatencyCritical (NSProcessInfo.h). */
    private static final long OPTIONS = 0x00FFFFFFL | 0xFF00000000L;
    private static boolean held;

    private LensAwake() {}

    static void hold() {
        if (held || Platform.get() != Platform.MACOSX) return;
        held = true;
        try {
            long send = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend");
            long info = JNI.invokePPP(ObjCRuntime.objc_getClass("NSProcessInfo"), ObjCRuntime.sel_getUid("processInfo"), send);
            ByteBuffer text = MemoryUtil.memUTF8("Exile Lens perf tour");
            long reason = JNI.invokePPPP(ObjCRuntime.objc_getClass("NSString"), ObjCRuntime.sel_getUid("stringWithUTF8String:"),
                    MemoryUtil.memAddress(text), send);
            MemoryUtil.memFree(text);
            // The token comes back autoreleased: retain it so the activity lasts as long as the process.
            long token = JNI.invokePPJPP(info, ObjCRuntime.sel_getUid("beginActivityWithOptions:reason:"), OPTIONS, reason, send);
            JNI.invokePPP(token, ObjCRuntime.sel_getUid("retain"), send);
            ExileLens.LOGGER.info("Exile Lens: holding a macOS activity so App Nap does not throttle the tour");
        } catch (RuntimeException | UnsatisfiedLinkError e) {
            ExileLens.LOGGER.warn("Exile Lens: could not hold a macOS activity; unfocused frames may be throttled", e);
        }
    }
}
