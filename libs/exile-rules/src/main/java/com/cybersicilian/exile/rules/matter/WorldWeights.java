package com.cybersicilian.exile.rules.matter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;

/**
 * Per-world threshold network. Input is the ordered UTF-8 physical context, temperature bin and
 * measured features. A detector's +/-1 weights operate on bipolar bits. Its dot product is the
 * number of bits minus twice the Hamming distance. Length gates preserve trailing zeroes.
 * Temperature bounds are additional threshold neurons. A separate linear head may generalize
 * to unseen contexts but has no connection to the execution output.
 */
public final class WorldWeights {
    public static final int LIMIT = 1024;
    private static final int FORMAT = 0x4d570101;
    public enum Response { UNRESOLVED, INERT, SCATTER, COUPLE, STABLE, UNSTABLE }
    public record Input(String context, int degree, int features) {
        public Input {
            Objects.requireNonNull(context);
            if (context.isBlank() || !StandardCharsets.US_ASCII.newEncoder().canEncode(context)
                    || context.length() > 512 || degree < -273 || degree > 10000 || features < 0)
                throw new IllegalArgumentException("Invalid material observation");
        }
        public Input at(int value) { return new Input(context, value, features); }
        byte[] encode() { return (features + "/" + context).getBytes(StandardCharsets.US_ASCII); }
    }
    // Binary tensor format packs eight bipolar weights per byte.
    private record Unit(byte[] weights, int low, int high, int outputs, int activeFeatures) {
        boolean fires(byte[] x, int t) {
            if (x.length != weights.length || t < low || t > high) return false;
            for (int i=0; i<x.length; i++) {
                int dot = 8 - 2 * Integer.bitCount((weights[i] ^ x[i]) & 255);
                if (dot < 8) return false;
            }
            return true;
        }
    }
    private final List<Unit> units;
    private final int[][] projection = new int[Response.values().length][31];

    public WorldWeights() { this(List.of()); }
    private WorldWeights(List<Unit> rows) {
        units = List.copyOf(rows);
        for (Unit row : rows) {
            int index = Integer.numberOfTrailingZeros(row.outputs);
            for (int i=0;i<31;i++) if ((row.activeFeatures & (1<<i)) != 0) projection[index][i]++;
        }
    }
    public int size() { return units.size(); }

    public Response forward(Input input) {
        byte[] x = input.encode();
        int y = 0;
        for (Unit u : units) if (u.fires(x, input.degree)) y |= u.outputs;
        return Integer.bitCount(y) == 1 ? Response.values()[Integer.numberOfTrailingZeros(y)] : Response.UNRESOLVED;
    }

    /** Independent property votes. Ties and missing features abstain. */
    public Response suggest(Input input, Set<Response> allowed) {
        int best = 0;
        Response answer = Response.UNRESOLVED;
        for (Response r : allowed) {
            int score = 0;
            for (int i=0;i<31;i++) if ((input.features & (1<<i)) != 0) score += projection[r.ordinal()][i];
            if (score > best) { best = score; answer = r; }
            else if (score == best) answer = Response.UNRESOLVED;
        }
        return answer;
    }

    /** Only accept contiguous measurements. No interpolation from endpoints or between pressures. */
    public WorldWeights with(List<Input> observations, Response verdict) {
        if (observations.isEmpty() || verdict == Response.UNRESOLVED) throw new IllegalArgumentException();
        Input first = observations.getFirst();
        for (int i=0; i<observations.size(); i++)
            if (!observations.get(i).equals(first.at(first.degree + i)))
                throw new IllegalArgumentException("Unobserved interval or changed context");
        int high = observations.getLast().degree, out = 1<<verdict.ordinal();
        byte[] w = first.encode();
        for (Unit prior : units) {
            if (prior.high < first.degree || prior.low > high || !Arrays.equals(w, prior.weights)) continue;
            if (prior.outputs != out) throw new IllegalArgumentException("Conflicting ruling");
            if (prior.low <= first.degree && high <= prior.high) return this;
        }
        if (size() >= LIMIT) throw new IllegalStateException("World material capacity reached");
        List<Unit> next = new ArrayList<>(units);
        next.add(new Unit(w, first.degree, high, out, first.features));
        return new WorldWeights(next);
    }
    public WorldWeights without(int index) {
        List<Unit> next = new ArrayList<>(units);
        next.remove(index);
        return new WorldWeights(next);
    }

    /** Serialize detector, output and suggestion weights without an answer dictionary. */
    public byte[] save() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(FORMAT);
            out.writeInt(size());
            for (Unit u : units) {
                out.writeShort(u.weights.length);
                out.write(u.weights);
                out.writeShort(u.low);
                out.writeShort(u.high);
                out.writeInt(u.outputs);
                out.writeInt(u.activeFeatures);
            }
            CRC32 sum = new CRC32();
            sum.update(bytes.toByteArray());
            out.writeInt((int)sum.getValue());
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static WorldWeights load(byte[] bytes) throws IOException {
        if (bytes.length < 12 || bytes.length > 600000) throw new IOException("Invalid weight file length");
        CRC32 sum = new CRC32();
        sum.update(bytes,0,bytes.length-4);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        int format = in.readInt(), count = in.readInt();
        if (format != FORMAT || count < 0 || count > LIMIT) throw new IOException("Invalid material model");
        List<Unit> units = new ArrayList<>();
        for (int i=0;i<count;i++) {
            int length = in.readUnsignedShort();
            if (length < 3 || length > 523) throw new IOException("Invalid detector dimensions");
            byte[] weights = new byte[length];
            in.readFully(weights);
            int low = in.readShort(), high = in.readShort(), outputs = in.readInt(), mask = in.readInt();
            if (low < -273 || high > 10000 || low > high || mask < 0 || Integer.bitCount(outputs)!=1
                    || outputs < 2 || outputs >= (1<<Response.values().length)) throw new IOException("Invalid weights");
            units.add(new Unit(weights, low, high, outputs, mask));
        }
        if (in.readInt() != (int)sum.getValue() || in.available()!=0) throw new IOException("Damaged world weights");
        return new WorldWeights(units);
    }
}
