package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_commons.town.GrowthReport;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The Commons side of the town layer and town page (#2440, #753): rooms, figures, and goods chain readout. Loaded only with Commons. */
public final class CommonsTownView {
    private CommonsTownView() {}

    /** The rooms, figures, and production chain of the town round {@code post}, or empty when it stands in none. */
    public static Optional<Part> of(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> {
            List<TownView.Room> rooms = new ArrayList<>();
            for (SettlementData.Town.PlacedRoom r : t.placedRooms) rooms.add(new TownView.Room(r.type(), r.min(), r.max(), r.freeBed()));
            List<TownView.Good> goods = new ArrayList<>();
            var volume = PriceBook.today(level.getServer(), t.settlement).volume();
            for (ChainReadout.Row row : ChainReadout.of(t.settlement, DailyTick.goods, DailyTick.professions)) {
                goods.add(new TownView.Good(row.good(), (int) Math.round(row.made() * 10.0),
                        (int) Math.round(row.used() * 10.0), (int) Math.floor(row.stock()),
                        row.makers(), volume.getOrDefault(row.good(), 0L), row.cause(), row.subject(), row.supply(), row.shortDays(), row.metPercent()));
            }
            return new Part(List.copyOf(rooms), figures(t.settlement), List.copyOf(goods));
        });
    }

    /** What the Commons side adds. */
    public record Part(List<TownView.Room> rooms, TownView.Figures figures, List<TownView.Good> goods) {}

    static TownView.Figures figures(Settlement s) {
        var expansion = GrowthReport.expansion(s);
        int mood = s.people.isEmpty() ? -1 : (int) Math.round(s.averageMood());
        int safety = (int) Math.round(s.safetyWithGuards());
        return new TownView.Figures(s.population(), s.freeBedrooms, mood, safety, s.market.treasury(),
                s.tier.name().toLowerCase(java.util.Locale.ROOT),
                expansion.map(e -> e.tier().name().toLowerCase(java.util.Locale.ROOT)).orElse(""),
                expansion.map(GrowthReport.Expansion::shortBy).orElse(0),
                expansion.map(GrowthReport.Expansion::missing).orElse(List.of()));
    }
}
