package com.cybersicilian.exile_lens;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

/**
 * "@record <name> [fps]" films the game to recordings/&lt;name&gt;.mp4 until "@record stop" or the end of the tour. It is
 * for motion a still can't show: a boss's summon clip, a phase change, a trailer. Rendered frames are read back from
 * the main render target, at most fps of them a second (default 30), and piped raw into ffmpeg, which flips and encodes
 * them (at most 1920 wide), so the video holds the game alone, whatever covers the window (LensAwake keeps an unfocused
 * window at speed).
 *
 * <p>Each frame is encoded once, and when it was taken is written beside it, in recordings/&lt;name&gt;.frames.tsv
 * (seconds since the recording began, one line per frame of the mp4). The mp4 alone plays at a nominal fps; the
 * edit (tools/lens/cut.py) puts each frame back at its time. So a loaded machine, a slow encoder or a stalled frame
 * costs smoothness, never timing: a frame the encoder has no room for is simply not taken, and nothing waits on it.
 * "@mark <label>" notes the time of a moment (a phase starting) in recordings/&lt;name&gt;.marks.tsv on the same
 * clock. Needs ffmpeg: Homebrew's, or -Dexile.lens.ffmpeg=&lt;path&gt;. ffmpeg's own messages go to
 * recordings/&lt;name&gt;.log.
 *
 * <p>With the optional private Wave setup (tools/lens/README.md), a separate clock.tsv
 * relates these same pictures and marks to real mixer progress and played sound events.
 */
final class LensRecorder {
    /** Frame buffers in flight between the render thread and a recording's writer; a full pool skips the frame. */
    private static final int POOL = 6;
    private static final List<Thread> finishing = new ArrayList<>();
    private static Recording current;
    private static boolean registered;

    private LensRecorder() {}

    /** The tour step's arguments: "&lt;name&gt; [fps]" starts a recording, "stop" ends it. */
    static void command(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        if (a[0].isEmpty() || a[0].equals("stop")) {
            stop();
            return;
        }
        start(mc, a[0], a.length > 1 ? Integer.parseInt(a[1]) : 30);
    }

    static boolean recording() {
        return current != null;
    }

