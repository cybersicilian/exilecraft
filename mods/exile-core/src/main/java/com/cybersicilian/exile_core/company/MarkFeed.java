package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile_core.company.CompanyNet.Mark;
import com.cybersicilian.exile_core.company.CompanyNet.Marks;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/** Per viewer, after permission checks. Never share another player's baseline. */
final class MarkFeed {
    private List<Mark> previous = List.of();
    private int fullAt;
    private UUID party;
    private Object dimension;

    boolean update(@Nullable UUID group, Object world, List<Mark> now, int tick, Predicate<Marks> send) {
        boolean full = group == null || !group.equals(party) || dimension != world
                || previous.size() != now.size() || tick - fullAt >= 200;
        long changed = 0;
        if (!full) {
            for (int i = 0; i < now.size(); i++)
                if (!now.get(i).equals(previous.get(i))) changed |= 1L << i;
            if (changed == 0) return true;
            full = Long.bitCount(changed) == now.size();
        }
        Marks message;
        if (full) {
            message = new Marks(now);
        } else {
            var rows = new ArrayList<Mark>(Long.bitCount(changed));
            for (long bits = changed; bits != 0; bits &= bits - 1)
                rows.add(now.get(Long.numberOfTrailingZeros(bits)));
            message = new Marks(rows, changed);
        }
        if (!send.test(message)) return false;
        previous = List.copyOf(now);
        if (full) fullAt = tick;
        party = group;
        dimension = world;
        return true;
    }
}
