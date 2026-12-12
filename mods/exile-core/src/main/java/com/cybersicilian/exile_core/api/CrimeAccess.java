package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.crime.Crime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The law's door (docs/realms.md § R10). A mod that lets a player do something unlawful (pickpocketing, lockpicking,
 * theft, smuggling) reports it here with who saw it ({@link Sight#witnesses}); the law, which Exile Commons installs,
 * decides what follows (grudges, a bounty, guards, a fine, standing with the holding). Ownership is asked here too,
 * so every mod agrees on what is someone else's. The live instance is {@link ExileServices#crimes()}.
 */
public interface CrimeAccess {
    /** A crime happened at {@code pos}; {@code witnesses} are the UUIDs of those who saw it (empty: unseen). */
    void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> witnesses);

    /** Who owns the block at {@code pos} (a townsperson, a settlement, a house), so taking from it is a crime. */
    Optional<UUID> ownerOf(ServerLevel level, BlockPos pos);

    /**
     * The owner's name as players see it (a townsperson's name, a town's), for the look-at panel and container screens
     * (docs/crime/README.md step 1). Empty when the owner has no name to show.
     */
    default Optional<net.minecraft.network.chat.Component> ownerName(ServerLevel level, UUID owner) {
        return Optional.empty();
    }

    /**
     * Called when {@code by} takes {@code stack} from a stockpiled block at {@code pos}; stamps ownership and reports
     * theft if the stockpile belongs to someone else in a town.
     */
    default void lifted(ServerLevel level, BlockPos pos, net.minecraft.server.level.ServerPlayer by,
                        net.minecraft.world.item.ItemStack stack) {}

    /** Until the law is installed: nothing is owned and reports go nowhere. */
    CrimeAccess NONE = new CrimeAccess() {
        public void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> witnesses) {}

        public Optional<UUID> ownerOf(ServerLevel level, BlockPos pos) { return Optional.empty(); }
    };
}
