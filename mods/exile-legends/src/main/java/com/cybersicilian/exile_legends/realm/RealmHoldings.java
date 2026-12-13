package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile_legends.reeve.NoticePayloads.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The holdings a town stands in, as cards for its census board (#1420, docs/realms.md R1): the barony of its land and
 * who holds it, then each title it is sworn to up to the free one, then the baronies sworn to this one. Read from the
 * realm records ({@link RealmTrade#index}); no cards in a world without a history, or for a town on land the history
 * never surveyed. Names are the Ledger's Realm page's ({@link RealmPages.Names}).
 */
public final class RealmHoldings {
    /** Most titles a card row names above the barony, and most sworn to it; a tree is rarely deeper or wider. */
    static final int MOST_LIEGES = 3;
    static final int MOST_VASSALS = 4;

    private RealmHoldings() {}

    /** The town's holdings cards, the barony first. */
    public static List<Row> rows(MinecraftServer server, UUID town) {
        Optional<Index> found = RealmTrade.index(server);
        Optional<LandId> land = RealmTrade.land(server, town);
        if (found.isEmpty() || land.isEmpty()) return List.of();
        Index ix = found.get();
        Optional<Holding> barony = ix.barony(land.get());
        if (barony.isEmpty()) return List.of();
        RealmPages.Names n = new RealmPages.Names(ix, server);
        List<Row> rows = new ArrayList<>();
        Holding b = barony.get();
        rows.add(card(Items.WHITE_BANNER, "This land is the " + n.holding(b) + ", " + held(ix, n, b)
                + (b.liege().isPresent() ? "" : ", sworn to no one")));
        Holding at = b;
        for (int i = 0; i < MOST_LIEGES && at.liege().isPresent(); i++) {
            Holding liege = ix.holding(at.liege().get());
            if (liege == null) break;
            rows.add(card(Items.WRITABLE_BOOK, "Sworn to the " + n.holding(liege) + ", " + held(ix, n, liege)
                    + (liege.liege().isPresent() ? "" : ", a free realm")));
            at = liege;
        }
        List<Holding> sworn = ix.vassals(b);
        for (int i = 0; i < Math.min(MOST_VASSALS, sworn.size()); i++) {
            Holding v = sworn.get(i);
            rows.add(card(Items.PAPER, "The " + n.holding(v) + " is sworn to it, " + held(ix, n, v)));
        }
        return rows;
    }

    private static String held(Index ix, RealmPages.Names n, Holding h) {
        Optional<Person> holder = h.holder().map(ix::person).filter(Person::alive);
        return holder.map(p -> "held by " + n.person(p.id()) + " of " + n.house(p.house())).orElse("with no holder");
    }

    private static Row card(net.minecraft.world.item.Item icon, String line) {
        return new Row("", new ItemStack(icon), 0, true, Component.literal(line));
    }
}
