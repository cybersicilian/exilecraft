import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A host's end of the Annal daemon's socket, in plain Java with no libraries: the canonical encoding, BLAKE3 for the
 * frame tags, frames, and calls with streamed parts. The formats are in libs/annal/WAIST.md and
 * crates/annal-proto/src/lib.rs. Values are Java objects: null, Boolean, Long, Fix, byte[], String, List, Map.
 *
 * Run as a program it checks itself against a running daemon: {@code java AnnalClient.java SOCKET_PATH}
 * (libs/annal/jvm/client.sh starts the daemon and does this).
 */
public final class AnnalClient implements AutoCloseable {
    /** A fixed-point number: its value times 2^32. */
    public record Fix(long raw) {}

    public record Reply(List<Object> parts, Object result) {}

    public static final class Fault extends IOException {
        public final long code;

        Fault(long code, String text) {
            super(text);
            this.code = code;
        }
    }

    static final int MAX_FRAME = 1 << 24;

    // ---------------------------------------------------------------- BLAKE3 (hash only)
    static final class Blake3 {
        private static final int[] IV = {0x6A09E667, 0xBB67AE85, 0x3C6EF372, 0xA54FF53A, 0x510E527F, 0x9B05688C, 0x1F83D9AB, 0x5BE0CD19};
        private static final int[] PERM = {2, 6, 3, 10, 7, 0, 4, 13, 1, 11, 12, 5, 9, 14, 15, 8};
        private static final int START = 1, END = 2, PARENT = 4, ROOT = 8;

        private record Node(int[] cv, int[] block, long counter, int blockLen, int flags) {
            int[] chain() {
                return Arrays.copyOf(compress(cv, block, counter, blockLen, flags), 8);
            }
        }

        private static void g(int[] s, int a, int b, int c, int d, int mx, int my) {
            s[a] = s[a] + s[b] + mx;
            s[d] = Integer.rotateRight(s[d] ^ s[a], 16);
            s[c] = s[c] + s[d];
            s[b] = Integer.rotateRight(s[b] ^ s[c], 12);
            s[a] = s[a] + s[b] + my;
            s[d] = Integer.rotateRight(s[d] ^ s[a], 8);
            s[c] = s[c] + s[d];
            s[b] = Integer.rotateRight(s[b] ^ s[c], 7);
        }

        private static int[] compress(int[] cv, int[] block, long counter, int blockLen, int flags) {
            int[] s = {cv[0], cv[1], cv[2], cv[3], cv[4], cv[5], cv[6], cv[7], IV[0], IV[1], IV[2], IV[3], (int) counter, (int) (counter >>> 32), blockLen, flags};
            int[] m = block.clone();
            for (int round = 0; round < 7; round++) {
                g(s, 0, 4, 8, 12, m[0], m[1]);
                g(s, 1, 5, 9, 13, m[2], m[3]);
                g(s, 2, 6, 10, 14, m[4], m[5]);
                g(s, 3, 7, 11, 15, m[6], m[7]);
                g(s, 0, 5, 10, 15, m[8], m[9]);
                g(s, 1, 6, 11, 12, m[10], m[11]);
                g(s, 2, 7, 8, 13, m[12], m[13]);
                g(s, 3, 4, 9, 14, m[14], m[15]);
                int[] p = new int[16];
                for (int i = 0; i < 16; i++) {
                    p[i] = m[PERM[i]];
                }
                m = p;
            }
            for (int i = 0; i < 8; i++) {
                s[i] ^= s[i + 8];
                s[i + 8] ^= cv[i];
            }
            return s;
        }

        private static int[] words(byte[] in, int off, int len) {
            int[] w = new int[16];
            for (int i = 0; i < len; i++) {
                w[i >> 2] |= (in[off + i] & 0xFF) << (8 * (i & 3));
            }
            return w;
        }

        /** One chunk of at most 1,024 bytes. */
        private static Node chunk(byte[] in, int off, int len, long index) {
            int[] cv = IV;
            int blocks = Math.max(1, (len + 63) / 64);
            for (int b = 0; ; b++) {
                int blockLen = Math.min(64, len - b * 64);
                int flags = (b == 0 ? START : 0) | (b == blocks - 1 ? END : 0);
                Node node = new Node(cv, words(in, off + b * 64, blockLen), index, blockLen, flags);
                if (b == blocks - 1) {
                    return node;
                }
                cv = node.chain();
            }
        }

