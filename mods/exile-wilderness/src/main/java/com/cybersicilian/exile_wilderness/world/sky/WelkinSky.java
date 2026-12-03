package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile.rules.weather.CloudSea;
import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Welkin's own weather (#1608, docs/welkin.md "Storms over the cloud sea"). No rain falls above the clouds, but
 * thunderheads ({@link CloudSea}) tower out of the sea near players, readiest over the summits that break it, drift
 * with the wind and flash: lightning on a peak inside one, in the cloud top over open sea. The flashes are light and
 * sound only; the danger is the pack's own rule that lightning seeks metal under any thunderstorm (Core's
 * {@code SkyHooks}). Installed for the Welkin alone ({@link Sky#install(net.minecraft.resources.ResourceKey,
 * Sky.Source)}), so the Storm Lens, a storm-watch's call of the Gale Orrery and sleeping through a storm work up here,
 * where the weather engine (overworld-only) has none. The wind is the overworld's at the same column. Cells live in
 * memory and are gone after a restart: weather, not world.
 */
public final class WelkinSky implements Sky.Source {
    public static final WelkinSky INSTANCE = new WelkinSky();

    private static final CloudSea.Config CONFIG = CloudSea.Config.welkin(Welkin.SEA_TOP);
    /** A summoned thunderhead: at full strength at once, five minutes before it fades over the last one or two. */
    private static final int SUMMONED_LIFE = 400, SUMMONED_AGE = 100;
    private static final double SUMMONED_RADIUS = 96;
    /** Drift is the wind's, capped so a cell stays a while over what it formed on (blocks a second). */
    private static final double MAX_DRIFT = 1.5;

    private List<CloudSea.Cell> cells = List.of();
    private long nextId = 1;
    private long seconds;

    private WelkinSky() {}

    /** Installs the Welkin's weather and its tick (from {@link SkyLayer}). */
    static void register() {
        Sky.install(Welkin.LEVEL, INSTANCE);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WelkinSky::onLevelTick);
    }

    /** Forgets every cell (server stopped). */
    static void reset() {
        INSTANCE.cells = List.of();
        INSTANCE.nextId = 1;
        INSTANCE.seconds = 0;
    }

    /** The thunderheads now (for {@link SeaStorms}, which shows them to players). */
    List<CloudSea.Cell> cells() { return cells; }

    @Override
    public boolean precipitating(Level level, BlockPos pos) { return false; }

    @Override
    public Vec3 wind(Level level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null) return Vec3.ZERO;
        ServerLevel overworld = server.overworld();
        return Sky.source(overworld).wind(overworld, pos);
    }

    @Override
    public List<Storm> storms(Level level, BlockPos pos, double radius) {
        return CloudSea.storms(cells, pos.getX() + 0.5, pos.getZ() + 0.5, radius);
    }

    @Override
    public void summonThunder(ServerLevel level, BlockPos pos) {
        List<CloudSea.Cell> next = new ArrayList<>(cells);
        next.add(new CloudSea.Cell(nextId++, pos.getX() + 0.5, pos.getZ() + 0.5, SUMMONED_RADIUS, 0, 0,
                SUMMONED_AGE, SUMMONED_LIFE));
        cells = List.copyOf(next);
    }

    @Override
    public void clearStorms(ServerLevel level, BlockPos pos) {
        cells = cells.stream().filter(c -> !c.covers(pos.getX() + 0.5, pos.getZ() + 0.5)).toList();
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Welkin.is(level) || level.getGameTime() % 20 != 0) return;
        INSTANCE.second(level);
    }

    /** One second of the sea's weather: cells age and drift, players' skies may build one, cells flash. */
    private void second(ServerLevel level) {
        seconds++;
        List<CloudSea.Cell> next = new ArrayList<>(CloudSea.age(cells, 1));
        List<ServerPlayer> players = level.players();
        RandomSource random = level.getRandom();
        RandomGenerator rng = random::nextLong;
        for (int i = 0; i < players.size(); i++) {
            // each player's chance comes round once a minute, staggered so a party doesn't all roll at once
            if ((seconds + i * 17L) % CONFIG.every() != 0) continue;
            ServerPlayer p = players.get(i);
            if (p.isSpectator()) continue;
            Vec3 wind = wind(level, p.blockPosition()).scale(20);
            double speed = wind.horizontalDistance();
            if (speed > MAX_DRIFT) wind = wind.scale(MAX_DRIFT / speed);
            CloudSea.build(CONFIG, next, p.getX(), p.getZ(), SkyWiring::ground, rng, nextId, wind.x, wind.z)
                    .ifPresent(c -> {
                        next.add(c);
                        nextId++;
                    });
        }
        cells = List.copyOf(next);
        for (CloudSea.Cell c : cells) {
            if (random.nextDouble() < CloudSea.flashChance(CONFIG, c)) flash(level, c, random);
        }
    }

    /** A bolt somewhere under {@code c}: on the ground where a peak stands in it, else in the cloud top. Light and sound. */
    private static void flash(ServerLevel level, CloudSea.Cell c, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2, dist = Math.sqrt(random.nextDouble()) * c.radius();
        int x = (int) Math.floor(c.x() + Math.cos(angle) * dist), z = (int) Math.floor(c.z() + Math.sin(angle) * dist);
        if (!level.hasChunk(x >> 4, z >> 4)) return;
        int y = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), Welkin.SEA_TOP - 2);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(x + 0.5, y, z + 0.5);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }
}
