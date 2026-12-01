package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import java.nio.ByteBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.system.macosx.ObjCRuntime;

/** Keeps macOS App Nap from throttling the test client when it is not frontmost (Exile Lens's LensAwake, #1333). */
final class MacAwake {
    /** NSActivityUserInitiated | NSActivityLatencyCritical (NSProcessInfo.h). */
    private static final long OPTIONS = 0x00FFFFFFL | 0xFF00000000L;
    private static boolean held;

    private MacAwake() {}

    static void hold() {
        if (held || Platform.get() != Platform.MACOSX) return;
        held = true;
        try {
            long send = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend");
            long info = JNI.invokePPP(ObjCRuntime.objc_getClass("NSProcessInfo"), ObjCRuntime.sel_getUid("processInfo"), send);
            ByteBuffer text = MemoryUtil.memUTF8("Exile Portals spike");
            long reason = JNI.invokePPPP(ObjCRuntime.objc_getClass("NSString"), ObjCRuntime.sel_getUid("stringWithUTF8String:"),
                    MemoryUtil.memAddress(text), send);
            MemoryUtil.memFree(text);
            // The token comes back autoreleased: retain it so the activity lasts as long as the process.
            long token = JNI.invokePPJPP(info, ObjCRuntime.sel_getUid("beginActivityWithOptions:reason:"), OPTIONS, reason, send);
            JNI.invokePPP(token, ObjCRuntime.sel_getUid("retain"), send);
            ExilePortalsSpike.LOG.info("holding a macOS activity so App Nap does not throttle the tour");
        } catch (RuntimeException | UnsatisfiedLinkError e) {
            ExilePortalsSpike.LOG.warn("could not hold a macOS activity; unfocused frames may be throttled", e);
        }
    }
}
