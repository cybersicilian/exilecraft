package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.JudgeService;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * Types rooms: rules first, then one cached judge call for a close call. Never blocks: while a judge answer
 * is pending, or when the judge is off, over budget or returns junk, the rules' best guess stands.
 *
 * <p>When a {@link RoomViews.Source} is given and the room's place is known, the judge call also carries up to three
 * pictures of the room taken by a player's client standing in it. Pictures are untrusted, so with pictures the judge
 * may only pick a type the block data already scores above zero.
 */
public final class RoomJudge {
    public static final String QUESTION = "room_type";
    /** A room must sit unchanged this long (ms) before it may be sent to the judge. */
    public static final long DEBOUNCE_MS = 60_000;
    public static final int DEFAULT_DAILY_CAP = 50;
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    /** A room's type and where it came from. */
    public record Typed(RoomType type, RoomType second, String reason, String name, Source source) {
    }

    public enum Source { RULES, JUDGE, PENDING }

    private final JudgeService judge;
    private final RoomViews.Source views;
    private final LongSupplier clock;
    private final int dailyCap;
    private final Map<String, Typed> cache = new ConcurrentHashMap<>();
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private final Set<String> contested = new HashSet<>();
    private long budgetDay = -1;
    private int usedToday;

    public RoomJudge(JudgeService judge, LongSupplier clockMs, int dailyCap) {
        this(judge, RoomViews.Source.NONE, clockMs, dailyCap);
    }

    public RoomJudge(JudgeService judge, RoomViews.Source views, LongSupplier clockMs, int dailyCap) {
        this.judge = judge;
        this.views = views == null ? RoomViews.Source.NONE : views;
        this.clock = clockMs;
        this.dailyCap = dailyCap;
    }

    /**
     * Types a room.
     *
     * @param lastChangeMs when the room's blocks last changed
     */
    public Typed type(RoomSummary room, long lastChangeMs) {
        return type(room, lastChangeMs, null);
    }

    /**
     * Types a room, with its place so pictures can be asked for on a close call.
     *
     * @param where the room's place, or null for no pictures
     */
    public Typed type(RoomSummary room, long lastChangeMs, RoomViews.Place where) {
        RoomTypeRules.Verdict rules = RoomTypeRules.classify(room);
        Typed fromRules = new Typed(rules.best(), rules.second(), "rules", null, Source.RULES);
        String key = room.fingerprint();
        if (rules.confident() && !contested.contains(key)) {
            return fromRules; // a disputed room keeps the judge's answer even when the rules are sure
        }
        if (rules.confident() && inFlight.contains(key)) {
            return pending(fromRules);
        }
        Typed cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        if (rules.confident()) {
            return fromRules;
        }
        if (inFlight.contains(key)) {
            return pending(fromRules);
        }
        if (clock.getAsLong() - lastChangeMs < DEBOUNCE_MS || !takeBudget()) {
            return fromRules;
        }
        send(room, key, rules, where, false);
        return pending(fromRules);
    }

    /** A player disputes a room's type: one more judge call, once per room change. */
    public boolean contest(RoomSummary room) {
        return contest(room, null);
    }

    public boolean contest(RoomSummary room, RoomViews.Place where) {
        String key = room.fingerprint();
        if (!contested.add(key) || inFlight.contains(key) || !takeBudget()) {
            return false;
        }
        cache.remove(key);
        send(room, key, RoomTypeRules.classify(room), where, true);
        return true;
    }

    public int usedToday() {
        rollDay();
        return usedToday;
    }

    public int dailyCap() {
        return dailyCap;
    }

    private static Typed pending(Typed rules) {
        return new Typed(rules.type(), rules.second(), rules.reason(), null, Source.PENDING);
    }

    private synchronized boolean takeBudget() {
        rollDay();
        if (usedToday >= dailyCap) {
            return false;
        }
        usedToday++;
        return true;
    }

