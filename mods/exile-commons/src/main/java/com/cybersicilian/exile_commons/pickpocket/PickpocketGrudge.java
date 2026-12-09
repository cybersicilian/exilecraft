package com.cybersicilian.exile_commons.pickpocket;

import com.cybersicilian.exile.rules.pickpocket.PickpocketRules;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * A townsperson who catches a pickpocket holds a grudge (#1430): their relationship with the thief drops by
 * {@link Relationship.Event#THEFT}, softened by the thief's {@code pickpocketing.grudge_caught} bonus
 * ({@link PickpocketRules#grudgeDelta}). Exile Core's pickpocketing calls it; what the law does beyond that is #1427's.
 */
public final class PickpocketGrudge {
    private PickpocketGrudge() {}

    public static void init() {
        Pickpocket.addGrudge(PickpocketGrudge::hold);
    }

    static void hold(ServerLevel level, LivingEntity mark, ServerPlayer thief, double weight) {
        SettlementData data = SettlementData.get(level.getServer());
        person(data, mark.getUUID()).ifPresent(p -> {
            UUID id = Characters.id(thief);
            p.relationships.put(id, Relationship.clamp(p.relationship(id)
                    + PickpocketRules.grudgeDelta(Relationship.Event.THEFT.delta, weight)));
            Relationship.witness.felt(p, id, Relationship.Event.THEFT);   // word of it gets around (#1905)
            data.setDirty();
        });
    }

    private static Optional<Townsperson> person(SettlementData data, UUID id) {
        for (SettlementData.Town town : data.towns()) {
            Optional<Townsperson> p = town.settlement.person(id);
            if (p.isPresent()) return p;
        }
        return Optional.empty();
    }
}
