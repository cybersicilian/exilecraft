package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_core.api.LandSurveyor;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.RealmLands;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** The overworld's regions as the realm history's lands, read on a thread of its own once the drainage plan stands. */
final class RealmSurveyor implements LandSurveyor {
    @Override
    public Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Geography geo = Places.of(level);
        int radius = RingInstaller.borderRadius();
        if (geo == null || radius <= 0) {
            return Optional.empty();
        }
        return Optional.of(CompletableFuture.supplyAsync(() -> {
            Drainage.await(level);
            return RealmLands.survey(geo, radius);
        }, work -> Thread.ofPlatform().daemon().name("Exile-Lands").priority(Thread.MIN_PRIORITY).start(work)));
    }

    @Override
    public Optional<String> regionAt(ServerLevel level, BlockPos at) {
        Geography geo = Places.of(level);
        return geo == null ? Optional.empty() : geo.keyNow(at.getX(), at.getZ()).map(k -> k.id());
    }
}
