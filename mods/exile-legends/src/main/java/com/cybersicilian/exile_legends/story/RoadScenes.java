package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.story.Cast;
import com.cybersicilian.exile.rules.story.Reply;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.Scenes;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.realm.RealmTrade;
import com.cybersicilian.exile_legends.roads.TravelerEntity;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The roads' scenes (docs/exile-ai.md § Events, #1699): what the season's ledger put on the road, met by a player
 * walking one. Once a day, a character on a Via Romana road between two towns meets the next scene of
 * {@link Scenes#find} that lies in the land they walk and that they have not met: its people stand on the road a
 * little way ahead and hail them as they come up. Speaking to one of them is the scene's choice (a duel is also
 * sided with by striking one of its men down), and walking on is its last: declining. What the choice lands is a
 * deed, a pin, or a house's regard. The people are gone once the walker is well past. A courier with a letter is
 * the bearer the day's event sends ({@link StoryEvents}); the two share the day's budget.
 */
public final class RoadScenes {
    static final String SCENE = "scene:";
    /** Blocks from a road's line within which a player walks it, the blocks ahead a scene stands, and the blocks past which it is gone. */
    private static final double ON_ROAD = 10, AHEAD = 36, PAST = 96, HAIL = 14;
    /** Ticks a scene waits to be met. */
    private static final int WAIT = 20 * 60 * 5;
    /** Regard a house gives for a kindness on the road. */
    private static final int REGARD = 5;

    private record Active(Scenes.Scene scene, List<String> keys, int x, int z, int until, boolean hailed) {
    }

    private record Found(int turn, List<Scenes.Scene> scenes) {
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> MET_DAY = new HashMap<>();
    private static final Map<UUID, Found> FOUND = new HashMap<>();

