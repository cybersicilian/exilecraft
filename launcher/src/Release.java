package exile;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import static java.nio.file.StandardOpenOption.*;

/** A trusted private channel pins a whole release. Local archives are explicit user choices. */
record Release(String title, URI archive, String sha256, Delivery delivery) {
    Release(String title, URI archive, String sha256) { this(title,archive,sha256,null); }
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    static final long MIB = 1L << 20;

    static JsonObject parse(InputStream in, int limit) throws IOException {
        try (in) {
            byte[] bytes = in.readNBytes(limit + 1);
            if (bytes.length > limit) throw new IOException("Oversized JSON");
            return JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    static InputStream web(URI uri) throws IOException {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null)
            throw new IOException("Only HTTPS downloads are supported");
        var connection = (HttpURLConnection) uri.toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(45000);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent", "Exilecraft-Launcher/1");
        if (connection.getResponseCode() != 200)
            throw new IOException("HTTP " + connection.getResponseCode() + " from " + uri.getHost());
        return connection.getInputStream();
    }
    static String sha(Path file, String algorithm) throws IOException {
        try {
            var digest = MessageDigest.getInstance(algorithm);
            try (var in = new DigestInputStream(Files.newInputStream(file), digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    static void write(InputStream in, Path out, long limit) throws IOException {
        try (in; var dest = Files.newOutputStream(out, CREATE_NEW)) {
            byte[] bytes = new byte[65536];
            for (int n; (n = in.read(bytes)) != -1;) {
                if ((limit -= n) < 0) throw new IOException("Size limit exceeded for " + out.getFileName());
                dest.write(bytes, 0, n);
            }
        }
    }
    static String version(JsonObject data, String hash) throws IOException {
        String known = Changes.packVersion(hash);
        if (known != null) return known;
        if (data.has("versionId")) {
            String value = data.get("versionId").getAsString();
            if (value.length() > 64 || !value.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?"))
                throw new IOException("Invalid modpack version");
            return value;
        }
        return legacyLabel(data.has("release") ? data.get("release").getAsString() : "");
    }

    static String legacyLabel(String title) {
        String cleaned = title.replaceFirst("(?i)^Exilecraft[ -]", "")
                .replaceFirst("(?i)\\.mrpack$", "")
                .replaceAll("(?i)(?:^|\\s*(?:·|[- ])\\s*)[a-f0-9]{7,64}(?=\\s|$)", "").strip();
        return cleaned.isBlank() ? "Unversioned pack" : cleaned;
    }

    static Release read(String source) throws IOException {
        if (source.isBlank()) throw new IOException("Choose an Exilecraft release first");
        boolean remote = source.startsWith("https://");
        URI uri = remote ? URI.create(source) : Path.of(source).toRealPath().toUri();
        if (!remote && source.endsWith(".mrpack")) {
            Path file = Path.of(uri);
            String hash = sha(file, "SHA-256");
            try (var zip = new java.util.zip.ZipFile(file.toFile())) {
                return new Release(version(Pack.index(zip),hash),uri,hash);
            }
        }
        var data = parse(remote ? web(uri) : Files.newInputStream(Path.of(uri)), 65536);
        String hash = data.get("sha256").getAsString();
        String file = data.get("file").getAsString();
        if (!hash.matches("[a-f0-9]{64}") || !file.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]*[.]mrpack"))
            throw new IOException("Invalid release file or checksum");
        return new Release(version(data,hash), uri.resolve(file), hash);
    }
    Path verified(Path stage) throws IOException {
        Path file;
        if ("file".equals(archive.getScheme())) file = Path.of(archive);
        else {
            file = stage.resolve("release.mrpack");
            write(web(archive), file, 4096 * MIB);
        }
        if (!sha(file, "SHA-256").equals(sha256)) throw new IOException("Pack SHA-256 mismatch");
        return file;
    }
    String id() { return "Exilecraft-" + sha256.substring(0, 12); }
}
