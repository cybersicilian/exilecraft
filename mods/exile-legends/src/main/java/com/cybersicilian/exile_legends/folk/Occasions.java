package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Weddings and funerals as town gatherings (#1902), Legends' side of Commons' {@link Gatherings}. A townsfolk couple
 * that weds draws the whole town to the square at the next market hour, the couple side by side at its middle; a
 * burial draws the dead's mourners ({@code FamilyRules.mourners}: those who grieve them, and their kin) to the grave
 * for an hour. A player's character who stands with a gathering is seen: each of its people near them remembers it
 * ({@code attended}, +3) and warms to them ({@link Relationship.Event#ATTENDED}), once a gathering.
 */
public final class Occasions {
    /** A player within this of the spot is at the gathering. */
    public static final int ATTEND_REACH = 8;
    /** Those who came, within this of the player, see them there. */
    static final int SEE_REACH = 16;
    /** How far mourners stand from the grave. */
    public static final int GRAVE_ROAM = 3;
    /** How long mourners stand at a grave: an hour of the day. */
    public static final int FUNERAL_TICKS = 1000;
    /** The {@code attended} memory: its weight and the days it takes to fade. */
    public static final int ATTENDED_WEIGHT = 3, ATTENDED_FADE_DAYS = 20;
    /** Gatherings are looked over every this many ticks (five seconds). */
    static final int CHECK_TICKS = 100;

    /** Characters already seen at each gathering, by its id, so each is remembered once. */
    private static final Map<UUID, Set<UUID>> SEEN = new ConcurrentHashMap<>();

    private Occasions() {}

    /** A townsfolk couple wed: the town gathers at its square at the next market hour, the couple at its middle. */
    public static void wedding(MinecraftServer server, SettlementData.Town town, UUID a, UUID b) {
        ServerLevel level = Towns.level(server, town);
        long[] hour = Gatherings.nextMarketHour(level, town);
        Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(), "wedding", town.settlement.id, ground(level, town.square()),
                DayPlan.Phase.MARKET, hour[0], hour[1], Gatherings.CROWD_ROAM, Set.of(), Set.of(a, b)));
    }

    /** Someone was buried at {@code grave}: their mourners stand there for an hour. None, no gathering. */
    public static void funeral(ServerLevel level, SettlementData.Town town, BlockPos grave, Set<UUID> mourners) {
        if (mourners.isEmpty()) return;
        long now = level.getGameTime();
        Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(), "funeral", town.settlement.id, grave, null, now,
                now + FUNERAL_TICKS, GRAVE_ROAM, mourners, Set.of()));
    }

    /**
     * A character stood with a gathering of {@code s} and these of its people saw them: each remembers it and warms to
     * them. Returns how many saw. The world glue calls it once a gathering per character ({@link #onServerTick}).
     */
    public static int attend(MinecraftServer server, Settlement s, UUID character, String name, Collection<UUID> saw) {
        FolkData data = FolkData.get(server);
        long day = Towns.day(server);
        int n = 0;
        for (UUID id : saw) {
            Optional<Townsperson> p = s.person(id);
            if (p.isEmpty()) continue;
            p.get().feel(character, Relationship.Event.ATTENDED);
            Folk f = data.folk.get(id);
            if (f != null) f.remember(new Memory("attended", ATTENDED_WEIGHT, day, ATTENDED_FADE_DAYS, character, name), day);
            n++;
        }
        if (n > 0) {
            data.setDirty();
            SettlementData.get(server).setDirty();
        }
        return n;
    }

    /**
     * Every {@link #CHECK_TICKS}: for each open gathering, each player near its spot whose character it hasn't yet
     * seen is seen by those who came and stand near them. Looks only at the gatherings and the players.
     */
    public static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        List<Gatherings.Gathering> held = Gatherings.held(server.overworld().getGameTime());
        SEEN.keySet().removeIf(id -> held.stream().noneMatch(g -> g.id().equals(id)));
        for (Gatherings.Gathering g : held) {
            Optional<SettlementData.Town> town = Towns.town(server, g.town());
            if (town.isEmpty()) continue;
            ServerLevel level = Towns.level(server, town.get());
            if (!g.open(level.getGameTime())) continue;
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator() || player.blockPosition().distSqr(g.at()) > ATTEND_REACH * ATTEND_REACH) continue;
                UUID character = Characters.id(player);
                Set<UUID> seen = SEEN.computeIfAbsent(g.id(), k -> ConcurrentHashMap.newKeySet());
                if (seen.contains(character)) continue;
                List<UUID> saw = sawThem(level, town.get().settlement, g, player);
                if (saw.isEmpty()) continue;   // nobody has come yet: they may still see them later
                seen.add(character);
                attend(server, town.get().settlement, character, Characters.name(player), saw);
            }
        }
    }

    /** Those of the town who came to the gathering and stand near the player. */
    private static List<UUID> sawThem(ServerLevel level, Settlement s, Gatherings.Gathering g, ServerPlayer player) {
        List<UUID> out = new ArrayList<>();
        for (TownspersonEntity e : level.getEntitiesOfClass(TownspersonEntity.class, new AABB(player.blockPosition()).inflate(SEE_REACH))) {
            UUID id = e.getUUID();
            if (s.person(id).isPresent() && g.comes(id, e.isGuard() || e.keepsPost())) out.add(id);
        }
        return out;
    }

    /** The spot on the ground at a column, where it is loaded; else the column as given. */
    private static BlockPos ground(ServerLevel level, BlockPos column) {
        return level.hasChunkAt(column) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column) : column;
    }
}
