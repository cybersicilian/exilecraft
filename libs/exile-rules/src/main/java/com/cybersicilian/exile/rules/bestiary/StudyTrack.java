package com.cybersicilian.exile.rules.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * How far along a bestiary page is, and what each further study count shows: what the book's progress bars draw.
 *
 * @param studies studies so far (kills, sketches and catches)
 * @param unlocks what is still to learn and what has been, in rising order
 */
public record StudyTrack(int studies, List<Unlock> unlocks) {
    /** At {@code at} studies (this reader's own count, their study speed already in it) the page shows {@code reveals}. */
    public record Unlock(int at, Set<Field> reveals) {
        public Unlock { reveals = Set.copyOf(reveals); }
    }

    public StudyTrack { unlocks = List.copyOf(unlocks); }

    /** The track of a page: each stage at the studies this reader needs ({@link BestiaryEntry#stageReached}'s rule). */
    public static StudyTrack of(BestiaryEntry entry, int studies, double fillSpeed, boolean oneStudy) {
        List<Unlock> out = new ArrayList<>();
        for (BestiaryEntry.Stage s : entry.stages()) {
            int at = oneStudy ? 1 : Math.max(1, (int) Math.ceil(s.at() / (1.0 + Math.max(0, fillSpeed)) - 1e-9));
            out.add(new Unlock(at, s.reveals()));
        }
        return new StudyTrack(studies, out);
    }

    /** How many unlocks have been reached. */
    public int reached() {
        int n = 0;
        while (n < unlocks.size() && studies >= unlocks.get(n).at()) n++;
        return n;
    }

    public boolean complete() { return reached() == unlocks.size(); }

    /** The next thing to learn; empty when the page is full. */
    public Optional<Unlock> next() { return complete() ? Optional.empty() : Optional.of(unlocks.get(reached())); }

    /** The unlock that shows this field; empty when the page has no such field. */
    public Optional<Unlock> unlock(Field f) { return unlocks.stream().filter(u -> u.reveals().contains(f)).findFirst(); }

    /** How far unlock {@code i} is filled, 0 to 1, counted from the one before it: a segment of the page's bar. */
    public double filled(int i) {
        int from = i == 0 ? 0 : unlocks.get(i - 1).at(), to = unlocks.get(i).at();
        if (studies >= to) return 1;
        return to <= from ? 0 : Math.max(0, Math.min(1, (studies - from) / (double) (to - from)));
    }

    /** How near the next unlock is, 0 to 1; 1 when the page is full. */
    public double nextFilled() { return complete() ? 1 : filled(reached()); }

    /**
     * How far the page has come from its first unlock (the bare sketch) to its last, 0 to 1, rising with every study
     * rather than by stage: how much watercolour the sketches carry. A page with one unlock, or none, is full.
     */
    public double progress() {
        if (unlocks.isEmpty()) return 1;
        int from = unlocks.get(0).at(), to = unlocks.get(unlocks.size() - 1).at();
        if (studies >= to) return 1;
        return to <= from ? 0 : Math.max(0, Math.min(1, (studies - from) / (double) (to - from)));
    }
}
