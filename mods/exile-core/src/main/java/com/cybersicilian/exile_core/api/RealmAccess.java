package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile_core.ledger.RealmPage;
import net.minecraft.server.level.ServerPlayer;

/**
 * A character's place in the realm records, as the Ledger's Realm page shows it (#2318): Exile Legends keeps the
 * records and installs the live answer ({@link ExileServices#installRealm}). Without Legends the page stays empty.
 */
@FunctionalInterface
public interface RealmAccess {
    RealmAccess NONE = p -> RealmPage.EMPTY;

    /** The page for {@code p}'s character; {@link RealmPage#EMPTY} when the records do not know them. */
    RealmPage page(ServerPlayer p);
}
