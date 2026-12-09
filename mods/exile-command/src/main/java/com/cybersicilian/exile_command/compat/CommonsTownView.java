package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The Commons side of the town layer (#2440): the town's typed rooms and its figures. Loaded only with Commons. */
public final class CommonsTownView {
    private CommonsTownView() {}

    /** The rooms and figures of the town round {@code post}, or empty when it stands in none. */
    public static Optional<Part> of(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> {
            List<TownView.Room> rooms = new ArrayList<>();
            for (SettlementData.Town.PlacedRoom r : t.placedRooms) rooms.add(new TownView.Room(r.type(), r.min(), r.max(), r.freeBed()));
            return new Part(rooms, figures(t.settlement));
        });
    }

    /** What the Commons side adds. */
    public record Part(List<TownView.Room> rooms, TownView.Figures figures) {}

    static TownView.Figures figures(Settlement s) {
        Tier[] tiers = Tier.values();
        Tier next = s.tier.ordinal() + 1 < tiers.length ? tiers[s.tier.ordinal() + 1] : null;
        List<String> lacks = new ArrayList<>();
        int shortBy = 0;
        if (next != null) {
            shortBy = Math.max(0, next.population - s.population());
            for (String f : next.features) if (!s.features.contains(f)) lacks.add(f);
            lacks.sort(String::compareTo);
        }
        int mood = s.people.isEmpty() ? -1 : (int) Math.round(s.averageMood());
        return new TownView.Figures(s.population(), s.freeBedrooms, mood, s.tier.name().toLowerCase(java.util.Locale.ROOT),
                next == null ? "" : next.name().toLowerCase(java.util.Locale.ROOT), shortBy, List.copyOf(lacks));
    }
}
