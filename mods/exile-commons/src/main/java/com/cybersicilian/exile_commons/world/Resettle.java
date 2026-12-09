package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * People set free somewhere that is no town (Thanok's Runehands after the rising, #2267) moving into towns, one at a
 * time, through {@link Migration}: each goes to the happiest town in reach with a free bedroom, a friendly one counted
 * happier, as any migrant does; past the road's reach, to the nearest such town. Only towns {@code takes} accepts are
 * considered (for the Runehands, cavern towns: {@link #CAVERN_TOWNS}; docs/cavern-towns.md § Ties, #2663). They come
 * from nowhere happy (mood 0), so any town at {@link Migration#MOOD_MARGIN} or better is a better life. Each takes a
 * bedroom ({@link Settlement#settle}) and is of {@code species}; the town's day step spawns them.
 */
public final class Resettle {
    /** The towns freed deep folk go to: those whose site is a hollow underground. */
    public static final Predicate<Settlement> CAVERN_TOWNS = s -> s.features.contains(Settlement.CAVERN);

    private Resettle() {
    }

    /** Settles up to {@code count} freed people of {@code species} from {@code from}; returns how many found a bed. */
    public static int freed(ServerLevel level, BlockPos from, String species, int count, Predicate<Settlement> takes) {
        SettlementData data = SettlementData.get(level.getServer());
        String dim = level.dimension().location().toString();
        Migration.Place origin = new Migration.Place(new UUID(0, 0), from.getX(), from.getZ(), 0, 0);
        int settled = 0;
        for (int i = 0; i < count; i++) {
            List<Migration.Place> places = new ArrayList<>();
            for (SettlementData.Town t : data.towns()) {
                if (t.dimension.equals(dim) && takes.test(t.settlement)) places.add(place(t));
            }
            Optional<SettlementData.Town> to = choose(origin, places).flatMap(p -> data.town(p.id()));
            if (to.isEmpty()) break;
            Townsperson newcomer = new Townsperson(UUID.randomUUID(), null);
            newcomer.species = species;
            if (!to.get().settlement.settle(newcomer)) break;
            settled++;
        }
        if (settled > 0) data.setDirty();
        return settled;
    }

    /** Where one freed person goes: Migration's pick, else the nearest town with a free bedroom; empty when none has one. */
    public static Optional<Migration.Place> choose(Migration.Place from, Collection<Migration.Place> towns) {
        return Migration.destination(from, towns, Set.of()).or(() -> towns.stream()
                .filter(p -> p.freeBedrooms() > 0)
                .min(Comparator.comparingDouble(p -> Migration.distance(from, p))));
    }

    private static Migration.Place place(SettlementData.Town t) {
        return new Migration.Place(t.settlement.id, t.center.getX(), t.center.getZ(), t.settlement.averageMood(),
                t.settlement.freeBedrooms);
    }
}
