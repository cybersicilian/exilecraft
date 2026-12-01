package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.ResidentBodies;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Faction envoys (#1281, docs/mob-uses-and-factions.md § 4): when a town's standing with an open faction reaches
 * friendly, one member moves in as a resident with a shop of the faction's goods. All of it rides Commons' resident
 * system; this only answers its four questions for an envoy ({@link Faction.Envoy}, named by the faction file):
 * <ul>
 *   <li>arrival kind {@code faction} (the townsfolk file's {@code "arrival": {"kind": "faction", "flag": "<faction>"}}):
 *       ready while the town is friendly or allied, so it moves in at the next dawn with a free bedroom;</li>
 *   <li>its body: the faction's member, marked {@link FactionHooks#ROLE} {@code resident} (its death costs the town
 *       {@code RESIDENT_KILLED}) and, with a role, Exile Command's role hint (the Umvuthana crane is a medic);</li>
 *   <li>its shop closes while the town is hostile with the faction; the resident stays housed;</li>
 *   <li>a sale at its shop is trade with the faction ({@code TRADE}).</li>
 * </ul>
 */
public final class Envoys {
    /** Exile Command reads this persistent-data key for a mob's role (its {@code Roles.HINT}). */
    static final String ROLE_HINT = "exile_command.role";
    /** Persistent-data key on an envoy's body: its faction's id. */
    static final String FACTION = "exile_legends.faction";

    private Envoys() {
    }

    public static void register() {
        SpecialistArrivals.registerKind("faction", Envoys::need);
        ResidentBodies.register(Envoys::body);
        TownShop.closeWhen((level, town, person) -> faction(person)
                .map(f -> FactionStandings.get(level.getServer()).tier(town.settlement.id, f) == FactionStanding.Tier.HOSTILE)
                .orElse(false));
        TownShop.onSale(Envoys::sold);
    }

    /** The faction whose envoy this townsperson is. */
    static Optional<Faction> faction(Townsperson person) {
        return Factions.INSTANCE.ofResident(person.specialist);
    }

    /** Waits for friendly standing with the faction named in the arrival's {@code flag}. */
    static SpecialistArrivals.Need need(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival) {
        Optional<Faction> f = arrival.flag().flatMap(Factions.INSTANCE::get);
        if (f.isEmpty()) {
            return new SpecialistArrivals.Need(Component.translatable("exile_legends.arrival.faction_missing",
                    arrival.flag().orElse("?")), false);
        }
        return new SpecialistArrivals.Need(Component.translatable("exile_legends.arrival.faction", f.get().name()),
                FactionStandings.get(level.getServer()).tier(town.settlement.id, f.get()).spares());
    }

    /** The envoy's body: its faction's member, marked as the town's resident and given its extra role. */
    @Nullable
    static Mob body(ServerLevel level, SettlementData.Town town, Townsperson person) {
        Optional<Faction> f = faction(person);
        if (f.isEmpty() || f.get().envoy().isEmpty()) return null;
        Faction.Envoy envoy = f.get().envoy().get();
        if (!(EntityType.byString(envoy.entity()).map(t -> t.create(level)).orElse(null) instanceof Mob mob)) return null;
        mob.getPersistentData().putString(FactionHooks.ROLE, "resident");
        mob.getPersistentData().putString(FACTION, f.get().id());
        if (!envoy.role().isEmpty()) mob.getPersistentData().putString(ROLE_HINT, envoy.role());
        return mob;
    }

    static void sold(ServerLevel level, SettlementData.Town town, Townsperson person, @Nullable Player customer) {
        faction(person).ifPresent(f -> FactionHooks.step(level, town, f, FactionStanding.Event.TRADE,
                customer == null ? List.of() : List.of(customer.getUUID())));
    }
}
