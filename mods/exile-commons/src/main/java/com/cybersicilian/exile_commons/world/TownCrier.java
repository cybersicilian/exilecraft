package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.cue.Words;
import java.util.Comparator;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * A town's milestones said aloud (docs/dialogue/README.md, docs/dialogue/act-08-ender-dragon.md): when the town grows or
 * shrinks a tier, welcomes its first specialist, has its first room judged, completes a transport link (road, dock,
 * rail, station, train), or hears of the Second Starfall, an alive townsperson near its hall (preferring one in earshot
 * of a player in town) says so aloud. Nothing is said when nobody of the town is near its hall; the Ledger's town page
 * still has it.
 */
public final class TownCrier {
    /** How far from the hall a townsperson may stand to be the one who says it. */
    static final double REACH = 48;

    private TownCrier() {}

    /** The town changed tier: someone near its hall says so. True when it was said (someone was there to say it). */
    public static boolean tier(ServerLevel level, SettlementData.Town town, Tier was, Tier now) {
        if (was == now) return false;
        String key = "exile_commons.milestone." + (now.ordinal() > was.ordinal() ? "tier." : "shrank.") + now.name().toLowerCase(Locale.ROOT);
        return cry(level, town, Component.translatable(key, town.settlement.name));
    }

    /** First specialist moved into this town; spoken once per town. */
    public static boolean specialist(ServerLevel level, SettlementData.Town town, Component who) {
        if (town.lastDay.containsKey("cried:specialist")) return false;
        if (!cry(level, town, Component.translatable("exile_commons.milestone.specialist", who, town.settlement.name))) {
            return false;
        }
        markCried(level, town, "cried:specialist");
        return true;
    }

    /** First room roofed and judged in this town; spoken once per town. */
    public static boolean firstRoom(ServerLevel level, SettlementData.Town town, RoomType room) {
        if (room == null || room == RoomType.UNKNOWN || town.lastDay.containsKey("cried:first_room")) return false;
        Component label = Component.translatableWithFallback("exile_commons.room." + room.name().toLowerCase(Locale.ROOT),
                room.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        if (!cry(level, town, Component.translatable("exile_commons.milestone.room", label, town.settlement.name))) {
            return false;
        }
        markCried(level, town, "cried:first_room");
        return true;
    }

    /** A transport link between {@code a} and {@code b} finished upgrading (road, river dock, rail, train). */
    public static boolean linkBuilt(@Nullable MinecraftServer server, SettlementData.Town a, SettlementData.Town b,
            Transport.Kind kind) {
        if (server == null || kind == null || kind == Transport.Kind.TRAIL) return false;
        boolean said = false;
        var levelA = DailyTick.level(server, a.dimension);
        if (levelA.isPresent()) said |= linkBuilt(levelA.get(), a, b.settlement.name, kind, b.settlement.id.toString());
        var levelB = DailyTick.level(server, b.dimension);
        if (levelB.isPresent()) said |= linkBuilt(levelB.get(), b, a.settlement.name, kind, a.settlement.id.toString());
        return said;
    }

    /** Town-side announcement for a built transport link to {@code partnerName}, once per partner and link kind. */
    public static boolean linkBuilt(ServerLevel level, SettlementData.Town town, String partnerName, Transport.Kind kind) {
        return linkBuilt(level, town, partnerName, kind, partnerName.toLowerCase(Locale.ROOT));
    }

    private static boolean linkBuilt(ServerLevel level, SettlementData.Town town, String partnerName,
            Transport.Kind kind, String partnerKey) {
        if (kind == null || kind == Transport.Kind.TRAIL) return false;
        String criedKey = "cried:link:" + partnerKey + ":" + kind.name();
        if (town.lastDay.containsKey(criedKey)) return false;
        String langKey = "exile_commons.milestone.link." + kind.name().toLowerCase(Locale.ROOT);
        if (!cry(level, town, Component.translatable(langKey, town.settlement.name, partnerName))) return false;
        markCried(level, town, criedKey);
        return true;
    }

    /** First train station detected in this town; spoken once per town. */
    public static boolean station(ServerLevel level, SettlementData.Town town) {
        if (town.lastDay.containsKey("cried:station")) return false;
        if (!cry(level, town, Component.translatable("exile_commons.milestone.link.station", town.settlement.name))) {
            return false;
        }
        markCried(level, town, "cried:station");
        return true;
    }

    /** The day after the Second Starfall: nearest townsperson speaks once per town. */
    public static boolean secondStarfall(ServerLevel level, SettlementData.Town town) {
        if (town.lastDay.containsKey("cried:second_starfall")) return false;
        if (!cry(level, town, Component.translatable("exile_commons.milestone.second_starfall"))) return false;
        markCried(level, town, "cried:second_starfall");
        return true;
    }

    private static boolean cry(ServerLevel level, SettlementData.Town town, Component line) {
        if (!level.hasChunkAt(town.center)) return false;
        TownspersonEntity speaker = nearestSpeaker(level, town);
        if (speaker == null) return false;
        Words.say(speaker, line);
        return true;
    }

    @Nullable
    private static TownspersonEntity nearestSpeaker(ServerLevel level, SettlementData.Town town) {
        var nearCenter = level.getEntitiesOfClass(TownspersonEntity.class, new AABB(town.center).inflate(REACH),
                TownspersonEntity::isAlive);
        if (nearCenter.isEmpty()) return null;
        ServerPlayer listener = level.players().stream()
                .filter(p -> !p.isSpectator() && p.blockPosition().distSqr(town.center) <= (long) SettlementData.TOWN_RADIUS * SettlementData.TOWN_RADIUS)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(town.center.getCenter())))
                .orElse(null);
        if (listener != null) {
            TownspersonEntity inEarshot = nearCenter.stream()
                    .filter(e -> e.distanceToSqr(listener) <= Words.EARSHOT * Words.EARSHOT)
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(listener)))
                    .orElse(null);
            if (inEarshot != null) return inEarshot;
        }
        return nearCenter.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(town.center.getCenter())))
                .orElse(null);
    }

    private static void markCried(ServerLevel level, SettlementData.Town town, String key) {
        town.lastDay.put(key, Math.max(1L, town.settlement.day));
        SettlementData.get(level.getServer()).setDirty();
    }
}
