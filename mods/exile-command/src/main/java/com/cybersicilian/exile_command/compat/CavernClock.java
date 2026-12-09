package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.role.growth.LampDay;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_command.role.work.LampRound;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import java.util.function.BiPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * A cavern town's lamp-day as its clock in Commons (#2758, docs/cavern-towns.md § Living below): a town with lamps
 * lives by the surface sun over them ({@link LampDay#timeOfDay}), so its folk sleep, keep shop and are raided by it
 * and not by the Undergarden's fixed sky. And a lamplighter whose lamps are due is called out of bed for the round
 * ({@link LampRound}). Installed once, only with Commons loaded.
 */
public final class CavernClock {
    /** The source this installs: a town's lamp-day, NaN for a town without lamps. */
    public static final TownClock.Source SOURCE = CavernClock::timeOfDay;

    private CavernClock() {
    }

    public static void install() {
        TownClock.install(SOURCE);
        BiPredicate<ServerLevel, com.cybersicilian.exile_commons.world.TownspersonEntity> was = TownClock.CALLED_OUT;
        TownClock.CALLED_OUT = (level, person) -> was.test(level, person)
                || Duties.LAMPLIGHTER.equals(person.outfit()) && person.home() != null && LampRound.dueAt(level, person.home());
    }

    static double timeOfDay(ServerLevel level, SettlementData.Town town) {
        ServerLevel at = level.dimension().location().toString().equals(town.dimension) ? level : levelOf(level, town.dimension);
        if (at == null) return Double.NaN;
        return TownBuilds.get(at).existing(town.settlement.id).map(t -> LampDay.timeOfDay(at, t)).orElse(Double.NaN);
    }

    private static ServerLevel levelOf(ServerLevel any, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : any.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }
}