    private synchronized void rollDay() {
        long day = clock.getAsLong() / DAY_MS;
        if (day != budgetDay) {
            budgetDay = day;
            usedToday = 0;
        }
    }

    /**
     * @param disputed a player disputed the rules' answer: said so in the question, which also keeps the judge's own
     *                 answer cache from replying with the first answer (#79)
     */
    private void send(RoomSummary room, String key, RoomTypeRules.Verdict rules, RoomViews.Place where, boolean disputed) {
        inFlight.add(key);
        String summary = "{\"room\":" + room.toJson() + ",\"rules_guess\":" + "\"" + rules.best().id() + "\""
                + ",\"rules_second\":" + "\"" + rules.second().id() + "\"" + (disputed ? ",\"disputed\":true" : "") + "}";
        CompletableFuture<List<JudgeService.View>> pictures = where == null
                ? CompletableFuture.completedFuture(List.of())
                : views.views(room, where)
                        .completeOnTimeout(List.of(), RoomViews.WAIT_MS, TimeUnit.MILLISECONDS)
                        .exceptionally(t -> List.of());
        pictures.thenCompose(pics -> {
                    Set<String> allowed = allowedTypes(rules, !pics.isEmpty());
                    Map<String, Set<String>> schema = new HashMap<>();
                    schema.put("type", allowed);
                    schema.put("second", allowed);
                    // No free-text fields: System One answers choices only, and a room's name and reason are the
                    // rules' (#79). A judge that does return them is still read by validate().
                    CompletableFuture<Optional<Map<String, String>>> ask = pics.isEmpty()
                            ? judge.ask(QUESTION, summary, schema)
                            : judge.ask(QUESTION, summary, schema, pics);
                    return ask.thenApply(a -> a.flatMap(RoomJudge::validate)
                            .filter(t -> allowed.contains(t.type().id())));
                })
                .exceptionally(t -> Optional.empty())
                .thenAccept(answer -> {
                    answer.ifPresent(t -> cache.put(key, t));
                    inFlight.remove(key);
                });
    }

    /**
     * Every type, or with pictures only the types the block data scores above zero (pictures come from a client,
     * so they may sway the judge between plausible types but never make a bare room a shrine). A room the rules can't
     * score at all keeps every type.
     */
    static Set<String> allowedTypes(RoomTypeRules.Verdict rules, boolean withPictures) {
        Set<String> all = EnumSet.complementOf(EnumSet.of(RoomType.UNKNOWN)).stream()
                .map(RoomType::id).collect(Collectors.toUnmodifiableSet());
        for (RoomType gated : RoomTypeRules.NEEDS_FIXTURE) {
            if (rules.ranked().stream().noneMatch(s -> s.type() == gated && s.score() > 0)) {
                all = new HashSet<>(all);
                all.remove(gated.id());
            }
        }
        if (!withPictures) {
            return all;
        }
        Set<String> scored = rules.ranked().stream().filter(sc -> sc.score() > 0)
                .map(sc -> sc.type().id()).collect(Collectors.toUnmodifiableSet());
        return scored.isEmpty() ? all : scored;
    }

    /** Accepts only a type from the allowed list; trims free text. */
    static Optional<Typed> validate(Map<String, String> a) {
        RoomType type = a.get("type") == null ? null : RoomType.byId(a.get("type"));
        if (type == null || type == RoomType.UNKNOWN) {
            return Optional.empty();
        }
        RoomType second = a.get("second") == null ? null : RoomType.byId(a.get("second"));
        return Optional.of(new Typed(type, second == null ? RoomType.UNKNOWN : second, trim(a.get("reason"), 120),
                trim(a.get("name"), 40), Source.JUDGE));
    }

    private static String trim(String s, int max) {
        if (s == null) {
            return null;
        }
        String clean = s.replaceAll("[\\p{Cntrl}]", " ").strip();
        return clean.length() > max ? clean.substring(0, max) : clean;
    }
}
