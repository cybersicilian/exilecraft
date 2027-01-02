package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.HashCommon;
import java.nio.charset.StandardCharsets;

/**
 * Lossless, listing-local names for model variants. A name such as
 * block/hc/aether/skyroot_bench_inner_left_blue can store two small tags,
 * one for the material path and one for the model shared by many materials.
 * The split is a compression hint only. No variant semantics depend on it.
 */
final class VariantNames {
    private static final String[] DIRECTORIES = {"block/", "item/"};
    private static final String[] EMPTY = {};
    // ResourceLocation paths are validated ASCII. A leading 0/1 is a directory,
    // 10xxxxxx xxxxxxxx is a stem and 11xxxxxx xxxxxxxx is a tail. Literal text
    // follows the optional tags. No sentinels are needed for empty strings.
    private static final int STEM = 0x80, TAIL = 0xc0;
    private final String[] stems, tails;
    private final byte[] data;

    private VariantNames(String[] stems, String[] tails, int length) {
        this.stems = stems;
        this.tails = tails;
        data = new byte[length];
    }

    private int code(int at) {
        return ((data[at] & 63) << 8) | (data[at + 1] & 255);
    }

    private String stem(int at, int end) {
        if (at == end) return "";
        int marker = data[at] & 255;
        if (marker < DIRECTORIES.length) return DIRECTORIES[marker];
        return marker >= STEM && marker < TAIL ? stems[code(at)] : "";
    }

    boolean matches(int at, int end, String path, int from, int to) {
        String front = stem(at, end);
        if (!front.isEmpty()) {
            if (!path.startsWith(front, from)) return false;
            from += front.length();
            at += data[at] < 0 ? 2 : 1;
        }
        if (at < end && (data[at] & 255) >= TAIL) {
            String back = tails[code(at)];
            to -= back.length();
            if (!path.startsWith(back, to)) return false;
            at += 2;
        }
        if (to - from != end - at) return false;
        while (at < end) if (data[at++] != path.charAt(from++)) return false;
        return true;
    }

    String path(String prefix, String suffix, int at, int end) {
        String front = stem(at, end), back = "";
        if (!front.isEmpty()) at += data[at] < 0 ? 2 : 1;
        if (at < end && (data[at] & 255) >= TAIL) {
            back = tails[code(at)];
            at += 2;
        }
        String middle = at == end ? "" : new String(data, at, end - at, StandardCharsets.US_ASCII);
        return prefix + front + middle + back + suffix;
    }

    /** Only the final byte array and the profitable immutable words survive the two passes. */
    static final class Builder {
        private final int begin, suffix;
        private final boolean directories;
        private final Words stems, tails;
        private long bytes;

        Builder(int size, int begin, int suffix, boolean models) {
            boolean share = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.variantPaths", "true"));
            this.begin = begin;
            this.suffix = suffix;
            directories = models && (share || ((Boolean.getBoolean("exilecraft.compact")
                    || Boolean.getBoolean("exilecraft.experiment.shared"))
                    && Boolean.getBoolean("exilecraft.experiment.modelPrefixes")));
            int slots = Integer.highestOneBit(Math.min(16384, size));
            stems = share ? new Words(slots) : null;
            tails = share ? new Words(slots) : null;
        }

        private int directory(String path) {
            if (directories) {
                for (int i = 0; i < DIRECTORIES.length; i++)
                    if (path.startsWith(DIRECTORIES[i], begin)) return i;
            }
            return -1;
        }

        private static int split(String path) {
            int folder = path.lastIndexOf('/') + 1;
            int separator = path.indexOf('_', folder);
            return separator < 0 ? folder : separator + 1;
        }

        void count(String path) {
            int end = path.length() - suffix;
            int dir = directory(path);
            int saved = dir < 0 ? 0 : DIRECTORIES[dir].length() - 1;
            bytes += end - begin - saved;
            if (stems == null) return;
            int split = split(path);
            stems.observe(path, begin, split, saved);
            tails.observe(path, split, end, 0);
        }

        VariantNames allocate() {
            String[] heads = stems == null ? EMPTY : stems.finish();
            String[] ends = tails == null ? EMPTY : tails.finish();
            if (stems != null) bytes -= stems.saved + tails.saved;
            return bytes > Integer.MAX_VALUE - 8 ? null : new VariantNames(heads, ends, (int) bytes);
        }

        int write(VariantNames names, int cursor, String path) {
            int from = begin, end = path.length() - suffix;
            int split = stems == null ? from : split(path);
            int head = names.stems.length == 0 ? -1 : stems.find(path, from, split);
            int tail = names.tails.length == 0 ? -1 : tails.find(path, split, end);
            if (head >= 0) {
                names.data[cursor++] = (byte) (STEM | (head >>> 8));
                names.data[cursor++] = (byte) head;
                from = split;
            } else {
                int dir = directory(path);
                if (dir >= 0) {
                    names.data[cursor++] = (byte) dir;
                    from += DIRECTORIES[dir].length();
                }
            }
            if (tail >= 0) {
                names.data[cursor++] = (byte) (TAIL | (tail >>> 8));
                names.data[cursor++] = (byte) tail;
                end = split;
            }
            for (int i = from; i < end; i++) names.data[cursor++] = (byte) path.charAt(i);
            return cursor;
        }
    }

    /** Bounded scratch. A collision can lose a saving, never substitute another name. */
    private static final class Words {
        private static final int MAX_LENGTH = 128;
        private final Word[] slots;
        private long saved;

        Words(int size) { slots = new Word[size]; }

        private int slot(String path, int from, int to) {
            int hash = 0;
            for (int i = from; i < to; i++) hash = hash * 31 + path.charAt(i);
            return HashCommon.mix(hash) & (slots.length - 1);
        }

        void observe(String path, int from, int to, int existing) {
            int gain = to - from - existing - 2;
            if (gain <= 0 || to - from > MAX_LENGTH) return;
            int slot = slot(path, from, to);
            Word word = slots[slot];
            if (word == null) slots[slot] = word = new Word(path, from, to - from);
            if (word.matches(path, from, to)) word.saving += gain;
        }

        int find(String path, int from, int to) {
            if (to - from <= 2 || to - from > MAX_LENGTH) return -1;
            Word word = slots[slot(path, from, to)];
            return word != null && word.code >= 0 && word.matches(path, from, to) ? word.code : -1;
        }

        String[] finish() {
            int n = 0;
            for (Word word : slots) {
                // Cover the string, backing array, alignment and dictionary slot even
                // without compressed references. Keep short or rare fragments literal.
                if (word != null && word.saving > 96 + 2L * word.length) {
                    word.code = n++;
                    saved += word.saving;
                }
            }
            if (n == 0) return EMPTY;
            var result = new String[n];
            for (Word word : slots) {
                if (word != null && word.code >= 0)
                    result[word.code] = word.path.substring(word.start, word.start + word.length);
            }
            return result;
        }
    }

    private static final class Word {
        final String path;
        final int start, length;
        int code = -1;
        long saving;

        Word(String path, int start, int length) {
            this.path = path;
            this.start = start;
            this.length = length;
        }

        boolean matches(String other, int from, int to) {
            return length == to - from && other.regionMatches(from, path, start, length);
        }
    }
}
