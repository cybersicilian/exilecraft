package com.cybersicilian.exile_frontier.boss.thrummother;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Her Hollow counter (docs/bosses/04-thrummother.md § Resonance modes, #2581): "Dodge the same way twice and she
 * dances where you dodge to." For each player it keeps which way round the band they left the last two strike circles,
 * clockwise (+1) or counter-clockwise (-1). After two exits the same way her next dance at them aims one spoke further
 * that way; the dance still shows the true landing, so a player who reads it is never cheated. The lean is spent once
 * used, so the next pair has to be earned again.
 */
final class ThrumHabits {
    /** Each player's last two exits, newest first; 0 for none. */
    private final Map<UUID, int[]> exits = new HashMap<>();

    /** {@code player} left a strike circle {@code way} round the band (+1 clockwise, -1 counter-clockwise). */
    void exit(UUID player, int way) {
        if (way == 0) return;
        int[] last = exits.computeIfAbsent(player, id -> new int[2]);
        last[1] = last[0];
        last[0] = Integer.signum(way);
    }

    /** The spokes her next dance at {@code player} leans (0, +1 or -1), spending a pair of same-way exits. */
    int lean(UUID player) {
        int[] last = exits.get(player);
        if (last == null || last[0] == 0 || last[0] != last[1]) return 0;
        exits.remove(player);
        return last[0];
    }

    void clear() {
        exits.clear();
    }
}
