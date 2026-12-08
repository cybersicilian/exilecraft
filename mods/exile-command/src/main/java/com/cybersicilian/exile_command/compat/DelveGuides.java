package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.delve.RouteSlip;
import com.cybersicilian.exile_command.delve.WaysDown;
import com.cybersicilian.exile_command.role.growth.Settlements;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.resident.verbs.Verb;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A cavern town's guide (#2663, docs/cavern-towns.md § Delve): the Delve Guide specialist
 * ({@code data/exile_command/exile/townsfolk/delve_guide.json}) comes to cavern hamlets and hubs (the arrival kind
 * {@value #ARRIVAL}) and their verb ({@value #VERB}) sells a route slip to the nearest way down they know
 * ({@link WaysDown}): the fee in coins on the button, the slip into your pack, the coins to the town. Nothing to sell
 * where no way is known. Their talk box also hires them to walk you there ({@link GuideWalk}, #2764).
 */
public final class DelveGuides {
    public static final String ARRIVAL = "cavern_town", VERB = "exile_command:route";
    /** The slip's price in copper when the guide's JSON sets none, before the price level and their mood. */
    static final long FEE = 40;

    private DelveGuides() {
    }

    /** Wires the arrival kind and the verb into Commons (only once it is loaded). */
    public static void install() {
        SpecialistArrivals.registerKind(ARRIVAL, DelveGuides::need);
        Verbs.register(VERB, new Route());
        com.cybersicilian.exile_commons.world.TownTopics.register(new GuideWalk()); // hire them to walk you there (#2764)
    }

    /** A cavern hamlet or hub: a guide's town. */
    static SpecialistArrivals.Need need(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival) {
        return new SpecialistArrivals.Need(Component.translatable("exile_command.arrival.cavern_town"), guides(level, town));
    }

    static boolean guides(ServerLevel level, SettlementData.Town town) {
        if (!town.settlement.features.contains(Settlement.CAVERN)) return false;
        return TownBuilds.get(level).existing(town.settlement.id)
                .map(t -> t.size != null && t.size != Settlements.Size.STEADING).orElse(false);
    }

    /** Where a town's ways are reckoned from: its mouth when it has one, else its centre. */
    static BlockPos from(ServerLevel level, SettlementData.Town town) {
        return TownBuilds.get(level).existing(town.settlement.id).map(t -> t.mouth).orElse(town.center);
    }

    /** The guide's verb: a route slip to the nearest way down, for a fee. */
    static final class Route implements Verb {
        @Override
        public Component label(Context c) {
            return Component.translatable("exile_command.verb.route.button");
        }

        @Override
        public List<ItemStack> icons(Context c) {
            return way(c).isPresent() ? Purse.asCoins(fee(c)) : List.of();
        }

        @Override
        public Component press(Context c) {
            Optional<WaysDown.Way> way = way(c);
            if (way.isEmpty()) return Component.translatable("exile_command.verb.route.none");
            long fee = fee(c);
            if (!Purse.pay(c.player(), fee)) {
                Cue.no(c.player(), c.entity(), Why.EMPTY);
                return Component.translatable("exile_command.verb.route.short");
            }
            c.town().settlement.market.addTreasury(fee);
            ItemStack slip = RouteSlip.of(way.get());
            if (!c.player().getInventory().add(slip)) c.player().drop(slip, false);
            int blocks = (int) Math.round(way.get().across(c.player().blockPosition()));
            return Component.translatable("exile_command.verb.route.done", way.get().name(), blocks);
        }

        private static Optional<WaysDown.Way> way(Context c) {
            return WaysDown.nearest(c.level(), from(c.level(), c.town()));
        }

        private static long fee(Context c) {
            return Verbs.price(c, c.spec().copper() > 0 ? c.spec().copper() : FEE);
        }
    }
}