        private static Node subtree(byte[] in, int off, int len, long index) {
            if (len <= 1024) {
                return chunk(in, off, len, index);
            }
            // The left side takes the largest power of two of chunks that leaves the right side something.
            int left = 1024 * Integer.highestOneBit((len - 1) / 1024);
            int[] block = new int[16];
            System.arraycopy(subtree(in, off, left, index).chain(), 0, block, 0, 8);
            System.arraycopy(subtree(in, off + left, len - left, index + left / 1024).chain(), 0, block, 8, 8);
            return new Node(IV, block, 0, 64, PARENT);
        }

        static byte[] hash(byte[] in) {
            Node top = subtree(in, 0, in.length, 0);
            int[] out = compress(top.cv, top.block, 0, top.blockLen, top.flags | ROOT);
            byte[] hash = new byte[32];
            for (int i = 0; i < 32; i++) {
                hash[i] = (byte) (out[i >> 2] >>> (8 * (i & 3)));
            }
            return hash;
        }
    }

    // ---------------------------------------------------------------- the canonical encoding
    static void putVarint(ByteArrayOutputStream o, long v) {
        while ((v & ~0x7FL) != 0) {
            o.write((int) (v & 0x7F) | 0x80);
            v >>>= 7;
        }
        o.write((int) v);
    }

