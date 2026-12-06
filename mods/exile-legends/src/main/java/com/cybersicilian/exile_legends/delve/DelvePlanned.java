package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Goods;
import com.cybersicilian.exile.rules.story.delve.Restless;

import java.util.List;
import java.util.Map;

/**
 * A delve as the world keeps it (docs/emergent-dungeons.md). The history's events are not kept after world creation
 * (only its sites are, {@code RealmData}), so everything a built delve shows is resolved while they are still in hand
 * and kept beside the plan: the names of the dead its graves hold ({@code names}, by person id) and the line each event
 * its story room tells says ({@code lines}, by event id), both in the player's words (plain text, no ids, no mod names).
 * {@code x} and {@code z} are the site's block position in the overworld ({@code RealmData.spot}). {@code risen} are the
 * dead who hold it when no beast does (#2346), {@code goods} what lies in its graves and hoard (#2329).
 */
public record DelvePlanned(Delve delve, int x, int z, Map<Long, String> names, Map<Long, String> lines,
                           List<Restless.Risen> risen, List<Goods.Good> goods) {
    public DelvePlanned {
        names = Map.copyOf(names);
        lines = Map.copyOf(lines);
        risen = List.copyOf(risen);
        goods = List.copyOf(goods);
    }

    public int site() {
        return delve.site().id().v();
    }
}
