package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile.rules.crime.FenceRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Fences (docs/crime/stores.md): the only buyers of stolen goods. A fence is a specialist ({@code exile_commons:fence})
 * who moves into a town or city once crimes have reached its law ({@link FenceRules#arrives}). Their verb opens the
 * sale ({@link FenceSale}) or, at Fencing 45 with marked goods in hand, washes the mark off ({@link FenceVerb}).
 */
public final class Fences {
    /** The fence's specialist id, and its verb's. */
    public static final ResourceLocation FENCE = ExileCommons.id("fence");
    static final String ID = FENCE.toString();
    /** The arrival kind that waits on crime: a town or larger where enough crimes reached the law. */
    public static final String ARRIVAL = "underworld";

    private Fences() {}

    /** Called once from {@code LawInit}. */
    public static void init(IEventBus modBus) {
        Verbs.register(ID, new FenceVerb());
        SpecialistArrivals.registerKind(ARRIVAL, Fences::need);
        Law.listen(FenceData::heard);
        FenceSale.init();
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(FenceGameTest.class));
    }

    /** The fence living in {@code town}: its townsperson id, which is also its body's UUID. */
    public static Optional<UUID> fenceIn(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town).flatMap(t -> t.settlement.people.stream()
                .filter(p -> ID.equals(p.specialist)).map(p -> p.id).findFirst());
    }

    /** The Census Board's line for a fence not yet come: crimes carried to the law here, in a town or larger. */
    private static SpecialistArrivals.Need need(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival) {
        int crimes = FenceData.get(level.getServer()).crimes(town.settlement.id);
        boolean big = town.settlement.tier.ordinal() >= Tier.TOWN.ordinal();
        return new SpecialistArrivals.Need(Component.translatable("exile_commons.arrival.underworld",
                Math.min(crimes, FenceRules.CRIMES_TO_ARRIVE), FenceRules.CRIMES_TO_ARRIVE), FenceRules.arrives(big, crimes));
    }
}
