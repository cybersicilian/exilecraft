package com.cybersicilian.exile.rules.work.job;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Staffs a town to its {@link JobBook} before the job market runs (docs/townsfolk-jobs.md § Staffing). In order:
 * pinned people take their trade, people in a closed trade are let go, and each trade short of its posts drafts the
 * jobless first, then whoever is best at it among people their own trade can spare. A trade needs a free place in its
 * work room, as it does on the market, so the book never puts a smith in a town with no workshop. No Minecraft types.
 */
public final class Staffing {
    private Staffing() {}

    /**
     * One person as staffing sees them.
     *
     * @param trade   their trade now; null for the jobless
     * @param movable false for anyone the book may not move: a founder, a specialist, someone on a duty, a hired hand,
     *                a child. They still count toward their trade's posts
     * @param level   their level in a trade's skill, by trade id (1 for a trade they never worked)
     */
    public record Worker(UUID id, String trade, boolean movable, ToIntFunction<String> level) {}

    /**
     * The changes the book asks for, in the order they were made: person to their new trade, empty for let go.
     *
     * @param roomOf a trade's work room id; null for a trade that is not known (it is skipped)
     * @param free   free places by work room, as the market counts them; updated in place as people move
     */
    public static Map<UUID, Optional<String>> plan(List<Worker> workers, JobBook book, Function<String, String> roomOf,
                                                   Map<String, Integer> free) {
        Map<UUID, Optional<String>> changes = new LinkedHashMap<>();
        Map<UUID, String> trade = new HashMap<>();
        Map<String, Integer> count = new HashMap<>();
        for (Worker w : workers) {
            if (w.trade() == null) continue;
            trade.put(w.id(), w.trade());
            count.merge(w.trade(), 1, Integer::sum);
        }
        // 1. Pins.
        for (Worker w : workers) {
            Optional<String> pin = book.pin(w.id());
            if (!w.movable() || pin.isEmpty() || pin.get().equals(trade.get(w.id()))) continue;
            if (move(w.id(), pin.get(), trade, count, roomOf, free)) changes.put(w.id(), pin);
        }
        // 2. Closed trades let their people go; a pin is the keeper's own word and outranks it.
        for (Worker w : workers) {
            String now = trade.get(w.id());
            if (!w.movable() || now == null || !book.closed(now) || book.pin(w.id()).isPresent()) continue;
            leave(w.id(), trade, count, roomOf, free);
            changes.put(w.id(), Optional.empty());
        }
        // 3. Posts.
        for (Map.Entry<String, Integer> post : book.posts().entrySet()) {
            String want = post.getKey();
            if (roomOf.apply(want) == null || book.closed(want)) continue;
            while (count.getOrDefault(want, 0) < post.getValue()) {
                Optional<Worker> pick = draft(workers, want, book, trade, count);
                if (pick.isEmpty() || !move(pick.get().id(), want, trade, count, roomOf, free)) break;
                changes.put(pick.get().id(), Optional.of(want));
            }
        }
        return changes;
    }

    /**
     * Whether the market must leave a person where they are: they are pinned, or their trade has no one to spare
     * beyond its posts. {@code inTrade} is how many work their trade now.
     */
    public static boolean held(JobBook book, UUID person, String trade, int inTrade) {
        if (book.pin(person).isPresent()) return true;
        return trade != null && inTrade <= book.posts(trade);
    }

    /** The best person to draft into {@code want}: the jobless first, then the most skilled at it, then by id. */
    private static Optional<Worker> draft(List<Worker> workers, String want, JobBook book, Map<UUID, String> trade,
                                          Map<String, Integer> count) {
        List<Worker> pool = new ArrayList<>();
        for (Worker w : workers) {
            String now = trade.get(w.id());
            if (!w.movable() || want.equals(now) || held(book, w.id(), now, now == null ? 0 : count.getOrDefault(now, 0))) continue;
            pool.add(w);
        }
        return pool.stream().min(Comparator.comparing((Worker w) -> trade.get(w.id()) != null)
                .thenComparing(Comparator.comparingInt((Worker w) -> w.level().applyAsInt(want)).reversed())
                .thenComparing(Worker::id));
    }

    private static boolean move(UUID id, String to, Map<UUID, String> trade, Map<String, Integer> count,
                                Function<String, String> roomOf, Map<String, Integer> free) {
        String room = roomOf.apply(to);
        if (room == null) return false;
        String from = trade.get(id);
        String fromRoom = from == null ? null : roomOf.apply(from);
        // Moving within one room frees the place it takes.
        int places = free.getOrDefault(room, 0) + (room.equals(fromRoom) ? 1 : 0);
        if (places <= 0) return false;
        leave(id, trade, count, roomOf, free);
        trade.put(id, to);
        count.merge(to, 1, Integer::sum);
        free.merge(room, -1, Integer::sum);
        return true;
    }

    private static void leave(UUID id, Map<UUID, String> trade, Map<String, Integer> count, Function<String, String> roomOf,
                              Map<String, Integer> free) {
        String from = trade.remove(id);
        if (from == null) return;
        count.merge(from, -1, Integer::sum);
        String room = roomOf.apply(from);
        if (room != null) free.merge(room, 1, Integer::sum);
    }
}
