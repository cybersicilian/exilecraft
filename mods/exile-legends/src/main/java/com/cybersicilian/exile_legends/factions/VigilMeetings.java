package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.world.Workplaces;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.realm.RealmRumours;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Vigil's night meetings (#3346, docs/factions.md: "Cells in towns that meet by night", "its cells meet in the
 * Watch's chapels"). When night falls on a town that hides a cell ({@link VigilMarks}) and a player is there, the cell
 * is called to a {@link Gatherings} held at {@link DayPlan.Phase#SLEEP}: its members get out of bed, walk to the
 * meeting place and stand there until dawn. The place is a cleric's work site, one inside a chapel or shrine room
 * first (the Vigil Chapel or a cleric's room), else the town's square.
 *
 * <p>A character of the Vigil (any rank) who comes within {@link #HEARING} blocks of the meeting is told the cell's
 * next secret by the member nearest them: {@link RealmRumours#story}, which gives a Kneeler ({@code cells_open})
 * figure and site secrets first. Once per meeting.
 */
public final class VigilMeetings {
    /** The gathering's kind, the key its lines are picked by. */
    public static final String KIND = "vigil";
    /** How far from the meeting place the members stand. */
    public static final int ROAM = 3;
    /** How near a character of the Vigil must come to the meeting place to be told. */
    public static final int HEARING = ROAM + 5;
    /** How far from a town's centre a meeting place is looked for, at least. */
    private static final int SEARCH = 48;
    /** Night, in the town's day ticks, as {@link DayPlan#at} keeps it. */
    private static final long DUSK = 12_500, DAWN = 23_500;
    private static final String TOLD = "exile_legends.vigil_meeting";
    private static final String KEY = "exile_legends.vigil.meeting.";

    private VigilMeetings() {}

    static void register(IEventBus game) {
        game.addListener(VigilMeetings::onTick);
    }

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        boolean call = tick % 200 == 0, tell = tick % 40 == 0;
        if (!call && !tell) return;
        long seed = server.overworld().getSeed();
        SettlementData towns = SettlementData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            Optional<SettlementData.Town> here = towns.townAt(level, player.blockPosition());
            if (here.isEmpty()) continue;
            SettlementData.Town town = here.get();
            if (call) callIfNight(level, town, seed);
            if (tell) meeting(level.getGameTime(), town).ifPresent(g -> maybeTell(level, player, town, g));
        }
    }

    /** The cell's meeting this town holds now, if any. */
    public static Optional<Gatherings.Gathering> meeting(long gameTime, SettlementData.Town town) {
        return Gatherings.held(gameTime).stream()
                .filter(g -> g.kind().equals(KIND) && g.town().equals(town.settlement.id) && g.open(gameTime))
                .findFirst();
    }

    /** Calls the town's cell to meet if it is night there, it hides a cell and none is met yet. */
    static Optional<Gatherings.Gathering> callIfNight(ServerLevel level, SettlementData.Town town, long seed) {
        long now = level.getGameTime();
        if (meeting(now, town).isPresent()) return Optional.empty();
        long t = Math.floorMod(TownClock.dayTime(level, town), 24_000L);
        if (t < DUSK || t >= DAWN) return Optional.empty();
        List<UUID> members = VigilMarks.get(level.getServer()).of(seed, town);
        if (members.isEmpty()) return Optional.empty();
        return Optional.of(call(level, town, place(level, town), Set.copyOf(members), now + (DAWN - t) + DayPlan.MAX_OFFSET));
    }

    /** Calls a meeting of {@code members} at {@code at} from now until {@code until}. Public for the GameTest. */
    public static Gatherings.Gathering call(ServerLevel level, SettlementData.Town town, BlockPos at, Set<UUID> members,
                                            long until) {
        Gatherings.Gathering g = new Gatherings.Gathering(UUID.randomUUID(), KIND, town.settlement.id, at,
                DayPlan.Phase.SLEEP, level.getGameTime(), until, ROAM, members, Set.of());
        Gatherings.call(g);
        return g;
    }

    /**
     * Where the cell meets: the nearest cleric's work site to the town's centre, one standing in a chapel, prayer hall
     * or shrine room first; else the square, on the ground.
     */
    public static BlockPos place(ServerLevel level, SettlementData.Town town) {
        int reach = Math.max(SEARCH, town.radius());
        List<BlockPos> sites = level.getPoiManager()
                .findAll(h -> Workplaces.INSTANCE.worksAt("cleric", h), p -> true, town.center, reach,
                        PoiManager.Occupancy.ANY)
                .sorted(Comparator.comparingDouble(p -> p.distSqr(town.center))).limit(8).toList();
        Optional<BlockPos> chapel = sites.stream()
                .filter(p -> RoomsAt.typeAt(level, p).filter(r -> r.is(RoomType.SHRINE)).isPresent()).findFirst();
        if (chapel.isPresent()) return chapel.get().above();
        if (!sites.isEmpty()) return sites.get(0).above();
        BlockPos square = town.square();
        return level.hasChunkAt(square) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, square) : square;
    }

    /** A character of the Vigil at the meeting is told the cell's next secret, once per meeting. */
    static boolean maybeTell(ServerLevel level, ServerPlayer player, SettlementData.Town town, Gatherings.Gathering g) {
        if (CoreFactionHooks.rank(player, VigilHooks.VIGIL) <= 0) return false;
        if (player.blockPosition().distSqr(g.at()) > (double) HEARING * HEARING) return false;
        String me = Characters.id(player).toString();
        if (g.id().toString().equals(player.getPersistentData().getCompound(TOLD).getString(me))) return false;
        Optional<TownspersonEntity> teller = level.getEntitiesOfClass(TownspersonEntity.class,
                        player.getBoundingBox().inflate(HEARING), e -> e.isAlive() && g.who().contains(e.getUUID()))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        if (teller.isEmpty()) return false; // the members are still on their way
        TownspersonEntity member = teller.get();
        long voice = member.getUUID().getMostSignificantBits() ^ member.getUUID().getLeastSignificantBits();
        Component line = RealmRumours.story(player, town.center, voice)
                .orElseGet(() -> Component.translatable(KEY + "nothing"));
        Cue.say(member, Component.translatable(KEY + "told", line));
        var told = player.getPersistentData().getCompound(TOLD);
        told.putString(me, g.id().toString());
        player.getPersistentData().put(TOLD, told);
        return true;
    }
}
