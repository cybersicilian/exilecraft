package com.cybersicilian.exile_core.client.optional;

import com.cybersicilian.exile_core.client.perf.PackedMap;
import com.google.common.collect.ForwardingMap;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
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
        copy.itemSpecific = new PackedMap<>(DATA, ITEMS, forComparison(source.itemSpecific));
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

    // The captured HashMap is exclusively owned and retains the original iteration order.
    // Share only behind this boundary. Before exposing any view or value, restore independent
    // mutable entries in place. Bound the scratch index even for packs with all-unique poses.
    private static final class Capture extends ForwardingMap<String, SpecificEntry> {
        private final Map<String, SpecificEntry> items;
        private Map<SpecificEntry, Rule> shared = new IdentityHashMap<>();

        Capture(Map<String, SpecificEntry> items) {
            this.items = items;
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
        }

        @Override public int size() { return items.size(); }

        @Override protected synchronized Map<String, SpecificEntry> delegate() {
            if (shared != null) {
                items.replaceAll((key, e) -> {
                    var rule = shared.get(e);
                    return rule == null ? e : rule.make();
                });
                shared = null;
            }
            return items;
        }
    }
}
