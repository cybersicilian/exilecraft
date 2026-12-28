package com.cybersicilian.exile_core.client.optional;

import com.cybersicilian.exile_core.client.perf.PackedMap;
import com.google.common.collect.ForwardingMap;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import punchy.config.PunchyTuningConfig.Data;
import punchy.config.PunchyTuningConfig.Pose;
import punchy.config.PunchyTuningConfig.SideSet;
import punchy.config.PunchyTuningConfig.SpecificEntry;

/** Private Punchy 3.2c profile snapshots. Live animation and editor entries stay independent. */
public final class PunchyExportSnapshot {
    private PunchyExportSnapshot() {}

    private static final TypeToken<Map<String, SpecificEntry>> ITEMS = new TypeToken<>() {};
    private static final Gson HEADER = new GsonBuilder().addSerializationExclusionStrategy(new ExclusionStrategy() {
        @Override public boolean shouldSkipClass(Class<?> type) { return false; }
        @Override public boolean shouldSkipField(FieldAttributes f) {
            return f.getDeclaringClass() == Data.class && f.getName().equals("itemSpecific");
        }
    }).create();
    // Punchy 3.2c creates a plain Gson with pretty printing. Omit whitespace for this in-memory copy.
    private static final Gson DATA = new Gson();

    public static Data copy(Data source) throws IOException {
        Data copy = DATA.fromJson(HEADER.toJsonTree(source), Data.class);
        // Serialization is read-only. Avoid expanding the initial capture to make its export copy.
        copy.itemSpecific = source.itemSpecific instanceof Capture capture
                ? capture.export() : new PackedMap<>(DATA, ITEMS, source.itemSpecific);
        return copy;
    }

    /** Only for 3.2c's read-only comparisons and export encoder. Never expose templates to editors. */
    public static Map<String, SpecificEntry> forComparison(Map<String, SpecificEntry> items) {
        return items instanceof Capture c ? c.items : items;
    }

    public static Data packCapture(Data data) {
        if (data != null && data.itemSpecific instanceof HashMap<?, ?> && data.itemSpecific.size() >= 1024
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.punchySnapshots", "true"))) {
            var capture = new Capture(data.itemSpecific);
            if (!capture.shared.isEmpty()) data.itemSpecific = capture;
        }
        return data;
    }

    // Only captureSpecificCurrent creates these entries. Match the kinds, transform pairs and
    // captured booleans. Leave custom selectors and extended payloads untouched.
    private static boolean plain(SpecificEntry e) {
        return e != null && e.getClass() == SpecificEntry.class
                && e.customModelData == null && e.renamed == null && e.model == null && e.physics == null
                && e.disableMiningAnimation == null && e.disableMiningSounds == null && e.disableMaceFallAnimation == null
                && e.disableFallArmAnimation == null && e.disableFallOnWater == null && e.disableFlyAnimation == null
                && e.animation == null && e.customAnimation == null && e.customItemAnimations == null
                && e.disableWalkOnWater == null && e.disableDryOut == null && e.disableSwiming == null
                && e.particleEmitters == null && e.particle == null && e.particles == null && e.particleEffects == null
                && e.particleEmission == null && e.betterCombat == null && e.bonePhysics == null
                && e.enchantmentVariants == null && e.requires_mods == null;
    }

    private record Transform(float scale, float x, float y, float z, float rx, float ry, float rz,
                             float px, float py, float pz, String physics, Boolean tilt, Boolean arm,
                             Boolean trigger, Boolean left, Boolean right) {
        static Transform of(Pose p) {
            return p == null ? null : new Transform(p.scale, p.offX, p.offY, p.offZ, p.rotX, p.rotY, p.rotZ,
                    p.pivotX, p.pivotY, p.pivotZ, p.physics, p.disableSprintLateralTilt, p.keepArmTuning,
                    p.keepTriggerArmTuning, p.keepArmTuningL, p.keepArmTuningR);
        }

        boolean finite() {
            return Float.isFinite(scale) && Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z)
                    && Float.isFinite(rx) && Float.isFinite(ry) && Float.isFinite(rz)
                    && Float.isFinite(px) && Float.isFinite(py) && Float.isFinite(pz);
        }

