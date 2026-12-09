package com.cybersicilian.exile.rules.district;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a field's farmers do next (docs/plans/districts.md § 6, D3, #2445). Ripe crops are harvested and resown; empty
 * tilled cells are sown; bare soil is tilled and sown. Out of season nothing is tilled or sown: the cell lies fallow,
 * though what is ripe is still brought in. A round is walked nearest-next from where the farmer stands.
 */
public final class FieldPlan {
    /** Most cells one round of work covers before the farmer looks again. */
    public static final int ROUND = 32;

    private FieldPlan() {}

    /** What stands on a cell. */
    public enum Ground { BARE, TILLED, GROWING, RIPE, OTHER }

    public enum Act { TILL, SOW, HARVEST }

    public record Cell(int x, int z, Ground ground) {}

    /** What is done to a cell standing as {@code ground}, when the crop {@code sowable} now (in season, seed at hand). */
    public static Optional<Act> act(Ground ground, boolean sowable) {
        return switch (ground) {
            case RIPE -> Optional.of(Act.HARVEST);
            case TILLED -> sowable ? Optional.of(Act.SOW) : Optional.empty();
            case BARE -> sowable ? Optional.of(Act.TILL) : Optional.empty();
            case GROWING, OTHER -> Optional.empty();
        };
    }

    /** The cells with work, at most {@link #ROUND}, in the order a farmer starting at (fromX, fromZ) walks them. */
    public static List<Cell> round(List<Cell> cells, boolean sowable, int fromX, int fromZ) {
        List<Cell> open = new ArrayList<>();
        for (Cell c : cells) if (act(c.ground(), sowable).isPresent()) open.add(c);
        List<Cell> out = new ArrayList<>();
        int x = fromX, z = fromZ;
        while (!open.isEmpty() && out.size() < ROUND) {
            int best = 0;
            long bestD = Long.MAX_VALUE;
            for (int i = 0; i < open.size(); i++) {
                long dx = open.get(i).x() - x, dz = open.get(i).z() - z, d = dx * dx + dz * dz;
                if (d < bestD) {
                    best = i;
                    bestD = d;
                }
            }
            Cell next = open.remove(best);
            out.add(next);
            x = next.x();
            z = next.z();
        }
        return out;
    }
}
