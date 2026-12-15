package com.cybersicilian.exile.rules.skald;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Skald's patches in Java (docs/quest-script.md § Patches, #1722 P5): localized changes to a package for a context,
 * resolved without regard to the order they are given in. It is {@code tools/skald/src/core/patch.ts} again, for
 * the patches a datapack or a world carries, which the game applies when it loads them. For each key (a part's
 * field, or a part's being there at all) the most specific context wins (L8); two different values at the same
 * level are a conflict, which stops the load and names both places. The content hash of the result is left as the
 * base's with {@code +patched} after it: the hash proper is the compiler's to compute.
 */
public final class SkaldPatches {
    private SkaldPatches() {
    }

    /** Contexts, lowest to highest: a patch for a later one wins over a patch for an earlier one. */
    public static final List<String> CONTEXTS = List.of("package", "datapack", "ring", "culture", "realm", "house",
            "server", "world");

    /** A patch and the file it came from, for messages. */
    public record Source(String file, SkaldIr.Patch patch) {
    }

    public record Problem(String file, int line, String message) {
    }

    /** The package with the patches applied (empty when a problem stopped it), the problems, and what applied. */
    public record Resolved(Optional<SkaldIr.Package> ir, List<Problem> problems, List<String> applied) {
    }

    private static final class Refused extends RuntimeException {
        final int line;

        Refused(int line, String message) {
            super(message);
            this.line = line;
        }
    }

    private static int[] numbers(String v) {
        String[] parts = v.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i]);
        return out;
    }

    private static int compareVersions(String a, String b) {
        int[] x = numbers(a);
        int[] y = numbers(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? x[i] : 0) - (i < y.length ? y[i] : 0);
            if (d != 0) return d;
        }
        return 0;
    }

    /** {@code 1.0} is that version; {@code 1.*} any with that prefix; {@code >=1.0} that or later; {@code 1.0-1.4} a range. */
    public static boolean versionFits(String range, String version) {
        if (range.endsWith(".*")) {
            return version.equals(range.substring(0, range.length() - 2))
                    || version.startsWith(range.substring(0, range.length() - 1));
        }
        if (range.startsWith(">=")) return compareVersions(version, range.substring(2)) >= 0;
        int dash = range.indexOf('-');
        if (dash > 0) {
            return compareVersions(version, range.substring(0, dash)) >= 0
                    && compareVersions(version, range.substring(dash + 1)) <= 0;
        }
        return compareVersions(version, range) == 0;
    }

    /** Whether a patch is for this package in this context. A value of {@code *} is for every value of its kind. */
    public static boolean applies(SkaldIr.Package base, SkaldIr.Patch patch, Map<String, String> context) {
        if (!patch.target().equals(base.name()) || !versionFits(patch.version(), base.version())) return false;
        if (patch.context().kind().equals("package")) return true;
        String here = context.get(patch.context().kind());
        return here != null && (patch.context().value().equals("*") || patch.context().value().equals(here));
    }

    private record Claim(String key, SkaldIr.Op op, String file, int level) {
        String value() {
            return op.value().orElse("");
        }
    }

    /** The package as lists a patch can change; built back into records at the end. */
    private static final class Draft {
        final SkaldIr.Package base;
        final List<SkaldIr.Step> steps;
        final List<SkaldIr.EndingRow> endings;
        final List<SkaldIr.Quest> quests;
        final List<SkaldIr.Trigger> triggers;

        Draft(SkaldIr.Package p) {
            base = p;
            steps = new ArrayList<>(p.steps());
            endings = new ArrayList<>(p.endings());
            quests = new ArrayList<>(p.quests());
            triggers = new ArrayList<>(p.triggers());
        }
    }

    /**
     * Applies every patch that is for this package in this context. The result does not depend on the order of
     * {@code patches}. The caller holds the result to the package checks the compiler ran on the base (L7): a pack
     * ships patches the compiler already resolved and checked; a patch loaded in play is refused when the result has
     * fewer than two roads always offered in some quest ({@link #holds}).
     */
    public static Resolved resolve(SkaldIr.Package base, List<Source> patches, Map<String, String> context) {
        List<Problem> problems = new ArrayList<>();
        List<Claim> claims = new ArrayList<>();
        List<Source> applied = new ArrayList<>();
        for (Source s : patches) {
            int level = CONTEXTS.indexOf(s.patch().context().kind());
            if (level < 0) {
                problems.add(new Problem(s.file(), 1, "`" + s.patch().context().kind()
                        + "` is no context; a patch is for one of: " + String.join(", ", CONTEXTS)));
                continue;
            }
            if (!applies(base, s.patch(), context)) continue;
            applied.add(s);
            for (SkaldIr.Op op : s.patch().ops()) {
                claims.add(new Claim(op.op().equals("disable") ? op.path() + "/@off" : op.path(), op, s.file(), level));
            }
        }
        Map<String, List<Claim>> byKey = new TreeMap<>();
        for (Claim c : claims) byKey.computeIfAbsent(c.key(), k -> new ArrayList<>()).add(c);
        List<Claim> winners = new ArrayList<>();
        for (Map.Entry<String, List<Claim>> e : byKey.entrySet()) {
            int top = e.getValue().stream().mapToInt(Claim::level).max().orElse(0);
            List<Claim> best = e.getValue().stream().filter(c -> c.level() == top)
                    .sorted(Comparator.comparing(Claim::file).thenComparingInt(c -> c.op().line())).toList();
            Claim first = best.get(0);
            Optional<Claim> other = best.stream().filter(c -> !c.value().equals(first.value())).findFirst();
            if (other.isPresent()) {
                Claim o = other.get();
                problems.add(new Problem(o.file(), o.op().line(), "conflict on `" + e.getKey().replace("/@off", "")
                        + "`: `" + first.op().value().orElse("disable") + "` at " + first.file() + ":"
                        + first.op().line() + " and `" + o.op().value().orElse("disable") + "` here, both for "
                        + CONTEXTS.get(top) + "; a tie is not broken silently"));
                continue;
            }
            winners.add(first);
        }
        if (!problems.isEmpty()) return new Resolved(Optional.empty(), problems, List.of());

        Draft d = new Draft(base);
        Set<String> off = new LinkedHashSet<>();
        for (Claim c : winners) {
            try {
                if (c.op().op().equals("disable")) {
                    if (!base.parts().containsKey(c.op().path())) {
                        throw new Refused(c.op().line(), "`" + c.op().path() + "` is no part of " + base.name() + " "
                                + base.version());
                    }
                    off.add(c.op().path());
                } else {
                    set(d, c.op().path(), c.value(), c.op().line());
                }
            } catch (Refused r) {
                problems.add(new Problem(c.file(), r.line, r.getMessage()));
            }
        }
        if (!problems.isEmpty()) return new Resolved(Optional.empty(), problems, List.of());
        SkaldIr.Package out = winners.isEmpty() ? base : without(d, off);
        List<String> files = applied.stream()
                .sorted(Comparator.comparingInt((Source s) -> CONTEXTS.indexOf(s.patch().context().kind()))
                        .thenComparing(Source::file)).map(Source::file).toList();
        return new Resolved(Optional.of(out), problems, files);
    }

    private static final Pattern WORDS = Pattern.compile("[a-z_]+(,[a-z_]+)*");
    private static final Pattern LIMIT = Pattern.compile("(\\d+)/([a-z]+)");
    private static final Pattern DURATION = Pattern.compile("(\\d+)([dw])");

    private static List<String> words(String field, String value, int line) {
        if (!WORDS.matcher(value).matches()) {
            throw new Refused(line, "`" + field + "` takes words joined by commas, as `tender,eerie`, not `" + value + "`");
        }
        return List.of(value.split(","));
    }

    private static List<String> with(List<String> args, int at, String value) {
        List<String> out = new ArrayList<>(args);
        out.set(at, value);
        return out;
    }

    /** Sets one field of one part. The field is the path's last name; the part is what comes before it. */
    private static void set(Draft d, String path, String value, int line) {
        int cut = path.lastIndexOf('/');
        String partPath = cut < 0 ? "" : path.substring(0, cut);
        String field = path.substring(cut + 1);
        SkaldIr.Part part = d.base.parts().get(partPath);
        if (part == null) {
            throw new Refused(line, "`" + partPath + "` is no part of " + d.base.name() + " " + d.base.version()
                    + "; a patch to a part that is gone is an error");
        }
        switch (part.table()) {
            case "steps" -> {
                SkaldIr.Step s = d.steps.get(part.id());
                int to = SkaldRun.cueTo(s.args());
                int at = s.kind().equals("cue") ? (field.equals("to") ? to : field.equals("key") ? to + 1 : -1)
                        : s.kind().equals("goal") && field.equals("target") ? 1 : -1;
                if (at < 0 || at >= s.args().size()) throw noField(partPath, field, line,
                        s.kind().equals("cue") ? "to, key" : s.kind().equals("goal") ? "target" : "none a patch may set");
                d.steps.set(part.id(), new SkaldIr.Step(s.id(), s.path(), s.kind(), with(s.args(), at, value), s.when(),
                        s.line()));
            }
            case "quests" -> {
                SkaldIr.Quest q = d.quests.get(part.id());
                List<String> tones = q.tones();
                List<String> tenors = q.tenors();
                Optional<Integer> lapse = q.lapseDays();
                if (partPath.endsWith("/lapse")) {
                    if (!field.equals("after")) throw noField(partPath, field, line, "after");
                    Matcher m = DURATION.matcher(value);
                    if (!m.matches()) throw new Refused(line, "`" + value + "` is not a duration like 12d or 2w");
                    lapse = Optional.of(Integer.parseInt(m.group(1)) * (m.group(2).equals("w") ? 7 : 1));
                } else if (field.equals("tone")) {
                    tones = words(field, value, line);
                } else if (field.equals("tenor")) {
                    tenors = words(field, value, line);
                } else {
                    throw noField(partPath, field, line, "tone, tenor");
                }
                d.quests.set(part.id(), new SkaldIr.Quest(q.id(), q.path(), q.name(), q.on(), tones, tenors,
                        q.variantOf(), q.cast(), q.beats(), q.endings(), lapse, q.flow(), q.line()));
            }
            case "endings" -> {
                SkaldIr.EndingRow e = d.endings.get(part.id());
                if (!field.equals("for")) throw noField(partPath, field, line, "for");
                d.endings.set(part.id(), new SkaldIr.EndingRow(e.id(), e.path(), e.name(), words(field, value, line),
                        e.when(), e.steps(), e.line()));
            }
            case "triggers" -> {
                SkaldIr.Trigger t = d.triggers.get(part.id());
                if (!field.equals("limit")) throw noField(partPath, field, line, "limit");
                Matcher m = LIMIT.matcher(value);
                SkaldIr.Limit limit;
                if (value.equals("once")) {
                    limit = new SkaldIr.Limit(Optional.empty(), 1, Optional.empty());
                } else if (m.matches() && Integer.parseInt(m.group(1)) >= 1 && SkaldRun.PERIODS.containsKey(m.group(2))) {
                    limit = new SkaldIr.Limit(t.limit().flatMap(SkaldIr.Limit::scope), Integer.parseInt(m.group(1)),
                            Optional.of(m.group(2)));
                } else {
                    throw new Refused(line, "`limit` takes `once` or `<count>/<period>`, as `1/year`, not `" + value + "`");
                }
                d.triggers.set(part.id(), new SkaldIr.Trigger(t.id(), t.path(), t.name(), t.on(), t.when(),
                        Optional.of(limit), t.steps(), t.line()));
            }
            default -> throw noField(partPath, field, line, "none a patch may set");
        }
    }

    private static Refused noField(String part, String field, int line, String fields) {
        return new Refused(line, "`" + part + "` has no field `" + field + "`; it has: " + fields);
    }

    /** Rebuilds the package from the draft, leaving out the named parts and renumbering every table. */
    private static SkaldIr.Package without(Draft d, Set<String> off) {
        SkaldIr.Package ir = d.base;
        List<SkaldIr.FactRow> facts = new ArrayList<>();
        List<SkaldIr.CondRow> conds = new ArrayList<>();
        List<SkaldIr.Step> steps = new ArrayList<>();
        List<SkaldIr.BeatRow> beats = new ArrayList<>();
        List<SkaldIr.EndingRow> endings = new ArrayList<>();
        List<SkaldIr.Quest> quests = new ArrayList<>();
        List<SkaldIr.Trigger> triggers = new ArrayList<>();
        Map<Integer, Integer> factMap = new HashMap<>();
        Map<Integer, Integer> condMap = new HashMap<>();

        final class Keep {
            boolean gone(String path) {
                for (String o : off) if (path.equals(o) || path.startsWith(o + "/")) return true;
                return false;
            }

            int fact(int id) {
                Integer known = factMap.get(id);
                if (known != null) return known;
                SkaldIr.FactRow row = ir.facts().get(id);
                int to = facts.size();
                facts.add(new SkaldIr.FactRow(to, row.words(), row.cmp(), row.value()));
                factMap.put(id, to);
                return to;
            }

            SkaldIr.Cond renumber(SkaldIr.Cond c) {
                return switch (c) {
                    case SkaldIr.Cond.Fact x -> new SkaldIr.Cond.Fact(fact(x.id()));
                    case SkaldIr.Cond.Not x -> new SkaldIr.Cond.Not(renumber(x.c()));
                    case SkaldIr.Cond.All x -> {
                        SkaldIr.Cond a = renumber(x.a());
                        yield new SkaldIr.Cond.All(a, renumber(x.b()));
                    }
                    case SkaldIr.Cond.Any x -> {
                        SkaldIr.Cond a = renumber(x.a());
                        yield new SkaldIr.Cond.Any(a, renumber(x.b()));
                    }
                };
            }

            Optional<Integer> cond(Optional<Integer> id) {
                if (id.isEmpty()) return id;
                Integer known = condMap.get(id.get());
                if (known != null) return Optional.of(known);
                SkaldIr.CondRow row = ir.conds().get(id.get());
                int to = conds.size();
                // Take the row's place before its facts are numbered, as the compiler's pass does.
                conds.add(null);
                conds.set(to, new SkaldIr.CondRow(to, renumber(row.cond()), row.line()));
                condMap.put(id.get(), to);
                return Optional.of(to);
            }

            List<Integer> steps(List<Integer> ids) {
                List<Integer> out = new ArrayList<>();
                for (int id : ids) {
                    SkaldIr.Step s = d.steps.get(id);
                    if (gone(s.path())) continue;
                    int to = steps.size();
                    steps.add(null);
                    steps.set(to, new SkaldIr.Step(to, s.path(), s.kind(), s.args(), cond(s.when()), s.line()));
                    out.add(to);
                }
                return out;
            }
        }
        Keep keep = new Keep();
        for (SkaldIr.Quest q : d.quests) {
            if (keep.gone(q.path())) continue;
            List<Integer> itsBeats = new ArrayList<>();
            for (int b : q.beats()) {
                SkaldIr.BeatRow beat = ir.beats().get(b);
                if (keep.gone(beat.path())) continue;
                int to = beats.size();
                beats.add(null);
                beats.set(to, new SkaldIr.BeatRow(to, beat.path(), beat.name(), keep.steps(beat.steps()), beat.line()));
                itsBeats.add(to);
            }
            List<Integer> itsEndings = new ArrayList<>();
            for (int e : q.endings()) {
                SkaldIr.EndingRow ending = d.endings.get(e);
                if (keep.gone(ending.path())) continue;
                int to = endings.size();
                endings.add(null);
                Optional<Integer> when = keep.cond(ending.when());
                endings.set(to, new SkaldIr.EndingRow(to, ending.path(), ending.name(), ending.tenors(), when,
                        keep.steps(ending.steps()), ending.line()));
                itsEndings.add(to);
            }
            Optional<Integer> lapse = keep.gone(q.path() + "/lapse") ? Optional.empty() : q.lapseDays();
            quests.add(new SkaldIr.Quest(quests.size(), q.path(), q.name(), q.on(), q.tones(), q.tenors(), q.variantOf(),
                    q.cast(), itsBeats, itsEndings, lapse, SkaldEval.flowOf(itsBeats, itsEndings), q.line()));
        }
        for (SkaldIr.Trigger t : d.triggers) {
            if (keep.gone(t.path())) continue;
            Optional<Integer> when = keep.cond(t.when());
            triggers.add(new SkaldIr.Trigger(triggers.size(), t.path(), t.name(), t.on(), when, t.limit(),
                    keep.steps(t.steps()), t.line()));
        }
        Map<String, SkaldIr.Part> parts = new LinkedHashMap<>();
        Map<String, SkaldIr.Part> now = new HashMap<>();
        for (SkaldIr.Quest q : quests) {
            now.put(q.path(), new SkaldIr.Part("quests", q.id()));
            if (q.lapseDays().isPresent()) now.put(q.path() + "/lapse", new SkaldIr.Part("quests", q.id()));
        }
        for (SkaldIr.BeatRow b : beats) now.put(b.path(), new SkaldIr.Part("beats", b.id()));
        for (SkaldIr.EndingRow e : endings) now.put(e.path(), new SkaldIr.Part("endings", e.id()));
        for (SkaldIr.Step s : steps) now.put(s.path(), new SkaldIr.Part("steps", s.id()));
        for (SkaldIr.Trigger t : triggers) now.put(t.path(), new SkaldIr.Part("triggers", t.id()));
        for (String path : ir.parts().keySet()) if (now.containsKey(path)) parts.put(path, now.get(path));
        return new SkaldIr.Package(ir.schema(), ir.name(), ir.version(), ir.uses(), facts, conds, steps, beats, endings,
                quests, triggers, parts, ir.hash() + "+patched");
    }

    /**
     * The least a patched package must still hold before play uses it (L7's floor; the compiler's full checks ran on
     * what the pack ships): every quest has a beat, lapses, and offers two roads that are always open in every tenor
     * it declares. Returns what fails, a line each; empty when it holds.
     */
    public static List<String> holds(SkaldIr.Package ir) {
        List<String> bad = new ArrayList<>();
        for (SkaldIr.Quest q : ir.quests()) {
            if (q.beats().isEmpty()) bad.add("quest " + q.name() + " has no beat");
            if (q.lapseDays().isEmpty()) bad.add("quest " + q.name() + " never lapses");
            List<String> tenors = q.tenors().isEmpty() ? List.of("") : q.tenors();
            for (String t : tenors) {
                long open = q.endings().stream().map(ir.endings()::get)
                        .filter(e -> e.when().isEmpty() && (e.tenors().isEmpty() || e.tenors().contains(t))).count();
                if (open < 2) {
                    bad.add("quest " + q.name() + (t.isEmpty() ? "" : " in tenor " + t) + " leaves " + open
                            + " road(s) always open; it needs two");
                }
            }
        }
        for (SkaldIr.Trigger t : ir.triggers()) if (t.limit().isEmpty()) bad.add("trigger " + t.name() + " has no limit");
        return bad;
    }
}
