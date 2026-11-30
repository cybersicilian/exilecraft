package com.cybersicilian.exile.rules.leads;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Every loaded chapter and lead, and the rules that move a player's {@link LeadProgress}: counting steps, writing
 * leads in, closing them and their chapters. The game side feeds it events ({@link #tally}) and world readings
 * ({@link #read}) and acts on the {@link Event}s it returns (a quill scratch, notes, flags, items).
 *
 * <p>Steps are counted for every lead that is not closed, open or not yet written in, so a player who runs ahead
 * (twists cordage before the cordage lead exists) finds that step already ticked when the lead is written, and the
 * lead may close the moment it opens. Nothing is ever stuck behind the order the book expected.
 */
public final class LeadBook {
    /** What a change did, for the game side to show. */
    public enum Type { OPENED, STEP, CLOSED, CHAPTER_CLOSED }

    /** One change. {@code step} is the step index for {@link Type#STEP}, else -1. */
    public record Event(Type type, String lead, int step, String chapter) {}

    private final Map<String, Chapter> chapters = new LinkedHashMap<>();
    private final Map<String, Lead> leads = new LinkedHashMap<>();
    private final Map<String, List<Lead>> byChapter = new LinkedHashMap<>();
    private final List<String> problems = new ArrayList<>();

    public LeadBook(Collection<Chapter> chapterList, Collection<Lead> leadList) {
        List<Chapter> cs = new ArrayList<>(chapterList);
        cs.sort(Comparator.comparingInt(Chapter::act).thenComparing(Chapter::id));
        for (Chapter c : cs) {
            chapters.put(c.id(), c);
            byChapter.put(c.id(), new ArrayList<>());
        }
        for (Lead l : leadList) {
            List<Lead> in = byChapter.get(l.chapter());
            if (in == null) {
                problems.add("lead " + l.id() + " names unknown chapter " + l.chapter());
                continue;
            }
            leads.put(l.id(), l);
            in.add(l);
        }
        for (Lead l : leads.values()) {
            for (String a : l.after()) if (!leads.containsKey(a)) problems.add("lead " + l.id() + " waits on unknown lead " + a);
        }
        byChapter.values().forEach(l -> l.sort(Comparator.comparingInt(Lead::order).thenComparing(Lead::id)));
    }

    public static LeadBook empty() { return new LeadBook(List.of(), List.of()); }

    /** Chapters in act order. */
    public Collection<Chapter> chapters() { return chapters.values(); }

    public Chapter chapter(String id) { return chapters.get(id); }

    /** The act a player is in: one past the latest act whose chapter they have closed, or 0 (#774, #775). */
    public int act(LeadProgress p) {
        int act = 0;
        for (String id : p.chaptersClosed()) {
            Chapter c = chapters.get(id);
            if (c != null) act = Math.max(act, c.act() + 1);
        }
        return act;
    }

    /** A chapter's leads, in order. */
    public List<Lead> leads(String chapter) { return byChapter.getOrDefault(chapter, List.of()); }

    public Lead lead(String id) { return leads.get(id); }

    public int size() { return leads.size(); }

    /** Data problems found while loading (unknown chapters or leads); the game logs them. */
    public List<String> problems() { return List.copyOf(problems); }

    /** Whether any unclosed lead of this player has a step (or an early step) listening to this. */
    public boolean listens(LeadProgress p, Step.Kind kind, String trigger) {
        for (Lead l : leads.values()) {
            if (p.isClosed(l.id())) continue;
            for (Step s : l.steps()) if (s.listens(kind, trigger)) return true;
            if (l.early() != null && !p.isOpen(l.id()) && l.early().listens(kind, trigger)) return true;
        }
        return false;
    }

    /**
     * Every step of this kind still to do for this player, with its lead, for the game side to read the world for
     * ({@code have}, {@code skill}, {@code biome}...). Includes early steps of leads not yet open.
     */
    public List<Step> watching(LeadProgress p, Step.Kind kind) {
        List<Step> out = new ArrayList<>();
        for (Lead l : leads.values()) {
            if (p.isClosed(l.id())) continue;
            for (int i = 0; i < l.steps().size(); i++) {
                Step s = l.steps().get(i);
                if (s.kind() == kind && p.count(l.id(), i) < s.count()) out.add(s);
            }
            if (l.early() != null && !p.isOpen(l.id()) && l.early().kind() == kind) out.add(l.early());
        }
        return out;
    }

    /** Opens what can open (roots, and leads whose {@code after} are closed) and closes what is done. */
    public List<Event> settle(LeadProgress p) {
        List<Event> out = new ArrayList<>();
        resolve(p, out);
        return out;
    }

    /**
     * Counts an event ({@link Step.Kind#TRIGGER} or {@link Step.Kind#KILL}) {@code amount} times. {@code matches}
     * answers a step's match pattern for this event's subject.
     */
    public List<Event> tally(LeadProgress p, Step.Kind kind, String trigger, Predicate<String> matches, int amount) {
        List<Event> out = new ArrayList<>();
        for (Lead l : leads.values()) {
            if (p.isClosed(l.id())) continue;
            boolean open = p.isOpen(l.id());
            for (int i = 0; i < l.steps().size(); i++) {
                Step s = l.steps().get(i);
                int had = p.count(l.id(), i);
                if (had >= s.count()) continue;
                if (l.ordered() && !before(p, l, i)) break;
                if (!s.listens(kind, trigger) || !matchesStep(s, matches)) continue;
                int now = Math.min(s.count(), had + Math.max(1, amount));
                p.setCount(l.id(), i, now);
                if (open && now >= s.count()) out.add(new Event(Type.STEP, l.id(), i, l.chapter()));
            }
            if (!open && l.early() != null && l.early().listens(kind, trigger) && matchesStep(l.early(), matches)) {
                int idx = l.steps().size();
                p.setCount(l.id(), idx, Math.min(l.early().count(), p.count(l.id(), idx) + Math.max(1, amount)));
            }
        }
        resolve(p, out);
        return out;
    }

    /**
     * Reads the world for state steps of this kind ({@code have}, {@code skill}, {@code biome}, {@code dimension},
     * {@code advancement}): {@code value} gives the current value for a step (items held matching it, the skill's
     * level, 1 if in that biome...). A step keeps the best value it has seen, so it never comes undone.
     */
    public List<Event> read(LeadProgress p, Step.Kind kind, ToIntFunction<Step> value) {
        List<Event> out = new ArrayList<>();
        for (Lead l : leads.values()) {
            if (p.isClosed(l.id())) continue;
            boolean open = p.isOpen(l.id());
            for (int i = 0; i < l.steps().size(); i++) {
                Step s = l.steps().get(i);
                int had = p.count(l.id(), i);
                if (had >= s.count()) continue;
                if (l.ordered() && !before(p, l, i)) break;
                if (s.kind() != kind) continue;
                int now = Math.min(s.count(), Math.max(had, value.applyAsInt(s)));
                if (now == had) continue;
                p.setCount(l.id(), i, now);
                if (open && now >= s.count()) out.add(new Event(Type.STEP, l.id(), i, l.chapter()));
            }
            if (!open && l.early() != null && l.early().kind() == kind) {
                int idx = l.steps().size();
                int now = Math.min(l.early().count(), Math.max(p.count(l.id(), idx), value.applyAsInt(l.early())));
                p.setCount(l.id(), idx, now);
            }
        }
        resolve(p, out);
        return out;
    }

    /** Whether a step is done. */
    public static boolean done(LeadProgress p, Lead l, int i) { return p.count(l.id(), i) >= l.steps().get(i).count(); }

    /** Steps done, for the page's tally. */
    public static int stepsDone(LeadProgress p, Lead l) {
        int n = 0;
        for (int i = 0; i < l.steps().size(); i++) if (done(p, l, i)) n++;
        return n;
    }

    /** The step to sketch first: the first one not done (or -1 when all are). */
    public static int next(LeadProgress p, Lead l) {
        for (int i = 0; i < l.steps().size(); i++) if (!done(p, l, i)) return i;
        return -1;
    }

    private static boolean before(LeadProgress p, Lead l, int i) {
        for (int j = 0; j < i; j++) if (!done(p, l, j)) return false;
        return true;
    }

    private static boolean matchesStep(Step s, Predicate<String> matches) {
        if (s.match() == null) return true;
        for (String alt : s.match().split("\\|")) {
            String a = alt.trim();
            if (!a.isEmpty() && matches.test(a)) return true;
        }
        return false;
    }

    private void resolve(LeadProgress p, List<Event> out) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Lead l : leads.values()) {
                if (p.isClosed(l.id())) continue;
                if (!p.isOpen(l.id()) && canOpen(p, l)) {
                    p.markOpen(l.id());
                    out.add(new Event(Type.OPENED, l.id(), -1, l.chapter()));
                    changed = true;
                }
                if (p.isOpen(l.id()) && stepsDone(p, l) == l.steps().size()) {
                    p.markClosed(l.id());
                    out.add(new Event(Type.CLOSED, l.id(), -1, l.chapter()));
                    changed = true;
                    String ch = l.chapter();
                    if (!p.chaptersClosed().contains(ch) && leads(ch).stream().allMatch(x -> p.isClosed(x.id()))) {
                        p.markChapterClosed(ch);
                        out.add(new Event(Type.CHAPTER_CLOSED, null, -1, ch));
                    }
                }
            }
        }
    }

    private boolean canOpen(LeadProgress p, Lead l) {
        if (l.early() != null && p.count(l.id(), l.steps().size()) >= l.early().count()) return true;
        if (l.after().isEmpty()) return l.early() == null;
        for (String a : l.after()) {
            if (!leads.containsKey(a)) continue;   // a missing lead (another mod not loaded) never blocks
            if (!p.isClosed(a)) return false;
        }
        return true;
    }
}
