package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The town's district book, which Commons keeps with the town (docs/plans/districts.md § 3, #2442). Only called once
 * {@code ModList} says Commons is loaded.
 */
public final class CommonsDistricts {
    private CommonsDistricts() {}

    /** The day's physical yield is recorded once, when the job ends. */
    public static void gathered(ServerLevel level, BlockPos hall, java.util.Map<String, Long> items) {
        com.cybersicilian.exile_commons.world.HarvestReceipts.gathered(level, hall, items);
    }

    /** A town's book and its hall. */
    public record Book(Districts districts, BlockPos hall, java.util.UUID town) {}

    /** The book of the town the post stands in. */
    public static Optional<Book> of(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> new Book(t.districts, t.center, t.settlement.id));
    }

    /** The biggest district of {@code kind} in the town standing at {@code pos}. */
    public static Optional<Districts.District> largest(ServerLevel level, BlockPos pos, com.cybersicilian.exile.rules.district.DistrictKind kind) {
        return SettlementData.get(level.getServer()).townAt(level, pos).flatMap(t -> t.districts.largest(kind));
    }

    /** Every district of {@code kind} in the town standing at {@code pos}. */
    public static java.util.List<Districts.District> all(ServerLevel level, BlockPos pos, com.cybersicilian.exile.rules.district.DistrictKind kind) {
        return SettlementData.get(level.getServer()).townAt(level, pos)
                .map(t -> t.districts.all().stream().filter(d -> d.kind == kind).toList()).orElse(java.util.List.of());
    }

    /** The district a cell belongs to in the town standing there: its owner, else a road crossing it. */
    public static Optional<Districts.District> at(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).flatMap(t -> t.districts.owner(pos.getX(), pos.getZ())
                .or(() -> t.districts.at(pos.getX(), pos.getZ()).stream().findFirst()));
    }

    /** Every town in this level, as its district book and hall. */
    public static java.util.List<Book> towns(ServerLevel level) {
        java.util.List<Book> out = new java.util.ArrayList<>();
        String dim = level.dimension().location().toString();
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (t.dimension.equals(dim)) out.add(new Book(t.districts, t.center, t.settlement.id));
        }
        return out;
    }

    /** The surface town roads are paved with (Macaw's cobblestone paving, else a dirt path). */
    public static net.minecraft.world.level.block.state.BlockState roadSurface() {
        return com.cybersicilian.exile_commons.world.RoadWorks.surface();
    }

    /**
     * Charts a paved district road on the road network (Via Romana's when it is loaded) with a signpost at each end, so
     * merchants and coaches use it (D4, #2446). Once only: a road already charted between its ends is left.
     */
    public static void chart(ServerLevel level, java.util.List<BlockPos> points) {
        if (points.size() < 2) return;
        var network = com.cybersicilian.exile_commons.world.RoadWorks.network;
        BlockPos a = points.get(0), b = points.get(points.size() - 1);
        if (network.chartedBetween(level, a, b, 8).isPresent()) return;
        String town = SettlementData.get(level.getServer()).townAt(level, a).map(t -> t.settlement.name).orElse("");
        var signA = com.cybersicilian.exile_commons.world.RoadWorks.signpost(level, a, town);
        var signB = com.cybersicilian.exile_commons.world.RoadWorks.signpost(level, b, town);
        if (signA.isEmpty() || signB.isEmpty()) return;
        network.chart(level, points, new com.cybersicilian.exile_commons.world.RoadNetwork.End(town, signA.get()),
                new com.cybersicilian.exile_commons.world.RoadNetwork.End(town, signB.get()));
    }

    /** Marks the towns' save as changed after a district was painted, erased or renamed. */
    public static void changed(ServerLevel level) {
        SettlementData.get(level.getServer()).setDirty();
    }
}
