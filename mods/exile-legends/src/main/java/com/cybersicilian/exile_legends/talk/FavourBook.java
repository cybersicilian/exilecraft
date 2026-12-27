package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile.rules.world.FeederTree;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** One character's promises. Stable names, never enum ordinals, go into the save. */
final class FavourBook {
    enum Step { NEIGHBOUR, CATCH, HARVEST, BREED, DIVE, HEIGHT, DEPTH, WATCH, NIGHT, SEAT, RETURN }

    enum Job {
        CHALK(0, 6, Step.NEIGHBOUR),
        SEED(0, 9, Step.HARVEST, Step.HARVEST, Step.HARVEST),
        FOLD(0, 12, Step.BREED),
        TABLE(0, 10, Step.HARVEST, Step.NEIGHBOUR),
        REEDS(0, 8, Step.CATCH),
        BELLS(0, 8, Step.NIGHT),
        LINE(0, 10, Step.DEPTH),
        FERRY(2, 14, Step.DIVE, Step.CATCH),
        LANTERNS(2, 16, Step.NIGHT, Step.WATCH, Step.WATCH),
        SIGNAL(2, 14, Step.HEIGHT, Step.NEIGHBOUR),
        ROAD(2, 20, Step.SEAT),
        ECHO(4, 22, Step.DEPTH, Step.HEIGHT),
        ROLL(4, 26, Step.NEIGHBOUR, Step.SEAT),
        VIGIL(4, 24, Step.WATCH, Step.WATCH, Step.WATCH, Step.NIGHT);

        final int required, copper;
        final List<Step> steps;

        Job(int required, int copper, Step... steps) {
            this.required = required;
            this.copper = copper;
            this.steps = List.of(steps);
        }

        String key() { return name().toLowerCase(Locale.ROOT); }
        boolean fits(String trade, boolean scarce, boolean small, String speaker, String player) {
            return switch (this) {
                case SEED -> scarce || "farmer".equals(trade) || "gardener".equals(trade);
                case FOLD -> small || "shepherd".equals(trade) || "butcher".equals(trade);
                case TABLE -> !speaker.isBlank() && !player.isBlank() && !speaker.equals(player);
                default -> true;
            };
        }

        boolean road() { return steps.contains(Step.SEAT); }
    }

    record Promise(UUID town, UUID giver, String name, Job job, UUID seat, int stage) {
        Promise {
            if (stage < 0 || stage > job.steps.size() || job.road() != (seat != null) || town.equals(seat))
                throw new IllegalArgumentException("Invalid favour");
        }

        Step next() { return stage == job.steps.size() ? Step.RETURN : job.steps.get(stage); }

        /** Remaining repetitions of this action only, excluding different stages and the trip back. */
        int remaining() {
            int end = stage;
            while (end < job.steps.size() && job.steps.get(end) == next()) end++;
            return end - stage;
        }

        boolean canSpeak(UUID here, UUID person) {
            return switch (next()) {
                case NEIGHBOUR -> town.equals(here) && !giver.equals(person);
                case SEAT -> seat.equals(here) && !giver.equals(person);
                case RETURN -> town.equals(here) && giver.equals(person);
                default -> false;
            };
        }
    }

    record Key(UUID town, Job job) {}
    record Receipt(UUID giver, UUID seat, boolean donated) {
        int local() { return donated ? 2 : 1; }
    }

    private Promise active;
    private final Map<Key, Receipt> history = new HashMap<>();
    private final Map<UUID, Integer> renown = new HashMap<>();

    Promise active() { return active; }
    Map<Key, Receipt> history() { return Map.copyOf(history); }
    int renown(UUID town) { return renown.getOrDefault(town, 0); }
    Receipt finished(UUID town, Job job) { return history.get(new Key(town, job)); }

    boolean helped(UUID town, UUID giver) {
        for (Job job : Job.values()) {
            Receipt receipt = finished(town, job);
            if (receipt != null && receipt.giver.equals(giver)) return true;
        }
        return false;
    }

    boolean available(UUID town, UUID giver, Job job, boolean friendly, boolean neighbour, boolean seat) {
        return active == null && finished(town, job) == null && renown(town) >= job.required
                && (job.required < 4 || friendly || helped(town, giver))
                && (!job.steps.contains(Step.NEIGHBOUR) || neighbour) && (!job.road() || seat);
    }

    boolean start(Promise next) {
        if (active != null || finished(next.town, next.job) != null) return false;
        active = next;
        return true;
    }

    boolean advance(Step step) {
        if (active == null || step == Step.RETURN || active.next() != step) return false;
        active = new Promise(active.town, active.giver, active.name, active.job, active.seat, active.stage + 1);
        return true;
    }

    boolean cancel(Promise expected) {
        if (active == null || !active.equals(expected)) return false;
        active = null;
        return true;
    }

    boolean finish(Promise expected, UUID here, UUID giver, UUID seat, boolean donated) {
        if (active == null || !active.equals(expected) || active.next() != Step.RETURN
                || !active.canSpeak(here, giver) || here.equals(seat)
                || active.seat != null && !active.seat.equals(seat)) return false;
        if (!record(new Key(here, active.job), new Receipt(giver, seat, donated))) return false;
        active = null;
        return true;
    }

    boolean record(Key key, Receipt receipt) {
        if (key.town.equals(receipt.seat) || history.putIfAbsent(key, receipt) != null) return false;
        renown.merge(key.town, receipt.local(), Integer::sum);
        if (receipt.seat != null) renown.merge(receipt.seat, 1, Integer::sum);
        return true;
    }

    /** The innermost distinct seat. A root capital belongs to this tree even when it has no parent. */
    static Optional<UUID> seat(List<FeederTree.Group<UUID>> groups, UUID town) {
        for (var group : groups) {
            if (!group.capital().equals(town) && group.members().contains(town)) return Optional.of(group.capital());
            Optional<UUID> inner = seat(group.parts(), town);
            if (inner.isPresent()) return inner;
        }
        return Optional.empty();
    }
}
