package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.net.BuildNetwork.Batch;
import com.cybersicilian.exile_command.net.BuildNetwork.Need;
import java.util.List;
import java.util.function.Function;

/** Lead from a building bill to work on the ground. Only the server's example batch can supply ingredient hints. */
record MaterialSource(DistrictKind kind, String item) {
    static MaterialSource find(Need need, List<Batch> batches, Function<String, DistrictKind> source) {
        if (need == null || need.have() >= need.need()) return null;
        var direct = source.apply(need.item());
        if (direct != null) return new MaterialSource(direct, need.item());
        if (need.makes()) for (var batch : batches) {
            if (!batch.product().equals(need.item())) continue;
            // Ordered by the server, deepest shortage first. A ready batch doesn't justify more gathering.
            for (var part : batch.parts()) if (part.have() < part.need()) {
                var kind = source.apply(part.item());
                if (kind != null) return new MaterialSource(kind, part.item());
            }
            break;
        }
        return null;
    }

    /** Keep the player's own lot if possible. Prefer an enabled zone over a paused one. */
    static int choice(DistrictKind kind, int current, List<DistrictTray.Shown> lots) {
        int best = -1, score = -1;
        for (int i = 0; i < lots.size(); i++) {
            var lot = lots.get(i);
            if (lot.kind() != kind) continue;
            var row = lot.view();
            int rank = (row.priority() == 0 ? 0 : 2) + (row.id() == current ? 1 : 0);
            if (rank > score) {
                best = i;
                score = rank;
            }
        }
        return best;
    }
}
