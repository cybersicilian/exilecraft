package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.JudgeService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** One authoritative PNG per discovery in this save. No player identity or client path in the key.
 * Run contenders in arrival order for each place. Different places need not wait on one another. */
final class PlaceAlbum {
    record Site(PlaceView subject, String discovery) {
        String file() { return id() + ".png"; }

        String id() {
            String key = subject.dimension() + "|" + subject.kind() + "|" + discovery + "|" + subject.name();
            return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
        }
    }

    private final Map<Site, CompletableFuture<Boolean>> tails = new HashMap<>();
    private final Path directory;
    private final Executor io;
    private final Supplier<JudgeService> judge;
    private int queued;
    private volatile boolean closed;

    PlaceAlbum(Path world, Executor io, Supplier<JudgeService> judge) {
        this.directory = world.resolve("exile_atlas");
        this.io = io;
        this.judge = judge;
    }

    synchronized void close() { closed = true; }

    private boolean exists(Site site) {
        return Files.isRegularFile(directory.resolve(site.file()), LinkOption.NOFOLLOW_LINKS);
    }

    boolean wants(Site site) {
        return !Files.isSymbolicLink(directory) && (!exists(site) || judge.get().canCompareImages());
    }

    byte[] read(Site site) throws IOException {
        if (Files.isSymbolicLink(directory) || !exists(site)) return new byte[0];
        try (var in = Files.newInputStream(directory.resolve(site.file()), LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = in.readNBytes(PlaceView.MAX_BYTES + 1);
            return PlaceView.accepts(bytes) ? bytes : new byte[0];
        }
    }

    synchronized CompletableFuture<Boolean> submit(Site site, byte[] bytes) {
        if (closed || queued >= 16 || !PlaceView.accepts(bytes)) return CompletableFuture.completedFuture(false);
        queued++;
        var previous = tails.getOrDefault(site, CompletableFuture.completedFuture(false));
        var result = previous.thenComposeAsync(ignored -> compare(site, bytes), io).exceptionally(error -> false);
        tails.put(site, result);
        result.whenComplete((changed, error) -> {
            synchronized (this) {
                tails.remove(site, result);
                queued--;
            }
        });
        return result;
    }

    private CompletableFuture<Boolean> compare(Site site, byte[] bytes) {
        try {
            if (closed) return CompletableFuture.completedFuture(false);
            byte[] next = clean(bytes);
            byte[] before = read(site);
            if (before.length == 0) return CompletableFuture.completedFuture(store(site, before, next));
            var live = judge.get();
            return site.subject.prefersNew(live, before, next).completeOnTimeout(false, 30, TimeUnit.SECONDS)
                    .thenApplyAsync(win -> win && live == judge.get() && store(site, before, next), io);
        } catch (IOException | RuntimeException badPicture) {
            return CompletableFuture.completedFuture(false);
        }
    }

    private boolean store(Site site, byte[] before, byte[] bytes) {
        try {
            if (closed || Files.isSymbolicLink(directory) || !PlaceView.accepts(bytes)) return false;
            Files.createDirectories(directory);
            Path file = directory.resolve(site.file());
            if (before.length == 0 ? Files.exists(file, LinkOption.NOFOLLOW_LINKS) : !Arrays.equals(read(site), before))
                return false;
            Path temp = Files.createTempFile(directory, "visit-", ".tmp");
            try {
                Files.write(temp, bytes);
                synchronized (this) {
                    if (closed) return false;
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                return true;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            return false;
        }
    }

    // Network images are untrusted. Only accept the fixed-size RGBA format emitted by
    // NativeImage with IHDR, IDAT and IEND. Never relay client-supplied PNG chunks.
    static byte[] clean(byte[] png) throws IOException {
        if (!PlaceView.accepts(png) || png[24] != 8 || png[25] != 6 || png[26] != 0 || png[27] != 0 || png[28] != 0)
            throw new IOException("Unexpected thumbnail format");
        ByteBuffer buffer = ByteBuffer.wrap(png);
        int end = png.length - 12;
        if (buffer.getInt(end) != 0) throw new IOException("Invalid image end");
        for (int pos = 33; pos < end;) {
            int size = buffer.getInt(pos);
            if (size < 0 || size > end - pos - 12 || buffer.getInt(pos + 4) != 0x49444154)
                throw new IOException("Unexpected PNG chunk");
            pos += size + 12;
        }
        BufferedImage image;
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            var reader = ImageIO.getImageReadersByFormatName("png").next();
            try {
                reader.setInput(input);
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        }
        if (image == null || image.getWidth() != PlaceView.WIDTH || image.getHeight() != PlaceView.HEIGHT)
            throw new IOException("Invalid thumbnail");
        // Framebuffer alpha varies with render passes. The shared picture is opaque.
        var opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
            opaque.setRGB(x, y, image.getRGB(x, y) | 0xff000000);
        var out = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(out)) {
            if (!ImageIO.write(opaque, "png", output)) throw new IOException("PNG encoder unavailable");
        }
        return out.toByteArray();
    }
}
