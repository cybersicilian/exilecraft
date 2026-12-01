package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_core.naming.PeopleNames;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/**
 * A town's name from where it stands, when a world-generation mod offers one: Exile Wilderness sends its settlement
 * namer over IMC ("settlement_names": level, position -> names best first), so a village on the Ashbourne becomes
 * Ashford, the name its discovery title already shows. Without it, or when every offered name is taken, TownNames
 * picks a Settler place name from Exile Core's name engine (docs/naming.md). IMC keeps Commons free of the
 * world-generation mod at compile time.
 */
public final class PlaceNamer {
    private static volatile BiFunction<ServerLevel, BlockPos, List<String>> namer;

    private PlaceNamer() {
    }

    @SuppressWarnings("unchecked")
    public static void onImc(InterModProcessEvent event) {
        event.getIMCStream("settlement_names"::equals).forEach(msg -> {
            if (msg.messageSupplier().get() instanceof BiFunction<?, ?, ?> f) {
                namer = (BiFunction<ServerLevel, BlockPos, List<String>>) f;
            }
        });
    }

    /** The place's first untaken name, or TownNames' pick. */
    public static String name(ServerLevel level, BlockPos center, Collection<String> taken) {
        BiFunction<ServerLevel, BlockPos, List<String>> f = namer;
        if (f != null) {
            Set<String> used = taken.stream().map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
            try {
                for (String n : f.apply(level, center)) {
                    if (!used.contains(n.toLowerCase(Locale.ROOT))) {
                        return n;
                    }
                }
            } catch (RuntimeException e) {
                // A namer that fails must not stop a town being founded.
            }
        }
        return TownNames.pick(PeopleNames.peoples(), level.getSeed() ^ center.asLong(), taken);
    }
}
