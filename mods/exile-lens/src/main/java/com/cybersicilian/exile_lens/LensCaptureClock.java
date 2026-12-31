package com.cybersicilian.exile_lens;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;

/**
 * Passive clock for a private, process-local OpenAL Soft Wave backend. A take has
 * its own append-only observation file. Never open the mixer stream for writing.
 * The regular Lens frame list deliberately stays one number per line.
 */
final class LensCaptureClock {
    static final String PROPERTY = "exile.lens.effects";
    private static final List<String> OUTPUTS = List.of(".mp4", ".log", ".frames.tsv", ".marks.tsv", ".clock.tsv");
    private static final long STALL = 1_500_000_000L;
    private static final long MAX_WAVE = 0xffff0000L;
    private final Path game, wave;
    private final long started;
    private Object file;
    private long last, changed;
    private boolean moving;
    private int header;

    private LensCaptureClock(Path game, Path wave, long started) {
        this.game = game;
        this.wave = wave;
        this.started = started;
    }

    /** Reject a previous session, even when its final WAV is a perfectly good file. */
    static LensCaptureClock claim(String option, String xdg, String driver, Path game, long started, long pid)
            throws IOException {
        if (option == null) return null;
        if (!option.equals(xdg) || !"wave".equals(driver) || !Path.of(option).isAbsolute())
            throw new IOException("Expected the private XDG_CONFIG_HOME and Wave backend");
        Path root = Path.of(option).toRealPath();
        Path client = game.toRealPath();
        Path marker = root.resolve("instance.txt");
        if (!Files.isRegularFile(marker, NOFOLLOW_LINKS) || !Files.readString(marker).strip().equals(client.toString()))
            throw new IOException("This session belongs to another instance");
        Files.writeString(root.resolve("client.pid"), pid + "\n", CREATE_NEW, WRITE);
        return new LensCaptureClock(client, root.resolve("playback.wav"), started);
    }

    /** RIFF chunk sizes are often placeholders until the audio device closes. */
    static int dataOffset(Path wave) throws IOException {
        try (var in = new RandomAccessFile(wave.toFile(), "r")) {
            if (in.readInt() != 0x52494646 || in.skipBytes(4) != 4 || in.readInt() != 0x57415645)
                throw new IOException("Missing RIFF/WAVE signature");
            boolean pcm = false;
            for (int i = 0; i < 16; i++) {
                int tag = in.readInt(), size = Integer.reverseBytes(in.readInt());
                if (tag == 0x64617461 && pcm) return Math.toIntExact(in.getFilePointer());
                if (size < 0 || size > 65536) break;
                long end = in.getFilePointer() + size + (size & 1);
                if (tag == 0x666d7420 && size >= 16) {
                    int format = u16(in);
                    if (u16(in) != 2 || Integer.reverseBytes(in.readInt()) != 48000
                            || Integer.reverseBytes(in.readInt()) != 192000 || u16(in) != 4 || u16(in) != 16) break;
                    if (format == 0xfffe && size >= 40) {
                        if (u16(in) < 22 || u16(in) != 16 || Integer.reverseBytes(in.readInt()) != 3
                                || in.readLong() != 0x0100000000001000L || in.readLong() != 0x800000aa00389b71L) break;
                    } else if (format != 1) break;
                    pcm = true;
                }
                in.seek(end);
            }
        }
        throw new IOException("Expected 48 kHz stereo signed 16-bit PCM");
    }

    private static int u16(RandomAccessFile in) throws IOException {
        return Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
    }

    long observe(long now) throws IOException {
        var attrs = Files.readAttributes(wave, BasicFileAttributes.class, NOFOLLOW_LINKS);
        if (!attrs.isRegularFile() || attrs.creationTime().toMillis() < started || attrs.size() >= MAX_WAVE)
            throw new IOException("Stale or invalid mixer output");
        if (last == 0) {
            file = attrs.fileKey();
            header = dataOffset(wave);
            changed = now;
        } else if (!Objects.equals(file, attrs.fileKey()) || attrs.size() < last) {
            throw new IOException("Wave device reset");
        } else if (attrs.size() > last) {
            changed = now;
            moving = true;
        }
        last = attrs.size();
        if (last <= header || now - changed > STALL) throw new IOException("Mixer output stalled");
        return last;
    }

    boolean moving() { return moving; }

    static boolean musical(String path) {
        return path.contains("music") || path.startsWith("record.") || path.startsWith("records/")
                || path.contains("jukebox") || path.contains("soundtrack");
    }

    static boolean valid(String name, int fps) {
        return name.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}") && fps > 0 && fps <= 120;
    }

    Take open(Path dir, String name, int fps, long now) throws IOException {
        if (!valid(name, fps) || Files.isSymbolicLink(dir) || !dir.toRealPath().equals(game.resolve("recordings")))
            throw new IOException("Invalid recording path, name or rate");
        for (String ext : OUTPUTS)
            if (Files.exists(dir.resolve(name + ext), NOFOLLOW_LINKS)) throw new IOException("Take already exists");
        var take = new Take(Files.newBufferedWriter(dir.resolve(name + ".clock.tsv"), CREATE_NEW, WRITE));
        try {
            long bytes = observe(now);
            if (!moving) throw new IOException("Waiting for an advancing mixer");
            take.row(now, bytes, "BEGIN", name + " " + fps + " " + header);
            return take;
        } catch (IOException ex) {
            take.failed(ex);
            throw ex;
        }
    }

    final class Take {
        private final BufferedWriter log;
        private final ArrayBlockingQueue<String> sounds = new ArrayBlockingQueue<>(512);
        private volatile boolean overflow, rejected;
        private boolean closed;
        private long frame, previous;

        private Take(BufferedWriter log) { this.log = log; }

        // Sound callbacks never wait for a filesystem write. The monotonic timestamp,
        // not the order in which the render thread drains the queue, locates the effect.
        void sound(long now, String event, String detail) {
            if (event.equals("REJECT")) rejected = true;
            if (!sounds.offer(now + "\t-\t" + event + "\t" + clean(detail))) overflow = true;
        }

        void anchor(long now, String event, String detail) throws IOException {
            if (!closed) row(now, observe(now), event, detail);
        }

        void frame(long now) throws IOException {
            if (now <= previous && frame != 0) throw new IOException("Non-monotonic picture time");
            previous = now;
            anchor(now, "FRAME", Long.toString(frame++));
        }

        private void row(long now, long bytes, String event, String detail) throws IOException {
            for (String line; (line = sounds.poll()) != null; ) {
                log.write(line);
                log.newLine();
            }
            log.write(now + "\t" + bytes + "\t" + event + "\t" + clean(detail));
            log.newLine();
            if (!event.equals("FRAME") || frame % 30 == 0) log.flush();
            if (rejected) throw new IOException("Unexpected music or record source");
            if (overflow) throw new IOException("Sound event queue overflow");
        }

        // END is on the render clock. DONE is written after the encoder exits and
        // must never contribute a sample to the fitted clock.
        void finish(boolean encoded, int written) throws IOException {
            if (closed) return;
            try {
                boolean ok = encoded && written == frame && frame > 1 && !rejected && !overflow;
                row(System.nanoTime(), -1, ok ? "DONE" : "FAIL", written + " " + frame);
            } finally {
                closed = true;
                log.close();
            }
        }

        void failed(Exception error) {
            if (closed) return;
            try (log) {
                closed = true;
                row(System.nanoTime(), -1, "FAIL", error.toString());
            } catch (IOException secondary) {
                error.addSuppressed(secondary);
            }
        }
    }

    private static String clean(String value) {
        return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
