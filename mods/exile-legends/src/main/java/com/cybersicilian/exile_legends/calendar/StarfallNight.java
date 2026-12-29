package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile.rules.calendar.StarfallNights;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_frontier.boss.StarStreak;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Starfall Night, the 7th of Reaping (docs/calendar.md, #1641): the night the stars came down in year 1. Once the
 * Tolling Ring has fallen (Act 1 on), that night is a Starfall night for certain: over every overworld player under
 * the open sky shards streak across the sky ({@link StarStreak}, the Ring's own stars), a few come down as fallen stars
 * ({@link FallenStars#drop}, which fade at dawn as every fallen star does), and O19 "Starfall Night" plays over the
 * ground track until dawn (docs/score-and-scenes.md, moment 9), on the Event layer so the ground's own changes can't
 * cover it. Besides the feast's certain night, about one night a
 * month is a random Starfall night ({@link StarfallNights}, #3276), rolled from the world's seed and the calendar day,
 * through the same code.
 */
final class StarfallNight {
    static final String FEAST = "starfall_night";
    /** The music director's key for the night's track. */
    private static final String KEY = "exile_legends:starfall_night";
    private static final ResourceLocation TRACK = ExileMusic.track("O19");
    /** A player's chance each check of a shard streaking over them, and of one coming down near them. */
    private static final float STREAK = 0.35F;
    private static final float FALL = 0.02F;
    /** How far from the player a shard comes down. */
    private static final int NEAR = 8;
    private static final int FAR = 24;

    /** Players the night's track has been pushed to; not saved (a client forgets its tracks on leaving). */
    private static final Set<UUID> HEARING = new HashSet<>();

    private StarfallNight() {
    }

    /**
     * Whether tonight is a Starfall night in {@code level}: the Ring fallen, and the feast's date or a random night
     * (#3276). The night itself is each player's own, by the sun over them (#1689, {@link #check}).
     */
    static boolean tonight(MinecraftServer server, ServerLevel level) {
        if (!level.dimensionType().hasSkyLight() || !FoundryData.get(server).hasFlag(TollingRingEntity.FLAG)) return false;
        long today = WorldCalendar.today(server);
        return WorldCalendar.reckoning().feastOn(today).filter(f -> f.id().equals(FEAST)).isPresent()
                || StarfallNights.rolled(level.getSeed(), today);
    }

    /** One check: the sky and the track for each overworld player, and the track taken back from the rest. */
    static void check(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        boolean on = tonight(server, overworld);
        Set<UUID> now = new HashSet<>();
        if (on) {
            for (ServerPlayer p : overworld.players()) {
                if (p.isSpectator()) continue;
                if (!LocalSky.isNightAt(overworld, p.blockPosition())) {
                    if (com.cybersicilian.exile_core.skills.FeatKit.daylightStreak(p)
                            && p.getRandom().nextFloat() < STREAK) {
                        var random = p.getRandom();
                        Vec3 over = p.position().add((random.nextDouble() - .5) * 48, 0, (random.nextDouble() - .5) * 48);
                        StarStreak.launch(overworld, over, random.nextFloat() * (float)(2 * Math.PI), false);
                    }
                    continue;
                }
                now.add(p.getUUID());
                if (HEARING.add(p.getUUID())) ExileMusic.push(p, MusicLayer.EVENT, KEY, TRACK);
                sky(overworld, p);
            }
        }
        for (UUID id : Set.copyOf(HEARING)) {
            if (now.contains(id)) continue;
            HEARING.remove(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) ExileMusic.pop(p, MusicLayer.EVENT, KEY);
        }
    }

    /** A player left: their client forgot the track, so it is pushed again if they come back tonight. */
    static void left(UUID player) {
        HEARING.remove(player);
    }

    /** Server stopping: nobody hears anything. */
    static void clear() {
        HEARING.clear();
    }

    /** Shards over one player, if they are under the open sky. */
    private static void sky(ServerLevel level, ServerPlayer p) {
        if (!level.canSeeSky(p.blockPosition())) return;
        RandomSource r = p.getRandom();
        if (r.nextFloat() < STREAK) {
            Vec3 over = p.position().add((r.nextDouble() - 0.5) * 48.0, 0.0, (r.nextDouble() - 0.5) * 48.0);
            StarStreak.launch(level, over, r.nextFloat() * (float) (Math.PI * 2), false);
        }
        if (r.nextFloat() < FALL) {
            double a = r.nextDouble() * Math.PI * 2, d = NEAR + r.nextDouble() * (FAR - NEAR);
            BlockPos column = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
            if (!level.isLoaded(column)) return;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            StarStreak.launch(level, Vec3.atCenterOf(at), r.nextFloat() * (float) (Math.PI * 2), false);
            FallenStars.drop(level, at);
        }
    }
}
