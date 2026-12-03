package com.cybersicilian.exile_commons.law;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * The courts above a town (docs/crime/realm.md): the barony whose land it stands on, the duchy that barony is sworn
 * to, the kingdom over that. Commons knows towns, not realms, so a realm mod installs the answer ({@link #install}:
 * Exile Legends, from the realms' records). Without one every town stands alone, as before.
 */
public final class Courts {
    /**
     * One court: its id (stable for the realm's holding), its name as players read it, how far above the town it sits
     * (1: the town's own lord) and the town its seat is, where its dungeon is kept.
     */
    public record Court(UUID id, Component name, int depth, Optional<UUID> seat) {}

    /** Answers which courts stand over a town or a place. Asked often (every guard's look), so keep it cheap. */
    public interface Provider {
        /** The courts over {@code town}, nearest first; empty when no realm holds its land. */
        List<Court> over(ServerLevel level, UUID town);

        /** The courts over open land at {@code pos}, nearest first: where bounty hunters ride. */
        List<Court> at(ServerLevel level, BlockPos pos);
    }

    private static final Provider NONE = new Provider() {
        @Override
        public List<Court> over(ServerLevel level, UUID town) {
            return List.of();
        }

        @Override
        public List<Court> at(ServerLevel level, BlockPos pos) {
            return List.of();
        }
    };

    private static volatile Provider provider = NONE;

    private Courts() {}

    /** Called once by the realm mod during setup. */
    public static void install(Provider p) {
        provider = java.util.Objects.requireNonNull(p);
    }

    /** The provider now, so a test can put it back after installing its own. */
    public static Provider installed() {
        return provider;
    }

    public static List<Court> over(ServerLevel level, UUID town) {
        return provider.over(level, town);
    }

    public static List<Court> at(ServerLevel level, BlockPos pos) {
        return provider.at(level, pos);
    }
}
