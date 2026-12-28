package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.Hardware;
import com.mojang.blaze3d.platform.Window;
import java.lang.management.ManagementFactory;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

/** Reads the machine for {@link com.cybersicilian.exile.rules.perf.Detection}. Render thread only (it asks GL). */
final class HardwareProbe {
    private HardwareProbe() {}

    static Hardware read() {
        Window w = Minecraft.getInstance().getWindow();
        return new Hardware(gl(GL11.GL_RENDERER), gl(GL11.GL_VENDOR), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() >> 20, totalRamMb(), (long) w.getWidth() * w.getHeight());
    }

    /** What decides whether Auto should look again: a new GPU, CPU, heap or memory (not the window's size). */
    static String fingerprint(Hardware hw) {
        return "split1|" + PerfProfiles.compact() + "|" + PerfProfiles.skipShaders() + "|" + hw.renderer() + "|" + hw.cpuThreads() + "|" + hw.maxHeapMb() + "|" + hw.totalRamMb();
    }

    private static String gl(int name) {
        String s = GL11.glGetString(name);
        return s == null ? "" : s;
    }

    private static long totalRamMb() {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            return os.getTotalMemorySize() >> 20;
        }
        return 0;
    }
}
