package io.github.stainlessstasis.satiscraftory.resource_scan;

import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Whether a player's resource scan reads how much ore a chunk holds, or only whether the kind is there (#2370). On its
 * own Satiscraftory reads richness for everyone; a pack installs its own rule (Exile's: the Mining level that Act 6's
 * prospecting asks). Read once per scan, on the server, so the rule costs nothing per tick.
 */
public final class ScanReading {
    private static volatile Predicate<ServerPlayer> richness = p -> true;

    private ScanReading() {}

    public static void install(Predicate<ServerPlayer> readsRichness) {
        richness = Objects.requireNonNull(readsRichness);
    }

    public static boolean readsRichness(ServerPlayer player) {
        return richness.test(player);
    }
}
