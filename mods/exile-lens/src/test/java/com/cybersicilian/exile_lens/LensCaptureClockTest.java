package com.cybersicilian.exile_lens;

import static java.nio.ByteOrder.LITTLE_ENDIAN;
import static java.nio.file.StandardOpenOption.APPEND;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Offline, dependency-free checks for both normal and failed private takes. */
public final class LensCaptureClockTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    interface Probe { void run() throws IOException; }

    private static void reject(Probe test) throws IOException {
        try { test.run(); } catch (IOException expected) { return; }
        throw new AssertionError("Accepted an invalid take");
    }

    private static byte[] pcm(int rate) {
        return ByteBuffer.allocate(44 + 1920).order(LITTLE_ENDIAN)
                .putInt(0x46464952).putInt(-1).putInt(0x45564157).putInt(0x20746d66).putInt(16)
                .putShort((short)1).putShort((short)2).putInt(rate).putInt(192000)
                .putShort((short)4).putShort((short)16).putInt(0x61746164).putInt(0).array();
    }

    private static void verify(Path root) throws IOException {
        check(LensCaptureClock.claim(null, null, null, null, 0, 0) == null);
        check(!Files.exists(root.resolve("client.pid")));
        check(LensCaptureClock.musical("music_disc.otherside") && LensCaptureClock.musical("music.game")
                && !LensCaptureClock.musical("block.lever.click"));
        var dir = Files.createDirectory(root.resolve("recordings"));
        var audio = root.resolve("playback.wav");
        String option = root.toString();
        reject(() -> LensCaptureClock.claim(option, option, "wave", root, 0, 5));
        Files.writeString(root.resolve("instance.txt"), option + "\n");
        reject(() -> LensCaptureClock.claim(option, "", "wave", root, 0, 5));
        reject(() -> LensCaptureClock.claim(option, option, "other", root, 0, 5));
        var clock = LensCaptureClock.claim(option, option, "wave", root, 0, 5);
        reject(() -> LensCaptureClock.claim(option, option, "wave", root, 0, 6));
        reject(() -> clock.observe(1));
        Files.write(audio, pcm(44100));
        reject(() -> clock.observe(2));
        Files.write(audio, pcm(48000));
        check(LensCaptureClock.dataOffset(audio) == 44);
        reject(() -> clock.open(dir, "../stolen", 30, 3));
        reject(() -> clock.open(dir, "bad", 0, 4));
        reject(() -> clock.open(dir, "stagnant", 30, 5));
        check(Files.readString(dir.resolve("stagnant.clock.tsv")).contains("\tFAIL\t"));
        Files.write(audio, new byte[1920], APPEND);
        var take = clock.open(dir, "valid", 30, 10_000_005);
        take.frame(10_000_006);
        take.sound(10_000_007, "FX", "example:effect BLOCKS 1 1");
        take.anchor(10_000_008, "MARK", "held\tcontrol\nline");
        Files.write(audio, new byte[1920], APPEND);
        take.frame(20_000_006);
        take.anchor(20_000_007, "END", "2");
        take.finish(true, 2);
        var path = dir.resolve("valid.clock.tsv");
        var log = Files.readAllLines(path);
        check(log.size() == 7 && log.get(1).equals("10000006\t3884\tFRAME\t0")
                && log.get(2).startsWith("10000007\t-\tFX\t") && log.get(3).endsWith("held control line")
                && log.get(4).endsWith("5804\tFRAME\t1") && log.getLast().endsWith("\tDONE\t2 2"));
        reject(() -> clock.open(dir, "valid", 30, 21_000_000));
        check(Files.readAllLines(path).equals(log));
        for (String ext : new String[]{"mp4", "log", "marks.tsv", "frames.tsv"}) {
            var existing = dir.resolve("saved." + ext);
            Files.writeString(existing, "keep");
            reject(() -> clock.open(dir, "saved", 30, 22_000_000));
            check("keep".equals(Files.readString(existing)));
            Files.delete(existing);
        }
        var failed = clock.open(dir, "encoder", 30, 23_000_000);
        failed.frame(23_000_001);
        failed.frame(23_000_002);
        failed.finish(false, 2);
        check(Files.readString(dir.resolve("encoder.clock.tsv")).contains("\tFAIL\t"));
        var leak = clock.open(dir, "leak", 30, 24_000_000);
        leak.sound(24_000_001, "REJECT", "example:music MUSIC 1 1");
        reject(() -> leak.frame(24_000_002));
        leak.failed(new IOException("Unwanted music"));
        check(Files.readString(dir.resolve("leak.clock.tsv")).contains("\tFAIL\t"));
        var overflow = clock.open(dir, "overflow", 30, 25_000_000);
        overflow.frame(25_000_001);
        overflow.frame(25_000_002);
        overflow.anchor(25_000_003, "END", "2");
        for (int i = 0; i < 513; i++) overflow.sound(25_000_004 + i, "FX", "test:click BLOCKS 1 1");
        reject(() -> overflow.finish(true, 2));
        check(Files.readString(dir.resolve("overflow.clock.tsv")).contains("\tFAIL\t"));
        reject(() -> clock.observe(2_000_000_000L));
        Files.write(audio, pcm(48000));
        reject(() -> clock.observe(2_100_000_000L));
    }

    public static void main(String[] args) throws IOException {
        var tmp = Files.createTempDirectory("lens-clock-").toRealPath();
        try {
            verify(tmp);
        } finally {
            try (var files = Files.walk(tmp)) {
                for (var file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        System.out.println("PASS opt-out, process claim, WAV, anchors, events and failed takes");
    }
}
