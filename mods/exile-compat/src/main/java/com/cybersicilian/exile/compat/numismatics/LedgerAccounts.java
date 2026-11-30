package com.cybersicilian.exile.compat.numismatics;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Numismatics' bank accounts kept on the Exile Commons Town Ledger (#507): an account id (a player's UUID, or a Blaze
 * Banker's) is the same id in every town's {@code accounts}, and its balance is the sum over the towns, so a card spends
 * what its holder has banked anywhere. A rise is banked at the town holding most of the account (the first town when
 * none does yet); a fall is taken from the richest towns first. Before any town is founded the Ledger has nowhere to keep
 * money and Numismatics keeps its own balance; {@code BankAccountMixin} moves it in once there is a town.
 */
public final class LedgerAccounts {
    private LedgerAccounts() {}

    /** The Town Ledger, or empty with no server running or no town founded yet. */
    public static Optional<SettlementData> ledger() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return Optional.empty();
        SettlementData data = SettlementData.get(server);
        return data.towns().iterator().hasNext() ? Optional.of(data) : Optional.empty();
    }

    /** The account's balance in copper, summed over every town. */
    public static long balance(SettlementData data, UUID id) {
        long sum = 0;
        for (Town t : data.towns()) sum = Math.addExact(sum, t.accounts.getOrDefault(id, 0L));
        return sum;
    }

    /** Sets the account to {@code copper} in all, banking a rise or taking a fall as the class comment says. */
    public static void set(SettlementData data, UUID id, long copper) {
        long delta = copper - balance(data, id);
        if (delta > 0) {
            data.deposit(bankTown(data, id), id, delta);
        } else if (delta < 0) {
            withdraw(data, id, -delta);
        }
    }

    private static Town bankTown(SettlementData data, UUID id) {
        Town best = null;
        long most = 0;
        for (Town t : data.towns()) {
            long have = t.accounts.getOrDefault(id, 0L);
            if (best == null || have > most) {
                best = t;
                most = have;
            }
        }
        return best;
    }

    private static void withdraw(SettlementData data, UUID id, long copper) {
        List<Town> holding = new ArrayList<>();
        for (Town t : data.towns()) if (t.accounts.getOrDefault(id, 0L) > 0) holding.add(t);
        holding.sort(Comparator.comparingLong((Town t) -> t.accounts.get(id)).reversed());
        long left = copper;
        for (Town t : holding) {
            if (left == 0) break;
            long have = t.accounts.get(id);
            long take = Math.min(have, left);
            t.accounts.put(id, have - take);
            left -= take;
        }
        data.setDirty();
    }
}