    private RoadScenes() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            ACTIVE.clear();
            MET_DAY.clear();
            FOUND.clear();
        });
        StoryActors.part(SCENE, new StoryActors.Part() {
            @Override
            public void spoke(ServerLevel level, TravelerEntity body, String key, ServerPlayer by) {
                RoadScenes.spoke(level, body, key, by);
            }

            @Override
            public void fell(ServerLevel level, TravelerEntity body, String key, DamageSource source) {
                RoadScenes.fell(level, key, source);
            }
        });
    }

    private static String kind(Scenes.Scene s) {
        return s.kind().name().toLowerCase(Locale.ROOT);
    }

    private static Optional<UUID> owner(String key) {
        String[] parts = key.split(":");
        try {
            return parts.length < 3 ? Optional.empty() : Optional.of(UUID.fromString(parts[1]));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    // ---- Meeting one ---------------------------------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 71) return;
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty()) return;
        StoryData data = StoryData.get(server);
        long day = WorldCalendar.today(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !p.isAlive() || p.serverLevel().dimension() != Level.OVERWORLD) continue;
            UUID me = Characters.id(p);
            try {
                Active a = ACTIVE.get(me);
                if (a != null) tend(server, p, me, a);
                else if (MET_DAY.getOrDefault(me, Long.MIN_VALUE) < day) meet(server, world.get(), data, p, me, day);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("A road's scene for {} could not be set", p.getGameProfile().getName(), ex);
            }
        }
    }

    /** A scene standing: its people hail the walker as they come up, and are gone once they are well past or it is late. */
    private static void tend(MinecraftServer server, ServerPlayer p, UUID me, Active a) {
        ServerLevel level = server.overworld();
        double away = Math.hypot(p.getX() - a.x(), p.getZ() - a.z());
        List<TravelerEntity> bodies = a.keys().stream().map(k -> StoryActors.body(level, k)).flatMap(Optional::stream).toList();
        if (bodies.isEmpty() || away > PAST || server.getTickCount() > a.until()) {
            close(level, me, a);
            return;
        }
        if (!a.hailed() && away <= HAIL) {
            Cue.say(bodies.get(0), Component.translatable(StoryText.BASE + "scene." + kind(a.scene()) + ".hail",
                    about(server, a.scene())));
            ACTIVE.put(me, new Active(a.scene(), a.keys(), a.x(), a.z(), a.until(), true));
        }
    }

    private static void close(ServerLevel level, UUID me, Active a) {
        ACTIVE.remove(me);
        a.keys().forEach(k -> StoryActors.dismiss(level, k));
    }

    private static void meet(MinecraftServer server, StoryWorld w, StoryData data, ServerPlayer p, UUID me, long day) {
        Optional<int[]> spot = ahead(server, p);
        if (spot.isEmpty()) return;
        Optional<LandId> land = RealmTrade.landAt(server, p.serverLevel(), p.blockPosition()).map(l -> l.id());
        Found found = FOUND.get(me);
        if (found == null || found.turn() != w.turn()) {
            found = new Found(w.turn(), Scenes.find(StoryEvents.circle(server, w, data, me), List.of(), 8));
            FOUND.put(me, found);
        }
        List<String> met = data.sheet(me).scenes();
        Optional<Scenes.Scene> next = found.scenes().stream().filter(s -> !met.contains(s.id()))
                .filter(s -> s.where().isEmpty() || s.where().equals(land)).findFirst();
        if (next.isEmpty()) return;
        Scenes.Scene scene = next.get();
        ServerLevel level = server.overworld();
        List<String> keys = new ArrayList<>();
        int people = people(scene);
        for (int i = 0; i < people; i++) {
            String key = SCENE + me + ":" + i;
            StoryActors.dismiss(level, key);
            int x = spot.get()[0] + (i % 2) * 2 - (i / 2), z = spot.get()[1] + (i / 2) * 2;
            if (StoryActors.stand(level, key, guise(scene, i), new UUID(0x7363656e65L, scene.id().hashCode() * 31L + i),
                    Component.translatable(StoryText.BASE + "scene." + kind(scene) + ".name", about(server, scene)), x, z)
                    .isPresent()) keys.add(key);
        }
        if (keys.isEmpty()) return;
        ACTIVE.put(me, new Active(scene, keys, spot.get()[0], spot.get()[1], server.getTickCount() + WAIT, false));
        MET_DAY.put(me, day);
        data.sheet(me, s -> s.met(scene.id()));
    }

    /** How many stand in a scene. */
    private static int people(Scenes.Scene s) {
        return switch (s.kind()) {
            case COURIER, FUGITIVE, RAIDED_CARAVAN, BEAST_TRACK -> 1;
            case DUEL, PILGRIMS -> 2;
            case PROCESSION, EXILES -> 3;
        };
    }

    /** What its people wear (stand-in outfits of {@code exile_looks/travellers.json}). */
    private static String guise(Scenes.Scene s, int i) {
        return switch (s.kind()) {
            case COURIER -> "courier";
            case PROCESSION -> "mourner";
            case RAIDED_CARAVAN -> "merchant";
            case FUGITIVE -> "exile";
            case DUEL -> "guard";
            case EXILES -> i == 0 ? "exile" : "refugee";
            case PILGRIMS -> "pilgrim";
            case BEAST_TRACK -> "refugee";
        };
    }

    /** Whom or what a scene is about, by name: its first cast. */
    private static String about(MinecraftServer server, Scenes.Scene s) {
        return s.cast().stream().findFirst().map(Cast::ref).map(r -> StoryText.name(server, r)).orElse("");
    }

    /**
     * A spot a little way ahead of a player on the road they walk: on the route of a link between two towns, in the
     * direction they face. Empty when they are not on a road.
     */
    private static Optional<int[]> ahead(MinecraftServer server, ServerPlayer p) {
        String overworld = Level.OVERWORLD.location().toString();
        SettlementData towns = SettlementData.get(server);
        for (Transport.Link link : towns.links()) {
            Route r = link.route;
            if (r == null || r.length() < AHEAD * 3) continue;
            if (towns.town(link.a).filter(t -> t.dimension.equals(overworld)).isEmpty()) continue;
            double f = r.fractionAt(p.getX(), p.getZ());
            double[] on = r.at(f);
            if (Math.hypot(on[0] - p.getX(), on[1] - p.getZ()) > ON_ROAD) continue;
            double step = AHEAD / r.length();
            double[] fore = r.at(Math.min(1, f + step)), back = r.at(Math.max(0, f - step));
            Vec3 look = p.getLookAngle();
            double fd = (fore[0] - p.getX()) * look.x + (fore[1] - p.getZ()) * look.z;
            double bd = (back[0] - p.getX()) * look.x + (back[1] - p.getZ()) * look.z;
            double[] at = fd >= bd ? fore : back;
            if (Math.hypot(at[0] - p.getX(), at[1] - p.getZ()) < AHEAD / 2) continue;   // the road ends here
            return Optional.of(new int[] {(int) Math.floor(at[0]), (int) Math.floor(at[1])});
        }
        return Optional.empty();
    }

    // ---- The choice ----------------------------------------------------------------------------------------------

    private static void spoke(ServerLevel level, TravelerEntity body, String key, ServerPlayer by) {
        UUID me = Characters.id(by);
        Active a = owner(key).filter(me::equals).map(ACTIVE::get).orElse(null);
        if (a == null) {   // someone else's scene, or one already answered: they have said their piece
            Cue.say(body, Component.translatable(StoryText.BASE + "scene.done"));
            return;
        }
        choose(level, body, by, me, a, a.scene().choices().get(0));
    }

    /** One of a scene's people was struck down: a duel sided with; anything else is only an end to it. */
    private static void fell(ServerLevel level, String key, DamageSource source) {
        Optional<UUID> owner = owner(key);
        if (owner.isEmpty()) return;
        Active a = ACTIVE.get(owner.get());
        if (a == null) return;
        if (source.getEntity() instanceof ServerPlayer killer && Characters.id(killer).equals(owner.get())) {
            Optional<Scenes.Choice> side = a.scene().choices().stream().filter(c -> c.does() == Reply.Does.SIDE).findFirst();
            Optional<TravelerEntity> other = a.keys().stream().filter(k -> !k.equals(key))
                    .map(k -> StoryActors.body(level, k)).flatMap(Optional::stream).findFirst();
            if (side.isPresent() && other.isPresent()) {
                choose(level, other.get(), killer, owner.get(), a, side.get());
                return;
            }
        }
        ACTIVE.remove(owner.get());   // those left stand until the walker is past
    }

    private static void choose(ServerLevel level, TravelerEntity body, ServerPlayer p, UUID me, Active a, Scenes.Choice c) {
        MinecraftServer server = level.getServer();
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty()) return;
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        Scenes.Scene scene = a.scene();
        String does = c.does().name().toLowerCase(Locale.ROOT);
        String about = about(server, scene);
        ACTIVE.remove(me);
        c.deed().ifPresent(d -> Undertakings.did(server, w, data, p, scene.id(), does, List.of(d), List.of()));
        switch (scene.kind()) {
            // The way is told: the place is pinned.
            case PILGRIMS, BEAST_TRACK -> role(scene, Role.SITE).or(() -> role(scene, Role.TOWN))
                    .flatMap(r -> StoryPlaces.of(server, w, r))
                    .ifPresent(pl -> Undertakings.pin(p, Undertakings.BOARD + scene.id() + ":0", pl, pl.name()));
            // A kindness to a house's people: the house thinks the better of who did it.
            case PROCESSION, FUGITIVE -> scene.cast().stream().findFirst().map(Cast::ref).flatMap(r -> StoryText.person(w, r))
                    .flatMap(w::houseOf).ifPresent(h -> data.sheet(me, s -> s.stood(h.v(), REGARD)));
            default -> { }
        }
        Cue.say(body, Component.translatable(StoryText.BASE + "scene." + kind(scene) + "." + does, Characters.name(p), about));
        LedgerNotes.add(server, me, StoryText.BASE + "scene." + kind(scene) + ".note", List.of(Component.literal(about)));
        ChronicleData.record(level, "story.scene." + kind(scene), body.blockPosition(),
                Map.of("who", Characters.name(p), "about", about), List.of(p.getUUID()), false);
        // They go their way: off down the road, and gone when the walker is past.
        double dx = body.getX() - p.getX(), dz = body.getZ() - p.getZ(), len = Math.max(1, Math.hypot(dx, dz));
        for (String k : a.keys()) {
            StoryActors.body(level, k).ifPresent(b -> b.walkTo(b.getX() + dx / len * 80, b.getZ() + dz / len * 80));
        }
    }

    private static Optional<Ref> role(Scenes.Scene s, Role r) {
        return s.cast().stream().filter(c -> c.role() == r).map(Cast::ref).findFirst();
    }
}
