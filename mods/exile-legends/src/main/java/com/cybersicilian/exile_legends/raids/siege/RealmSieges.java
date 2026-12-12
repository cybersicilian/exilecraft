package com.cybersicilian.exile_legends.raids.siege;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.PendingSiege;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinition;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import com.cybersicilian.exile_legends.realm.RealmTrade;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Realm sieges played on screen (#1910, docs/plans/tower-defence-deepening.md P5): consumes
 * {@link RealmEvent.SiegeRaised} when a player stands near the besieged town, heralds a two-night siege bought from
 * the attacker culture's muster ({@link SiegeDefinitions}) targeting the town's standard, and reports the resulting
 * {@link com.cybersicilian.exile.rules.realm.world.SiegeOutcome} back through {@link InvasionManager}.
 */
public final class RealmSieges {
    /** Same player-proximity radius as {@code RealmSeasons.NEAR}. */
    private static final double NEAR = 2.0 * SettlementData.TOWN_RADIUS;

    private RealmSieges() {}

    /** Consumes a {@link RealmEvent.SiegeRaised} from a live season turn; heralds an on-screen siege if a player is near. */
    public static boolean raised(MinecraftServer server, RealmEvent.SiegeRaised event, RealmState state) {
        if (state == null) return false;
        PendingSiege siege = event.siege();
        LandId land = event.head().where();
        String overworld = Level.OVERWORLD.location().toString();
        SettlementData.Town target = null;
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            if (!overworld.equals(t.dimension)) continue;
            Optional<LandId> tLand = RealmTrade.land(server, t.settlement.id);
            if (tLand.isEmpty() || !tLand.get().equals(land)) continue;
            BlockPos c = t.center;
            if (server.overworld().getNearestPlayer(c.getX(), c.getY(), c.getZ(), NEAR, false) != null) {
                target = t;
                break;
            }
        }
        if (target == null) return false;
        String culture = attackerCulture(state, siege);
        return raiseAt(server, target, culture, siege.war().v(), siege.town().v());
    }

    /** Heralds an on-screen realm siege at {@code town} for attacker {@code culture} and war/town ids. */
    public static boolean raiseAt(MinecraftServer server, SettlementData.Town town, String culture,
                                  int warId, int townId) {
        InvasionData data = InvasionData.get(server);
        if (data.busy() || RaidData.get(server).active != null) return false;
        Optional<InvasionDefinition> def = SiegeDefinitions.INSTANCE.forCulture(culture);
        if (def.isEmpty()) return false;
        InvasionManager.heraldSiege(server, data, def.get(), town, ChronicleData.day(server), warId, townId);
        return true;
    }

    private static String attackerCulture(RealmState state, PendingSiege siege) {
        for (War w : state.wars()) {
            if (!w.id().equals(siege.war())) continue;
            for (House h : state.houses()) {
                if (h.id().equals(w.attacker())) return h.culture().v();
            }
        }
        return "";
    }
}