        Pose pose() {
            Pose p = new Pose(scale, x, y, z, rx, ry, rz, px, py, pz, physics);
            p.disableSprintLateralTilt = tilt;
            p.keepArmTuning = arm;
            p.keepTriggerArmTuning = trigger;
            p.keepArmTuningL = left;
            p.keepArmTuningR = right;
            return p;
        }
    }

    private record Sides(Transform left, Transform right) {
        static Sides of(SideSet s) {
            return s == null ? null : new Sides(Transform.of(s.left), Transform.of(s.right));
        }

        boolean finite() {
            return (left == null || left.finite()) && (right == null || right.finite());
        }

        SideSet make() {
            var set = new SideSet();
            if (left != null) set.left = left.pose();
            if (right != null) set.right = right.pose();
            return set;
        }
    }

    private record Rule(String kind, String armKind, Sides item, Sides arm, Boolean tilt,
                        Boolean keep, Boolean trigger, Boolean left, Boolean right) {
        Rule(SpecificEntry e) {
            this(e.kind, e.armKind, Sides.of(e.transforms), Sides.of(e.armTransforms), e.disableSprintLateralTilt,
                    e.keepArmTuning, e.keepTriggerArmTuning, e.keepArmTuningL, e.keepArmTuningR);
        }

        SpecificEntry make() {
            var e = new SpecificEntry();
            e.kind = kind;
            e.armKind = armKind;
            e.disableSprintLateralTilt = tilt;
            e.keepArmTuning = keep;
            e.keepTriggerArmTuning = trigger;
            e.keepArmTuningL = left;
            e.keepArmTuningR = right;
            if (item != null) e.transforms = item.make();
            if (arm != null) e.armTransforms = arm.make();
            return e;
        }
    }

    // Only entries known to repeat in this privately owned snapshot qualify. The
    // key order, omission of null fields and the compressed format stay with Gson.
    private static final class ExportRows extends TypeAdapter<SpecificEntry> {
        private static final TypeAdapter<SpecificEntry> ORIGINAL = DATA.getAdapter(SpecificEntry.class);
        private IdentityHashMap<SpecificEntry, String> encoded = new IdentityHashMap<>();
        private int budget = 512 * 1024;

        ExportRows(Map<SpecificEntry, Rule> shared) {
            for (var row : shared.keySet()) encoded.put(row, "");
        }

        @Override public void write(JsonWriter out, SpecificEntry row) throws IOException {
            if (row != null && row.getClass() != SpecificEntry.class) {
                DATA.toJson(row, row.getClass(), out);
                return;
            }
            String json = encoded == null ? null : encoded.get(row);
            if (json == null || (json.isEmpty() && budget <= 0)) {
                ORIGINAL.write(out, row);
                return;
            }
            if (json.isEmpty()) {
                json = DATA.toJson(row, SpecificEntry.class);
                budget -= json.length();
                if (budget >= 0) encoded.put(row, json);
            }
            out.jsonValue(json);
        }

        @Override public SpecificEntry read(JsonReader in) throws IOException {
            return ORIGINAL.read(in);
        }
    }

    // Index just the immutable names. Keep neither values nor the source map here.
    // The two comparison snapshots frequently have identical keys in encounter order.
    private static final class Names {
        // Keep the name storage below G1's large-object threshold even on small heaps.
        private static final int SHIFT = 18;
        private static final int PAGE = 1 << SHIFT;
        private final byte[][] text;
        private final int[] offsets;
        private final int[] bases;
        private final byte[] buckets;

        private Names(int size, int bytes, int capacity) {
            text = new byte[(bytes + PAGE - 1) >>> SHIFT][];
            for (int i = 0; i < text.length; i++) text[i] = new byte[Math.min(PAGE, bytes - i * PAGE)];
            offsets = new int[size + 1];
            bases = new int[(capacity >>> 4) + 1];
            buckets = new byte[capacity + 1];
        }

        // One absolute row per 16 buckets. At most eight names per bucket means a
        // relative start is at most 15 * 8, which fits even in a signed byte.
        private void mark(int slot, int row) {
            if ((slot & 15) == 0) bases[slot >>> 4] = row;
            buckets[slot] = (byte)(row - bases[slot >>> 4]);
        }

        private int start(int slot) {
            return bases[slot >>> 4] + buckets[slot];
        }

        private int bucket(String key) {
            int h = key.hashCode();
            return (h ^ (h >>> 16)) & (buckets.length - 2);
        }

        private boolean equal(int row, String key) {
            int start = offsets[row];
            if (key == null || key.length() != offsets[row + 1] - start) return false;
            for (int i = 0; i < key.length(); i++)
                if (key.charAt(i) != text[(start + i) >>> SHIFT][(start + i) & (PAGE - 1)]) return false;
            return true;
        }

        private boolean matches(Map<String, ?> items) {
            if (items.size() + 1 != offsets.length) return false;
            int i = 0;
            for (String key : items.keySet()) if (!equal(i++, key)) return false;
            return true;
        }

        // Use the existing iteration order only if hashes form contiguous, short runs.
        // Also replay the exact editor construction before releasing the original table.
        static Names build(Map<String, ?> items) {
            int n = items.size();
            int bytes = 0;
            for (String key : items.keySet()) {
                if (key == null || key.length() > 1024 || (bytes += key.length()) > 16 * 1024 * 1024)
                    return null;
            }
            int capacity = Integer.highestOneBit((4 * n - 1) / 3) << 1;
            Names names = new Names(n, bytes, capacity);
            int i = 0, end = 0, bucket = -1;
            var replay = HashMap.<String, Boolean>newHashMap(n);
            for (String key : items.keySet()) {
                int slot = names.bucket(key);
                if (slot < bucket) return null;
                while (bucket < slot) names.mark(++bucket, i);
                if (i - names.start(slot) >= 8) return null;
                for (int j = 0; j < key.length(); j++) {
                    char c = key.charAt(j);
                    if (c > 127) return null;
                    names.text[end >>> SHIFT][end & (PAGE - 1)] = (byte)c;
                    end++;
                }
                names.offsets[++i] = end;
                replay.put(key, Boolean.TRUE);
            }
            while (bucket < capacity) names.mark(++bucket, n);
            return names.matches(replay) ? names : null;
        }

        private String read(int row) {
            int start = offsets[row], length = offsets[row + 1] - start;
            if (length == 0) return "";
            int page = start >>> SHIFT, index = start & (PAGE - 1);
            if (index + length <= PAGE)
                return new String(text[page], index, length, StandardCharsets.US_ASCII);
            // Names are at most 1,024 bytes. Only one name can straddle a boundary.
            byte[] joined = new byte[length];
            System.arraycopy(text[page], index, joined, 0, PAGE - index);
            System.arraycopy(text[page + 1], 0, joined, PAGE - index, length - (PAGE - index));
            return new String(joined, StandardCharsets.US_ASCII);
        }
    }

    /** Private comparison view. Reading one baseline value allocates nothing. */
    private static final class Snapshot extends AbstractMap<String, SpecificEntry> {
        private static volatile WeakReference<Names> recent = new WeakReference<>(null);
        private final Names keys;
        private final SpecificEntry[] rows;

        private Snapshot(Names keys, Map<String, SpecificEntry> source) {
            this.keys = keys;
            rows = source.values().toArray(SpecificEntry[]::new);
        }

        static Map<String, SpecificEntry> pack(Map<String, SpecificEntry> source) {
            if (source.getClass() != HashMap.class || source.size() > 262144) return source;
            Names keys = recent.get();
            if (keys == null || !keys.matches(source)) {
                keys = Names.build(source);
                if (keys == null) return source;
                recent = new WeakReference<>(keys);
            }
            return new Snapshot(keys, source);
        }

        @Override public int size() { return rows.length; }

        @Override public SpecificEntry get(Object key) {
            if (!(key instanceof String name)) return null;
            int slot = keys.bucket(name);
            for (int i = keys.start(slot), end = keys.start(slot + 1); i < end; i++)
                if (keys.equal(i, name)) return rows[i];
            return null;
        }

        @Override public Set<Entry<String, SpecificEntry>> entrySet() {
            return new AbstractSet<>() {
                @Override public int size() { return rows.length; }
                @Override public Iterator<Entry<String, SpecificEntry>> iterator() {
                    return new Iterator<>() {
                        int next;
                        @Override public boolean hasNext() { return next < rows.length; }
                        @Override public Entry<String, SpecificEntry> next() {
                            if (!hasNext()) throw new NoSuchElementException();
                            return new SimpleImmutableEntry<>(keys.read(next), rows[next++]);
                        }
                    };
                }
            };
        }

        HashMap<String, SpecificEntry> restore() {
            var map = HashMap.<String, SpecificEntry>newHashMap(rows.length);
            for (int i = 0; i < rows.length; i++) map.put(keys.read(i), rows[i]);
            return map;
        }
    }

    // Each capture owns its values. The optional index shares only the immutable key storage.
    // Share only behind this boundary. Before exposing any view or value, restore independent
    // mutable entries in place. Bound the scratch index even for packs with all-unique poses.
    private static final class Capture extends ForwardingMap<String, SpecificEntry> {
        private volatile Map<String, SpecificEntry> items;
        private Map<SpecificEntry, Rule> shared = new IdentityHashMap<>();

        Capture(Map<String, SpecificEntry> items) {
            var templates = new HashMap<Rule, SpecificEntry>();
            items.replaceAll((key, e) -> {
                if (!plain(e)) return e;
                var rule = new Rule(e);
                // Record float equality preserves signed zero, but can merge distinct NaN payloads.
                if (rule.item != null && !rule.item.finite() || rule.arm != null && !rule.arm.finite()) return e;
                var previous = templates.get(rule);
                if (previous != null) {
                    shared.putIfAbsent(previous, rule);
                    return previous;
                }
                if (templates.size() < 4096) templates.put(rule, e);
                return e;
            });
            this.items = !shared.isEmpty() && Boolean.getBoolean("exilecraft.optimize.poseKeys")
                    ? Snapshot.pack(items) : items;
        }

        @Override public int size() { return items.size(); }

        private synchronized PackedMap<SpecificEntry> export() throws IOException {
            if (!(items instanceof Snapshot)) return new PackedMap<>(DATA, ITEMS, items);
            var adapter = new ExportRows(shared);
            try {
                var codec = DATA.newBuilder().registerTypeAdapter(SpecificEntry.class, adapter).create();
                return new PackedMap<>(codec, ITEMS, items);
            } finally {
                // PackedMap keeps its decoder. Let go of every source pose before returning.
                adapter.encoded = null;
            }
        }

        @Override protected synchronized Map<String, SpecificEntry> delegate() {
            if (shared != null) {
                var mutable = items instanceof Snapshot snapshot ? snapshot.restore() : items;
                mutable.replaceAll((key, e) -> {
                    var rule = shared.get(e);
                    return rule == null ? e : rule.make();
                });
                items = mutable;
                shared = null;
            }
            return items;
        }
    }
}