    public static byte[] encode(Object v) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        put(o, v, 0);
        return o.toByteArray();
    }

    private static void put(ByteArrayOutputStream o, Object v, int depth) {
        if (depth > 64) {
            throw new IllegalArgumentException("nested deeper than 64");
        }
        if (v == null) {
            o.write(0);
        } else if (v instanceof Boolean b) {
            o.write(b ? 2 : 1);
        } else if (v instanceof Long || v instanceof Integer) {
            long n = ((Number) v).longValue();
            o.write(n >= 0 ? 3 : 4);
            putVarint(o, n >= 0 ? n : -(n + 1));
        } else if (v instanceof Fix f) {
            o.write(5);
            o.writeBytes(ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(f.raw()).array());
        } else if (v instanceof byte[] b) {
            o.write(6);
            putVarint(o, b.length);
            o.writeBytes(b);
        } else if (v instanceof String s) {
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            o.write(7);
            putVarint(o, b.length);
            o.writeBytes(b);
        } else if (v instanceof List<?> items) {
            o.write(8);
            putVarint(o, items.size());
            for (Object item : items) {
                put(o, item, depth + 1);
            }
        } else if (v instanceof Map<?, ?> map) {
            List<byte[][]> pairs = new ArrayList<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                ByteArrayOutputStream value = new ByteArrayOutputStream();
                put(value, e.getValue(), depth + 1);
                pairs.add(new byte[][] {encode(e.getKey()), value.toByteArray()});
            }
            pairs.sort((x, y) -> Arrays.compareUnsigned(x[0], y[0]));
            o.write(9);
            putVarint(o, pairs.size());
            for (int i = 0; i < pairs.size(); i++) {
                if (i > 0 && Arrays.equals(pairs.get(i - 1)[0], pairs.get(i)[0])) {
                    throw new IllegalArgumentException("two map keys with one encoding");
                }
                o.writeBytes(pairs.get(i)[0]);
                o.writeBytes(pairs.get(i)[1]);
            }
        } else {
            throw new IllegalArgumentException("not a value: " + v.getClass());
        }
    }

    /** A reader that refuses anything but the one byte form each value has. */
    private static final class In {
        final byte[] b;
        int p;

        In(byte[] b) {
            this.b = b;
        }

        int u8() throws IOException {
            if (p >= b.length) {
                throw new IOException("cut short");
            }
            return b[p++] & 0xFF;
        }

        long varint() throws IOException {
            long v = 0;
            for (int shift = 0; ; shift += 7) {
                int x = u8();
                if (shift == 63 && x > 1) {
                    throw new IOException("a varint over 64 bits");
                }
                v |= (long) (x & 0x7F) << shift;
                if ((x & 0x80) == 0) {
                    if (x == 0 && shift > 0) {
                        throw new IOException("a varint with a spare byte");
                    }
                    return v;
                }
            }
        }

        byte[] blob() throws IOException {
            long n = varint();
            if (n < 0 || n > b.length - p) {
                throw new IOException("cut short");
            }
            p += (int) n;
            return Arrays.copyOfRange(b, p - (int) n, p);
        }

        int count() throws IOException {
            long n = varint();
            if (n < 0 || n > b.length - p) {
                throw new IOException("a count past the end");
            }
            return (int) n;
        }

        Object value(int depth) throws IOException {
            if (depth > 64) {
                throw new IOException("nested deeper than 64");
            }
            int tag = u8();
            switch (tag) {
                case 0: return null;
                case 1: return Boolean.FALSE;
                case 2: return Boolean.TRUE;
                case 3: case 4: {
                    long v = varint();
                    if (v < 0) {
                        throw new IOException("an integer out of range");
                    }
                    return tag == 3 ? v : -v - 1;
                }
                case 5: {
                    if (b.length - p < 8) {
                        throw new IOException("cut short");
                    }
                    p += 8;
                    return new Fix(ByteBuffer.wrap(b, p - 8, 8).order(java.nio.ByteOrder.LITTLE_ENDIAN).getLong());
                }
                case 6: return blob();
                case 7: {
                    try {
                        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(blob())).toString();
                    } catch (CharacterCodingException e) {
                        throw new IOException("text that is not UTF-8");
                    }
                }
                case 8: {
                    int n = count();
                    List<Object> items = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        items.add(value(depth + 1));
                    }
                    return items;
                }
                case 9: {
                    int n = count();
                    Map<Object, Object> map = new LinkedHashMap<>();
                    byte[] last = null;
                    for (int i = 0; i < n; i++) {
                        int start = p;
                        Object key = value(depth + 1);
                        byte[] bytes = Arrays.copyOfRange(b, start, p);
                        if (last != null && Arrays.compareUnsigned(last, bytes) >= 0) {
                            throw new IOException("map keys out of order");
                        }
                        last = bytes;
                        map.put(key instanceof byte[] raw ? ByteBuffer.wrap(raw) : key, value(depth + 1));
                    }
                    return map;
                }
                default: throw new IOException("no such tag: " + tag);
            }
        }
    }

    public static Object decode(byte[] bytes) throws IOException {
        In in = new In(bytes);
        Object v = in.value(0);
        if (in.p != bytes.length) {
            throw new IOException("bytes after the value");
        }
        return v;
    }

    // ---------------------------------------------------------------- frames and calls
    private final SocketChannel channel;
    private byte[] buf = new byte[1 << 16];
    private int held;
    private long nextId;

    private AnnalClient(SocketChannel channel) {
        this.channel = channel;
    }

    public static AnnalClient connect(Path socket) throws IOException {
        return new AnnalClient(SocketChannel.open(UnixDomainSocketAddress.of(socket)));
    }

    static byte[] frame(Object message) {
        byte[] body = encode(message);
        if (body.length > MAX_FRAME) {
            throw new IllegalArgumentException("a frame over 16 MiB");
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream(body.length + 8);
        putVarint(o, body.length);
        o.writeBytes(body);
        o.write(Blake3.hash(body), 0, 4);
        return o.toByteArray();
    }

    /** The next whole frame's message, reading from the socket as needed. */
    private List<?> next() throws IOException {
        while (true) {
            In in = new In(Arrays.copyOf(buf, Math.min(held, 10)));
            long len = -1;
            try {
                len = in.varint();
            } catch (IOException e) {
                if (held >= 10) {
                    throw new IOException("a frame with no length");
                }
            }
            if (len > MAX_FRAME) {
                throw new IOException("a frame over 16 MiB");
            }
            int end = len < 0 ? Integer.MAX_VALUE : in.p + (int) len + 4;
            if (held >= end) {
                byte[] body = Arrays.copyOfRange(buf, in.p, end - 4);
                if (!Arrays.equals(Arrays.copyOf(Blake3.hash(body), 4), Arrays.copyOfRange(buf, end - 4, end))) {
                    throw new IOException("a frame whose tag does not match");
                }
                System.arraycopy(buf, end, buf, 0, held - end);
                held -= end;
                if (decode(body) instanceof List<?> message && message.size() >= 2) {
                    return message;
                }
                throw new IOException("a frame that is not a message");
            }
            if (held == buf.length) {
                buf = Arrays.copyOf(buf, buf.length * 2);
            }
            int n = channel.read(ByteBuffer.wrap(buf, held, buf.length - held));
            if (n < 0) {
                throw new IOException("the daemon closed the connection");
            }
            held += n;
        }
    }

    /** Makes one call and waits for its answer: the streamed parts in order, then the result. */
    /** The owner's token for the world whose key file (LOG_FOLDER.key, 32 bytes) holds {@code key}. */
    public static byte[] ownerToken(byte[] key) {
        byte[] label = "annal owner token 1".getBytes(StandardCharsets.UTF_8);
        byte[] in = Arrays.copyOf(label, label.length + key.length);
        System.arraycopy(key, 0, in, label.length, key.length);
        return Blake3.hash(in);
    }

    /** Shows the owner's token; until this succeeds the daemon refuses every other call on this connection. */
    public void hello(byte[] token) throws IOException {
        call("hello", List.of(token));
    }

    public Reply call(String method, Object args) throws IOException {
        long id = nextId++;
        ByteBuffer out = ByteBuffer.wrap(frame(Arrays.asList(0L, id, method, args)));
        while (out.hasRemaining()) {
            channel.write(out);
        }
        List<Object> parts = new ArrayList<>();
        while (true) {
            List<?> m = next();
            long which = (Long) m.get(0);
            if (!m.get(1).equals(id)) {
                throw new IOException("an answer to a call that is not open");
            }
            if (which == 1 && m.size() == 4 && m.get(2).equals((long) parts.size())) {
                parts.add(m.get(3));
            } else if (which == 2 && m.size() == 3) {
                return new Reply(parts, m.get(2));
            } else if (which == 3 && m.size() == 4) {
                throw new Fault((Long) m.get(2), (String) m.get(3));
            } else {
                throw new IOException("a message out of order");
            }
        }
    }

    @Override
    public void close() throws IOException {
        channel.close();
    }

    // ---------------------------------------------------------------- the check against a running daemon
    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    public static void main(String[] args) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte x : Blake3.hash(new byte[0])) {
            hex.append(String.format("%02x", x));
        }
        check(hex.toString().equals("af1349b9f5f9a1a6a0404dea36dcc9499bcb25c9adc112b7cc9a93cae41f3262"), "BLAKE3 of nothing");
        Map<Object, Object> map = new LinkedHashMap<>();
        map.put("b", -5L);
        map.put("a", new Fix(-1L << 31));
        Object nested = Arrays.asList(null, true, Long.MAX_VALUE, Long.MIN_VALUE, "né", map);
        check(Arrays.equals(encode(decode(encode(nested))), encode(nested)), "the encoding round-trips");

        try (AnnalClient daemon = connect(Path.of(args[0]))) {
            // A stranger is refused; with the token from the world's key file, the owner is answered.
            boolean refused = false;
            try {
                daemon.call("log.head", List.of());
            } catch (Fault e) {
                refused = true;
            }
            check(refused, "a call before hello is refused");
            daemon.hello(ownerToken(java.nio.file.Files.readAllBytes(Path.of(args[1]))));
            // 300 rows in one batch, payloads up to 6,000 bytes, so frames run from one hash block to hundreds of chunks.
            List<Object> batch = new ArrayList<>();
            for (int i = 0; i < 300; i++) {
                byte[] filler = new byte[i * 20];
                Arrays.fill(filler, (byte) i);
                // A payload is itself a canonical value.
                byte[] payload = encode(Arrays.asList((long) i, filler));
                List<Object> causes = i == 0 ? List.of() : List.of((long) (i - 1));
                batch.add(Arrays.asList((long) (i % 7), (long) i, 0L, List.of(List.of(1L, (long) i)), causes, payload));
            }
            check(daemon.call("log.append_batch", batch).result().equals(0L), "the batch starts at row 0");
            check(daemon.call("log.append", batch.get(5)).result().equals(300L), "one more row is row 300");
            check(daemon.call("log.seal", List.of()).result() instanceof byte[] id && id.length == 32, "a seal names its segment");
            Reply rows = daemon.call("log.rows", List.of(0L, 10_000L));
            int read = 0;
            for (Object part : rows.parts()) {
                read += ((List<?>) part).size();
            }
            check(rows.result().equals(301L) && read == 301 && rows.parts().size() == 2, "301 rows come back in two parts");
            List<?> head = (List<?>) daemon.call("log.head", List.of()).result();
            check(head.get(0).equals(301L) && head.get(2).equals("canon"), "the head is row 301 on canon");
            try {
                daemon.call("log.nonsense", List.of());
                check(false, "an unknown call is refused");
            } catch (Fault fault) {
                check(fault.code == 3, "an unknown call is fault 3");
            }
            daemon.call("daemon.stop", List.of());
            System.out.println("java client ok: 301 rows written, " + read + " read back in " + rows.parts().size() + " parts");
        }
    }
}
