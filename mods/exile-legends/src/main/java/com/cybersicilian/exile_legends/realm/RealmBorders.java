package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The realms' borders as the roads meet them (#1914): the land at a place, which realm holds it and its arms, and the
 * law on goods carried from one land into another ({@link TradeLaw}). Read from the records the simulation last sent,
 * as {@link RealmTrade} reads them for the towns' trade, so a toll post and the towns behind it keep one law. Empty
 * without a history or a simulation, where every road is free.
 */
public final class RealmBorders {
    private RealmBorders() {}

    /** Whether this world has a history the simulation has sent, so realms hold land and keep borders. */
    public static boolean ready(MinecraftServer server) {
        return RealmTrade.index(server).isPresent();
    }

    /** The surveyed land at a place in the overworld. */
    public static Optional<LandId> landAt(ServerLevel level, BlockPos at) {
        return RealmTrade.landAt(level.getServer(), level, at).map(Land::id);
    }

    /** The land a Commons town stands on. */
    public static Optional<LandId> landOf(MinecraftServer server, UUID town) {
        return RealmTrade.land(server, town);
    }

    /** The law on goods carried from one land into another today. */
    public static Optional<TradeLaw.Passage> passage(MinecraftServer server, LandId from, LandId to) {
        return RealmTrade.index(server).map(ix -> TradeLaw.between(ix, from, to));
    }

    /** The realm holding a land, as its house's id; empty where no realm holds it. */
    public static Optional<String> realm(MinecraftServer server, LandId land) {
        return RealmTrade.index(server).flatMap(ix -> ix.realmHouse(land)).map(h -> String.valueOf(h.v()));
    }

    /** The arms of the realm holding a land, from its house's banner seed. */
    public static Optional<Arms> arms(MinecraftServer server, LandId land) {
        return RealmTrade.index(server).flatMap(ix -> ix.realmHouse(land).map(h -> Arms.of(ix.house(h).bannerSeed())));
    }

    /** The Commons town in a land nearest a place: the one that keeps a toll taken there for goods entering it. */
    public static Optional<SettlementData.Town> townIn(MinecraftServer server, LandId land, BlockPos near) {
        String overworld = Level.OVERWORLD.location().toString();
        return java.util.stream.StreamSupport.stream(SettlementData.get(server).towns().spliterator(), false)
                .filter(t -> t.dimension.equals(overworld))
                .filter(t -> landOf(server, t.settlement.id).filter(land::equals).isPresent())
                .min(Comparator.comparingDouble(t -> t.center.distSqr(near)));
    }
}
