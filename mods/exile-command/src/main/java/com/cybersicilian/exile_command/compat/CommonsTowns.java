package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.TownNames;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * What town growth reads of a Commons town (#2508): where its hall stands, its Peoples culture, its districts, and what
 * it lacks (bedrooms; trades whose goods ran short on its last day, from {@code TownWants}). Only called once
 * {@code ModList} says Commons is loaded. Read-only: growth writes nothing into Commons.
 */
public final class CommonsTowns {
    private CommonsTowns() {}

    /**
     * A town's Peoples culture, which picks its layout. Every town names in the Settler culture today
     * ({@code TownNames}, {@code TownFolk}); a lane that gives towns their own culture (seed-derived Peoples, #2199)
     * sets this.
     */
    public static volatile Function<SettlementData.Town, String> culture = t -> TownNames.CULTURE;

    /** A town as growth sees it. */
    public record View(UUID id, BlockPos hall, String culture, VillageGrowth.Needs needs, Districts districts) {
        public boolean contains(int x, int z) {
            return TownGround.inColumn(hall.getX(), hall.getZ(), x, z);
        }
    }

    /** Every town standing in this level. */
    public static List<View> in(ServerLevel level) {
        List<View> out = new ArrayList<>();
        String dim = level.dimension().location().toString();
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (!t.dimension.equals(dim)) continue;
            out.add(new View(t.settlement.id, t.center, culture.apply(t), needs(t.settlement), t.districts));
        }
        return out;
    }

    static VillageGrowth.Needs needs(Settlement s) {
        Set<String> shortGoods = new HashSet<>();
        for (Errand.Shortage sh : TownWants.shortages(s, DailyTick.goods, 1.0)) shortGoods.add(sh.good());
        Set<String> trades = new HashSet<>();
        for (Profession p : DailyTick.professions.values()) if (shortGoods.contains(p.product())) trades.add(p.id());
        return new VillageGrowth.Needs(s.freeBedrooms > 0 ? 0 : 1, Set.copyOf(trades));
    }
}
