package exile;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.*;

/** One invitation per managed game directory. Minecraft uses uncompressed, named-root NBT. */
final class ServerList {
    static final String MARKER = ".exilecraft-server-added";
    private static final int LIMIT = 16 << 20;

    static void invite(Target target, Path game) {
        try (var resource = ServerList.class.getResourceAsStream("/server-address.txt")) {
            if (resource == null) return;
            var addresses = new String(resource.readAllBytes(), java.nio.charset.StandardCharsets.US_ASCII)
                    .lines().toArray(String[]::new);
            if (addresses.length > 0) addOnce(target, game, addresses);
        } catch (IOException | SecurityException problem) {
            // A damaged or read-only list must never prevent installing or playing.
            System.err.println("Could not add the multiplayer server. Existing list retained. " +
                    problem.getClass().getSimpleName());
        }
    }

    private static byte[] read(Path file) throws IOException {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return null;
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) throw new IOException("Unsafe server list");
        try (var stream = Files.newInputStream(file, NOFOLLOW_LINKS)) {
            byte[] raw = stream.readNBytes(LIMIT + 1);
            if (raw.length > LIMIT) throw new IOException("Oversize server list");
            return raw;
        }
    }

    static synchronized void addOnce(Target target, Path game, String... addresses) throws IOException {
        Path marker = game.resolve(MARKER);
        if (!Files.isDirectory(game, NOFOLLOW_LINKS) || Files.exists(marker, NOFOLLOW_LINKS)
                || target.busy().getAsBoolean()) return;
        Path file = game.resolve("servers.dat");
        byte[] before = read(file);
        byte[] after = merge(before, addresses);
        if (after != before) {
            if (after.length > LIMIT) throw new IOException("Oversize result");
            Path temp = Files.createTempFile(game, ".servers-", ".tmp");
            try {
                Files.write(temp, after);
                if (!Arrays.equals(before, read(file))) throw new IOException("Server list changed");
                target.requireClosed();
                if (before != null) {
                    Path backup = Files.createTempFile(game.getParent(), ".servers-before-", ".dat");
                    Files.write(backup, before);
                }
                Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
        }
        // Carry this alongside servers.dat so players can rename or remove the entry.
        Files.createFile(marker);
    }

    private static String normalize(String value) {
        String host = value.strip().toLowerCase(java.util.Locale.ROOT);
        return host.endsWith(":25565") ? host.substring(0, host.length()-6) : host;
    }

    /** Only splice the list header and new entry. Preserve icons, mod fields and other tags verbatim. */
    static byte[] merge(byte[] original, String... addresses) throws IOException {
        var known = new java.util.HashSet<String>();
        for (String address : addresses) known.add(normalize(address));
        var data = original == null ? new byte[]{10,0,0,0} : original;
        var in = new Cursor(data);
        if (in.readUnsignedByte() != 10) throw new IOException("Expected server list root");
        in.readUTF();
        int header = -1, count = 0, hidden = -1;
        boolean visible = false;
        for (int type; (type = in.readUnsignedByte()) != 0;) {
            if (!in.readUTF().equals("servers")) {
                in.skipTag(type, 0);
                continue;
            }
            if (type != 9 || header >= 0) throw new IOException("Invalid servers tag");
            header = in.offset();
            int child = in.readUnsignedByte();
            count = in.count();
            if (child != 10 && !(count == 0 && child == 0)) throw new IOException("Invalid servers list");
            for (int i = 0; i < count; i++) {
                String ip = null;
                int flag = -1;
                for (int field; (field = in.readUnsignedByte()) != 0;) {
                    String key = in.readUTF();
                    if (key.equals("ip") && field == 8) ip = in.readUTF();
                    else if (key.equals("hidden") && field == 1) {
                        flag = in.readByte() == 0 ? -1 : in.offset()-1;
                    } else in.skipTag(field, 0);
                }
                if (ip != null && known.contains(normalize(ip))) {
                    if (flag < 0) visible = true;
                    else hidden = flag;
                }
            }
        }
        if (in.available() != 0) throw new IOException("Unexpected trailing server data");
        if (visible) return original;
        if (hidden >= 0) {
            // Direct Connection remembers a hidden recent server. Make it visible in place.
            byte[] changed = data.clone();
            changed[hidden] = 0;
            return changed;
        }
        var buffer = new ByteArrayOutputStream();
        var out = new DataOutputStream(buffer);
        int suffix;
        if (header < 0) {
            suffix = data.length-1;
            out.write(data, 0, suffix);
            out.writeByte(9);
            out.writeUTF("servers");
        } else {
            out.write(data, 0, header);
            suffix = header + 5;
        }
        out.writeByte(10);
        out.writeInt(count + 1);
        out.writeByte(8); out.writeUTF("name"); out.writeUTF("Exilecraft");
        out.writeByte(8); out.writeUTF("ip"); out.writeUTF(addresses[0]);
        out.writeByte(1); out.writeUTF("hidden"); out.writeByte(0);
        out.writeByte(0);
        out.write(data, suffix, data.length-suffix);
        return buffer.toByteArray();
    }

    private static final class Cursor extends DataInputStream {
        final int size;
        Cursor(byte[] data) { super(new ByteArrayInputStream(data)); size = data.length; }
        int offset() throws IOException { return size-available(); }
        int count() throws IOException {
            int n = readInt();
            if (n < 0 || n > available()) throw new IOException("Bad NBT count");
            return n;
        }
        void skipTag(int type, int depth) throws IOException {
            if (depth > 64) throw new IOException("Excessive NBT nesting");
            switch (type) {
                case 1 -> skipNBytes(1);
                case 2 -> skipNBytes(2);
                case 3, 5 -> skipNBytes(4);
                case 4, 6 -> skipNBytes(8);
                case 7 -> skipNBytes(count());
                case 8 -> skipNBytes(readUnsignedShort());
                case 9 -> {
                    int child = readUnsignedByte();
                    for (int n = count(); n > 0; n--) skipTag(child, depth+1);
                }
                case 10 -> {
                    for (int child; (child = readUnsignedByte()) != 0;) {
                        skipNBytes(readUnsignedShort());
                        skipTag(child, depth+1);
                    }
                }
                case 11 -> skipNBytes(4L * count());
                case 12 -> skipNBytes(8L * count());
                default -> throw new IOException("Unknown NBT type");
            }
        }
    }
}