    private static void start(Minecraft mc, String name, int fps) {
        stop();
        if (!registered) {
            registered = true;
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
                if (current != null) current.frame();
            });
        }
        LensAwake.hold();
        current = Recording.open(mc, name, fps);
    }

    /** "@mark <label>": the recording's time now, for an edit to place titles at (tools/lens/cut.py). */
    static void mark(String label) {
        if (current != null) current.mark(label.trim());
    }

    /** Ends the recording: its writer finishes the frames in flight and ffmpeg the file, off the render thread. */
    static void stop() {
        Recording r = current;
        if (r == null) return;
        current = null;
        Thread t = r.finish();
        synchronized (finishing) {
            finishing.add(t);
        }
    }

    /** Waits (off the render thread) for every recording's file to be finished, before an unattended run quits. */
    static void awaitFinished() throws InterruptedException {
        List<Thread> all;
        synchronized (finishing) {
            all = new ArrayList<>(finishing);
        }
        for (Thread t : all) t.join(TimeUnit.MINUTES.toMillis(10));
    }

    /** One recording: its own ffmpeg, writer thread and buffers, so a slow finish never touches the next one. */
    private static final class Recording {
        private static final ByteBuffer END = ByteBuffer.allocate(0);
        private final BlockingQueue<ByteBuffer> queue = new ArrayBlockingQueue<>(POOL + 1);
        private final BlockingQueue<ByteBuffer> free = new ArrayBlockingQueue<>(POOL);
        private final List<ByteBuffer> owned = new ArrayList<>();
        private final Process ffmpeg;
        private final Path out;
        private final BufferedWriter times;
        private final LensCaptureClock.Take take;
        private final int width;
        private final int height;
        private final long period;
        private final long began = System.nanoTime();
        private final Thread writer;
        private long next;
        private int taken;
        private int skipped;
        private volatile int written;
        private boolean warnedSize;

        private Recording(Process ffmpeg, Path out, BufferedWriter times, int width, int height, int fps,
                          LensCaptureClock.Take take) {
            this.take = take;
            this.ffmpeg = ffmpeg;
            this.out = out;
            this.times = times;
            this.width = width;
            this.height = height;
            this.period = 1_000_000_000L / fps;
            for (int i = 0; i < POOL; i++) {
                ByteBuffer b = MemoryUtil.memAlloc(width * height * 4);
                owned.add(b);
                free.add(b);
            }
            WritableByteChannel pipe = Channels.newChannel(ffmpeg.getOutputStream());
            writer = new Thread(() -> write(pipe), "Exile Lens recorder");
            writer.setDaemon(true);
            writer.start();
        }

        static Recording open(Minecraft mc, String name, int fps) {
            RenderTarget target = mc.getMainRenderTarget();
            int w = target.width;
            int h = target.height;
            Path dir = mc.gameDirectory.toPath().resolve("recordings");
            Path out = dir.resolve(name + ".mp4");
            String vf = w > 1920 ? "vflip,scale=w=1920:h=-2:flags=lanczos,format=yuv420p" : "vflip,format=yuv420p";
            List<String> cmd = List.of(ffmpegPath(), LensEffects.enabled() ? "-n" : "-y", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h,
                    "-framerate", String.valueOf(fps), "-i", "-", "-vf", vf, "-sws_flags", "fast_bilinear",
                    "-c:v", "h264_videotoolbox", "-b:v", "16M", "-movflags", "+faststart", out.toString());
            LensCaptureClock.Take take = null;
            BufferedWriter times = null;
            try {
                Files.createDirectories(dir);
                take = LensEffects.open(mc, dir, name, fps);
                Path log = dir.resolve(name + ".log");
                Path marks = dir.resolve(name + ".marks.tsv");
                Path frames = dir.resolve(name + ".frames.tsv");
                var encoder = new ProcessBuilder(cmd).redirectErrorStream(true);
                if (take == null) {
                    Files.deleteIfExists(marks);
                    times = Files.newBufferedWriter(frames, StandardCharsets.UTF_8);
                    encoder.redirectOutput(log.toFile());
                } else {
                    Files.createFile(marks);
                    Files.createFile(log);
                    times = Files.newBufferedWriter(frames, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                    encoder.redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
                }
                Process p = encoder.start();
                ExileLens.LOGGER.info("Exile Lens: recording {}x{}, at most {} fps, to {}", w, h, fps, out);
                return new Recording(p, out, times, w, h, fps, take);
            } catch (IOException e) {
                if (times != null) {
                    try { times.close(); } catch (IOException close) { e.addSuppressed(close); }
                }
                if (take != null) {
                    LensEffects.detach(take);
                    take.failed(e);
                }
                ExileLens.LOGGER.error("Exile Lens: can't start recording {} (check the capture settings and -Dexile.lens.ffmpeg)", out, e);
                return null;
            }
        }

        private double seconds(long now) {
            return (now - began) / 1e9;
        }

        /** Render thread, after each frame: read it back if its slot has come and the writer has room. */
        void frame() {
            long now = System.nanoTime();
            if (next == 0) next = now;
            if (now < next) return;
            next += period;
            if (next <= now) next = now + period; // after a stall: start the clock again rather than burst
            RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
            if (target.width != width || target.height != height) {
                if (!warnedSize) {
                    warnedSize = true;
                    ExileLens.LOGGER.warn("Exile Lens: the window changed size while recording; frames are skipped until it is {}x{}", width, height);
                }
                return;
            }
            ByteBuffer pixels = free.poll();
            if (pixels == null) {
                skipped++; // the encoder is behind: this moment is held by the frame before it
                return;
            }
            if (take != null) {
                try {
                    take.frame(now);
                } catch (IOException e) {
                    take.failed(e);
                    ExileLens.LOGGER.error("Exile Lens: lost the mixer clock for {}", out, e);
                    stop();
                    return;
                }
            }
            target.bindWrite(false);
            pixels.clear();
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            try {
                times.write(String.format(Locale.ROOT, "%.4f%n", seconds(now)));
            } catch (IOException e) {
                if (take != null) take.failed(e);
                ExileLens.LOGGER.error("Exile Lens: can't write the frame times for {}", out, e);
            }
            queue.add(pixels);
            taken++;
        }

        void mark(String label) {
            Path marks = out.resolveSibling(out.getFileName().toString().replace(".mp4", ".marks.tsv"));
            long now = System.nanoTime();
            String row = String.format(Locale.ROOT, "%.3f\t%s%n", seconds(now), label);
            try {
                if (take != null) take.anchor(now, "MARK", label);
                Files.writeString(marks, row, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                if (take != null) take.failed(e);
                ExileLens.LOGGER.error("Exile Lens: can't write {}", marks, e);
            }
        }

        private void write(WritableByteChannel pipe) {
            try {
                while (true) {
                    ByteBuffer f = queue.take();
                    if (f == END) break;
                    f.rewind();
                    while (f.hasRemaining()) pipe.write(f);
                    written++;
                    free.add(f);
                }
            } catch (IOException e) {
                ExileLens.LOGGER.error("Exile Lens: ffmpeg stopped taking frames for {} (see its .log)", out, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                try {
                    pipe.close();
                } catch (IOException ignored) {
                    // ffmpeg already gone: its log says why
                }
            }
        }

        /** Render thread: no more frames. Returns the thread that drains the writer and waits for ffmpeg. */
        Thread finish() {
            queue.add(END); // always room: at most POOL frames are queued, one per buffer
            if (take != null) LensEffects.detach(take);
            try (times) {
                if (take != null) take.anchor(System.nanoTime(), "END", Integer.toString(taken));
            } catch (IOException e) {
                if (take != null) take.failed(e);
                ExileLens.LOGGER.error("Exile Lens: can't close the frame times for {}", out, e);
            }
            double length = seconds(System.nanoTime());
            Thread t = new Thread(() -> {
                try {
                    writer.join();
                    owned.forEach(MemoryUtil::memFree);
                    boolean done = ffmpeg.waitFor(5, TimeUnit.MINUTES);
                    if (!done) ExileLens.LOGGER.warn("Exile Lens: ffmpeg still finishing {}", out);
                    if (take != null) take.finish(done && ffmpeg.exitValue() == 0 && written == taken, written);
                    ExileLens.LOGGER.info("Exile Lens: recorded {} ({} s): {} frames taken, {} written, {} skipped while the encoder caught up",
                            out, String.format(Locale.ROOT, "%.1f", length), taken, written, skipped);
                } catch (IOException e) {
                    ExileLens.LOGGER.error("Exile Lens: can't complete the capture clock for {}", out, e);
                } catch (InterruptedException e) {
                    if (take != null) take.failed(e);
                    Thread.currentThread().interrupt();
                }
            }, "Exile Lens recorder finish");
            t.start();
            return t;
        }
    }

    private static String ffmpegPath() {
        String set = System.getProperty("exile.lens.ffmpeg", "");
        if (!set.isEmpty()) return set;
        for (String p : List.of("/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg")) {
            if (new File(p).canExecute()) return p;
        }
        return "ffmpeg";
    }
}
