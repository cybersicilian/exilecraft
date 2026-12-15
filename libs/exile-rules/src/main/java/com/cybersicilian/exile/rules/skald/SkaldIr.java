package com.cybersicilian.exile.rules.skald;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Skald's IR in Java (docs/quest-script.md, #1970): the records of {@code tools/skald/src/core/ir.ts}, schema
 * {@code skald.ir/0}, read from and written to the IR JSON the compiler builds ({@code bun src/cli.ts build}). The
 * records go through {@link Tree}; this class only bridges the two spellings: the IR tags a variant with {@code "$"}
 * where Tree writes {@code "@type"}, and writes {@code parts} as an object where Tree writes a map as pairs.
 *
 * <p>Reading and writing back gives the same JSON value, with one freedom: {@code parts} comes back in path order
 * (it is a map; the content hash sorts keys, so the hash does not move).
 */
public final class SkaldIr {
    public static final String SCHEMA = "skald.ir/0";
    private static final String TAG = "$";
    private static final String TREE_TAG = "@type";
    private static final String PARTS = "parts";

    private SkaldIr() {
    }

    /** An IR file: a package of quests and triggers, or a patch on one. */
    public sealed interface File permits Package, Patch {
        String schema();

        String hash();
    }

    /** A condition over facts, as Curve's {@code Cond}: three-valued, a gate opens only on yes. */
    public sealed interface Cond {
        record Fact(int id) implements Cond {
        }

        record Not(Cond c) implements Cond {
        }

        record All(Cond a, Cond b) implements Cond {
        }

        record Any(Cond a, Cond b) implements Cond {
        }
    }

    /** A quest's shape, as Curve's {@code Flow}: beats in order, then a choice over endings, or a lapse. */
    public sealed interface Flow {
        record Ending(int id) implements Flow {
        }

        record Lapse() implements Flow {
        }

        record Beat(int id, Flow next) implements Flow {
        }

        record Choice(Flow left, Flow right) implements Flow {
        }
    }

    /** A fact the runtime is asked about: its words, and a comparison when it has one. */
    public record FactRow(int id, List<String> words, Optional<String> cmp, Optional<String> value) {
    }

    public record CondRow(int id, Cond cond, int line) {
    }

    /** A goal, cue, deed or reward; {@code when} is a row of the conditions table. */
    public record Step(int id, String path, String kind, List<String> args, Optional<Integer> when, int line) {
    }

    public record BeatRow(int id, String path, String name, List<Integer> steps, int line) {
    }

    /** A road out of the choice. */
    public record EndingRow(int id, String path, String name, List<String> tenors, Optional<Integer> when,
                            List<Integer> steps, int line) {
    }

    public record Role(String name, String source, boolean optional) {
    }

    public record Quest(int id, String path, String name, List<String> on, List<String> tones, List<String> tenors,
                        Optional<String> variantOf, List<Role> cast, List<Integer> beats, List<Integer> endings, Optional<Integer> lapseDays,
                        Flow flow, int line) {
    }

    /** How often a trigger may fire: a count per period, per scope; {@code per} empty means once. */
    public record Limit(Optional<String> scope, int count, Optional<String> per) {
    }

    public record Trigger(int id, String path, String name, List<String> on, Optional<Integer> when,
                          Optional<Limit> limit, List<Integer> steps, int line) {
    }

    /** Where a named part lives: its table and its row. */
    public record Part(String table, int id) {
    }

    public record Package(String schema, String name, String version, List<String> uses, List<FactRow> facts,
                          List<CondRow> conds, List<Step> steps, List<BeatRow> beats, List<EndingRow> endings,
                          List<Quest> quests, List<Trigger> triggers, Map<String, Part> parts, String hash)
            implements File {
    }

    public record Context(String kind, String value) {
    }

    /** One change a patch makes: {@code set} a part's field to a value, or {@code disable} a part. */
    public record Op(int line, String op, String path, Optional<String> value) {
    }

    public record Patch(String schema, String target, String version, Context context, List<Op> ops, String hash)
            implements File {
    }

    /**
     * Reads an IR file from its JSON text.
     *
     * @throws IllegalArgumentException when the text is not JSON, is not an IR file, or is of another schema
     */
    public static File read(String json) {
        return fromJsonTree(Json.parse(json));
    }

    /** Reads an IR file from parsed JSON (maps, lists, strings, numbers, booleans, null). */
    public static File fromJsonTree(Object json) {
        if (!(json instanceof Map<?, ?> root)) throw new IllegalArgumentException("an IR file is a JSON object");
        Object tag = root.get(TAG);
        if (!"package".equals(tag) && !"patch".equals(tag)) {
            throw new IllegalArgumentException("an IR file's \"$\" is \"package\" or \"patch\", not " + tag);
        }
        if (!SCHEMA.equals(root.get("schema"))) {
            throw new IllegalArgumentException("IR schema " + root.get("schema") + ", not " + SCHEMA);
        }
        return (File) Tree.decode(toTree(json, true), File.class);
    }

    /** The IR file as parsed JSON, in the compiler's spelling. */
    public static Object toJsonTree(File file) {
        return fromTree(Tree.encode(file), true);
    }

    /** The IR file as JSON text. */
    public static String write(File file) {
        return Json.write(toJsonTree(file));
    }

    /** The IR's JSON into Tree's form: {@code "$"} becomes {@code "@type"}, and the root's {@code parts} pairs. */
    private static Object toTree(Object v, boolean root) {
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object x : l) out.add(toTree(x, false));
            return out;
        }
        if (!(v instanceof Map<?, ?> m)) return v;
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : m.entrySet()) {
            String key = (String) e.getKey();
            if (key.equals(TAG)) {
                out.put(TREE_TAG, capital((String) e.getValue(), true));
            } else if (root && key.equals(PARTS) && e.getValue() instanceof Map<?, ?> parts) {
                List<Object> pairs = new ArrayList<>(parts.size());
                for (Map.Entry<?, ?> p : parts.entrySet()) pairs.add(Arrays.asList(p.getKey(), toTree(p.getValue(), false)));
                out.put(key, pairs);
            } else {
                out.put(key, toTree(e.getValue(), false));
            }
        }
        return out;
    }

    /** Tree's form back into the IR's JSON. Only the root's tag is lower case ({@code package}, {@code patch}). */
    private static Object fromTree(Object v, boolean root) {
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object x : l) out.add(fromTree(x, false));
            return out;
        }
        if (!(v instanceof Map<?, ?> m)) return v;
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : m.entrySet()) {
            String key = (String) e.getKey();
            if (key.equals(TREE_TAG)) {
                out.put(TAG, root ? capital((String) e.getValue(), false) : e.getValue());
            } else if (root && key.equals(PARTS) && e.getValue() instanceof List<?> pairs) {
                Map<String, Object> parts = new LinkedHashMap<>();
                for (Object p : pairs) {
                    List<?> kv = (List<?>) p;
                    parts.put((String) kv.get(0), fromTree(kv.get(1), false));
                }
                out.put(key, parts);
            } else {
                out.put(key, fromTree(e.getValue(), false));
            }
        }
        return out;
    }

    private static String capital(String s, boolean upper) {
        if (s.isEmpty()) return s;
        char first = upper ? Character.toUpperCase(s.charAt(0)) : Character.toLowerCase(s.charAt(0));
        return first + s.substring(1);
    }
}
