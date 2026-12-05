package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_core.api.LandSurveyor;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.RealmLands;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The overworld's regions as the realm history's lands, read once the drainage plan stands: on a thread of its own, which
 * hands each region's terrain to a pool of low-priority threads (all the cores but two: the Mac is load-sensitive) and
 * puts the lands together in order (RealmLands). The pool is shut when the survey ends.
 */
final class RealmSurveyor implements LandSurveyor {
    @Override
    public Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server, Progress progress) {
        ServerLevel level = server.overworld();
        Geography geo = Places.of(level);
        int radius = RingInstaller.borderRadius();
        if (geo == null || radius <= 0) {
            return Optional.empty();
        }
        return Optional.of(CompletableFuture.supplyAsync(() -> {
            Drainage.await(level);
            ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors() - 2),
                    Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).name("Exile-Lands-", 1).factory());
            try {
                return RealmLands.survey(geo, radius, pool, new RealmLands.Progress() {
                    @Override
                    public void found(int done, int total) {
                        progress.found(done, total);
                    }

                    @Override
                    public void read(int done, int total) {
                        progress.read(done, total);
                    }
                });
            } finally {
                pool.shutdown();
            }
        }, work -> Thread.ofPlatform().daemon().name("Exile-Lands").priority(Thread.MIN_PRIORITY).start(work)));
    }

    @Override
    public Optional<String> regionAt(ServerLevel level, BlockPos at) {
        Geography geo = Places.of(level);
        return geo == null ? Optional.empty() : geo.keyNow(at.getX(), at.getZ()).map(k -> k.id());
    }
}
