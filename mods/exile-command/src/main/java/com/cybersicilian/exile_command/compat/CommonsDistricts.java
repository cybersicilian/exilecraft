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

    /** A town's book and its hall. */
    public record Book(Districts districts, BlockPos hall) {}

    /** The book of the town the post stands in. */
    public static Optional<Book> of(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> new Book(t.districts, t.center));
    }

    /** Marks the towns' save as changed after a district was painted, erased or renamed. */
    public static void changed(ServerLevel level) {
        SettlementData.get(level.getServer()).setDirty();
    }
}
