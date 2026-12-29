package com.cybersicilian.exile_earlywindow;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.locating.IModFile;

/** Offline boundary checks for the client locator. No FML startup or mod discovery. */
public final class CheckArchiveCopy {
    public static void main(String[] args) throws Exception {
        if (!CheckArchiveCopy.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        gates();
        limits(-1, 64, 512);
        limits(1023, 64, 512);
        limits(1024, 96, 128);
        limits(2047, 96, 128);
        limits(2048, 128, 64);
        limits(Long.MAX_VALUE, 128, 64);
        var copy = new CompactArchives.ArchiveCopy();
        var source = Files.createTempFile("compare-", ".bin");
        var staged = Files.createTempFile("copy-", ".bin");
        try {
            for (int size : new int[]{0, 1, 32767, 32768, 32769, 65536, 65537, 131071}) {
                byte[] bytes = new byte[size];
                new Random(size).nextBytes(bytes);
                Files.write(source, bytes);
                assert !copy.write(new ByteArrayInputStream(bytes), staged, size + 1);
                if (size != 0) assert !copy.write(new ByteArrayInputStream(bytes), staged, size - 1);
                assert copy.write(new ByteArrayInputStream(bytes), staged, size);
                assert Files.mismatch(source, staged) == -1;
                try (var input = Files.newByteChannel(source)) {
                    input.position(size);
                    assert copy.matches(input, staged, size);
                    assert copy.matches(input, staged, size);
                    assert !copy.matches(input, staged, size + 1);
                    Files.write(staged, Arrays.copyOf(bytes, size + 1));
                    assert !copy.matches(input, staged, size);
                    if (size == 0) continue;
                    Files.write(staged, Arrays.copyOf(bytes, size - 1));
                    assert !copy.matches(input, staged, size);
                    assert !copy.matches(input, staged, size - 1);
                    for (int i : new int[]{0, size / 2, size - 1}) {
                        bytes[i] ^= 1;
                        Files.write(staged, bytes);
                        assert !copy.matches(input, staged, size);
                        bytes[i] ^= 1;
                    }
                    assert input.isOpen();
                }
            }
        } finally {
            Files.deleteIfExists(staged);
            Files.deleteIfExists(source);
        }
        System.out.println("PASS profile gates, limits, lengths, rewinds, byte mismatch and buffer boundaries");
    }

    private static void gates() throws Exception {
        var dist = FMLLoader.class.getDeclaredField("dist");
        var production = FMLLoader.class.getDeclaredField("production");
        dist.setAccessible(true);
        production.setAccessible(true);
        var locator = new CompactArchives();
        var sentinel = (IModFile) Proxy.newProxyInstance(CheckArchiveCopy.class.getClassLoader(),
                new Class<?>[]{IModFile.class}, (proxy, method, args) -> {
                    throw new AssertionError("Unexpected mod access: " + method);
                });
        var mods = List.of(sentinel);
        for (var compact : List.of("true", "false")) {
            System.setProperty("exilecraft.compact", compact);
            System.setProperty("exilecraft.optimize.archives", "true");
            production.setBoolean(null, true);
            dist.set(null, Dist.DEDICATED_SERVER);
            locator.scanMods(mods, null);
            dist.set(null, Dist.CLIENT);
            production.setBoolean(null, false);
            locator.scanMods(mods, null);
            production.setBoolean(null, true);
            System.setProperty("exilecraft.optimize.archives", "false");
            locator.scanMods(mods, null);
            System.setProperty("exilecraft.optimize.archives", "true");
            System.setProperty("exilecraft.keepNestedArchives", "true");
            locator.scanMods(mods, null);
            System.clearProperty("exilecraft.keepNestedArchives");
            // Positive control. The eligible client must reach the sentinel.
            try {
                locator.scanMods(mods, null);
                throw new AssertionError("Eligible scan skipped all mods");
            } catch (AssertionError expected) {
                if (!expected.getMessage().startsWith("Unexpected mod access: ")) throw expected;
            }
        }
    }

    private static void limits(long spare, int count, long minimumKiB) {
        var limits = CompactArchives.limits(spare);
        assert limits.count() == count && limits.minimum() == minimumKiB << 10;
    }
}
