package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_core.api.LandSurveyor;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.RealmLands;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The overworld's regions as the realm history's lands, read once the drainage plan stands: on a thread of its own, which
 * hands each region's terrain to a pool of low-priority threads (all the cores but two: the Mac is load-sensitive) and
 * puts the lands together in order (RealmLands). The pool is shut when the survey ends. The log gets each part's time
 * (the sweep that finds the regions, then reading them), so the slow one shows.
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
            long began = System.nanoTime();
            AtomicLong swept = new AtomicLong();   // when the first region was read, so the sweep was done
            ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors() - 2),
                    Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).name("Exile-Lands-", 1).factory());
            try {
                // Ore bodies, cave mouths, vents and structure starts (#1674), read now that the plan stands.
                java.util.List<com.cybersicilian.exile_wilderness.geo.SeedSource> sources = SeedSources.of(level, geo);
                long sourcesReady = System.nanoTime();
                LandSurvey survey = RealmLands.survey(geo, radius, pool, new RealmLands.Progress() {
                    @Override
                    public void found(int done, int total) {
                        progress.found(done, total);
                    }

                    @Override
                    public void read(int done, int total) {
                        swept.compareAndSet(0, System.nanoTime());
                        progress.read(done, total);
                    }
                }, sources);
                java.util.Map<com.cybersicilian.exile.rules.realm.world.Feature.Kind, Integer> kinds =
                        new java.util.EnumMap<>(com.cybersicilian.exile.rules.realm.world.Feature.Kind.class);
                survey.lands().forEach(l -> l.features().forEach(f -> kinds.merge(f.kind(), 1, Integer::sum)));
                ExileWilderness.LOGGER.info("Land survey: features by kind {}", kinds);
                long end = System.nanoTime();
                long mid = swept.get() == 0 ? end : swept.get();
                ExileWilderness.LOGGER.info("Land survey: {} lands within {} blocks; the sweep {} s, reading the regions {} s",
                        survey.lands().size(), radius, seconds(mid - began), seconds(end - mid));
                ExileWilderness.LOGGER.info("Land survey: seed-source setup {} s; sweep and ordered region construction {} s",
                        seconds(sourcesReady - began), seconds(mid - sourcesReady));
                return survey;
            } finally {
                pool.shutdown();
            }
        }, work -> Thread.ofPlatform().daemon().name("Exile-Lands").priority(Thread.MIN_PRIORITY).start(work)));
    }

    private static String seconds(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1e9);
    }

    @Override
    public Optional<String> regionAt(ServerLevel level, BlockPos at) {
        Geography geo = Places.of(level);
        return geo == null ? Optional.empty() : geo.keyNow(at.getX(), at.getZ()).map(k -> k.id());
    }

    @Override
    public Optional<String> landmarkAt(ServerLevel level, BlockPos at) {
        return LandmarkDiscovery.nameAt(level, at);
    }
}
