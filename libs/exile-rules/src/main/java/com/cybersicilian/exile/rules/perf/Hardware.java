package com.cybersicilian.exile.rules.perf;

/**
 * What the client can learn about its machine without a benchmark: the GL renderer and vendor strings, CPU threads,
 * the JVM's heap ceiling, physical memory and the window's framebuffer size. Zero (or an empty string) means unknown.
 */
public record Hardware(String renderer, String vendor, int cpuThreads, long maxHeapMb, long totalRamMb,
                       long framebufferPixels) {
    public Hardware {
        renderer = renderer == null ? "" : renderer;
        vendor = vendor == null ? "" : vendor;
    }

    /** One line for logs and the {@code /perf} command. */
    public String describe() {
        return String.format("%s (%s), %d threads, heap %d MB, RAM %d MB, %d px", renderer.isEmpty() ? "unknown GPU" : renderer,
                vendor.isEmpty() ? "?" : vendor, cpuThreads, maxHeapMb, totalRamMb, framebufferPixels);
    }
}
