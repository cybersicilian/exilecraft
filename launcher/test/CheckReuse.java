package exile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/** A reused file must be a verified, independent copy even when earlier candidates are stale. */
final class CheckReuse {
    static void run(Path root) throws IOException {
        for (String algorithm : List.of("SHA-256", "SHA-512")) {
            Path dir = Files.createDirectory(root.resolve("reuse-" + algorithm));
            Path cache = Files.createDirectory(dir.resolve("cache"));
            Path game = Files.createDirectory(dir.resolve("staged"));
            Path old = Files.createDirectory(dir.resolve("old"));
            Path previous = Files.createDirectory(old.resolve("mods")).resolve("keep.jar");
            byte[] valid = new byte[131073];
            new Random(42).nextBytes(valid);
            Files.write(previous, valid);
            var pack = new Pack(game, cache, List.of(old), ignored -> {});
            String hash = Release.sha(previous, algorithm);
            Path dest = pack.output("mods/keep.jar", valid.length);
            Path stale = Files.write(cache.resolve(hash), new byte[valid.length]);
            Path prior = Files.writeString(dir.resolve("truncated"), "old");
            assert pack.reuse(dest, hash, valid.length, algorithm, prior);
            assert Files.mismatch(dest, previous) == -1 && !Files.isSameFile(dest, previous);
            pack.clearDownloads();
            assert Files.exists(stale);
            Files.writeString(previous, "edited");
            assert hash.equals(Release.sha(dest, algorithm));
            try {
                pack.reuse(dest, hash, valid.length, algorithm, null);
                throw new AssertionError("Duplicate destination accepted");
            } catch (IOException expected) {
                assert expected.getMessage().contains("Duplicate");
                assert hash.equals(Release.sha(dest, algorithm));
            }
            Files.delete(dest);
            assert !pack.reuse(dest, hash, valid.length, algorithm, null) && Files.notExists(dest);
            if (!Target.WIN) {
                Path linked = Files.createSymbolicLink(dir.resolve("linked"), Files.write(prior, valid));
                assert !pack.reuse(dest, hash, valid.length, algorithm, linked) && Files.notExists(dest);
            }
            Files.write(stale, valid);
            assert pack.reuse(dest, hash, valid.length, algorithm, null);
            assert !Files.isSameFile(stale, dest);
            pack.clearDownloads();
            assert Files.notExists(stale) && hash.equals(Release.sha(dest, algorithm));
        }
        System.out.println("PASS local reuse, stale inputs, verified independent copies, duplicate refusal and cache cleanup");
    }
}
