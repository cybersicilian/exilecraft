package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Word;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.world.Chatting;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.tale.TaleTalk;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Talk you can see (#1903), the world side of {@link ChatRules}. At the market hour and in the evening, two tied
 * townsfolk standing near each other stop ({@code Chatting}, Commons' goal), face each other and say a line from what
 * they are to each other: friends, a courting couple, rivals bickering, a mentor's advice. A fight looming between them
 * is seen first as an argument. At most {@link ChatRules#MOST_A_TOWN} scenes a town at once, and nobody talks more
 * than once in {@link #REST_TICKS}.
 *
 * <p>Gossip's Eavesdrop: a player within {@link #EAVESDROP_REACH} who has the perk also hears the news they pass, a
 * word one of them holds about someone awake, in a bubble only that player sees.
 *
 * <p>Cost (the frame budget of #1880): scenes are looked for every {@link #CHECK_TICKS}, only round players standing
 * in a town, among the townsfolk within {@link #LOOK_REACH} of them; scenes under way are stepped every tick, two a
 * town at most.
 */
public final class Chats {
    /** Scenes are looked for every this many ticks (five seconds). */
    static final int CHECK_TICKS = 100;
    /** How long a pair stands talking, and when the second answers. */
    static final int SCENE_TICKS = 140, ANSWER_AFTER = 50;
    /** How far round a player in town scenes are looked for. */
    static final double LOOK_REACH = 24;
    /** Ticks before someone who talked stops to talk again (two minutes). */
    static final long REST_TICKS = 2400;
    /** Eavesdrop: how near the pair a player stands to hear their news. */
    public static final double EAVESDROP_REACH = 8;
    /** Gossip's Eavesdrop perk. */
    public static final String EAVESDROP = "gossip.eavesdrop";

    /** One talk under way. */
    private static final class Scene {
        final UUID town;
        final TownspersonEntity first, second;
        final ChatRules.Kind kind;
        final int line;
        final long answerAt, until;
        boolean answered;

        Scene(UUID town, TownspersonEntity first, TownspersonEntity second, ChatRules.Kind kind, int line, long now) {
            this.town = town;
            this.first = first;
            this.second = second;
            this.kind = kind;
            this.line = line;
            this.answerAt = now + ANSWER_AFTER;
            this.until = now + SCENE_TICKS;
        }

        boolean going(long now) {
            return now < until && first.isAlive() && second.isAlive() && first.chatting().with() == second
                    && second.chatting().with() == first;
        }
    }

    private static final List<Scene> SCENES = new CopyOnWriteArrayList<>();
    /** When each townsperson last talked, by game time. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private Chats() {}

    /** Steps the scenes under way every tick; looks for new ones every {@link #CHECK_TICKS}. */
    public static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!SCENES.isEmpty()) step(server);
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        long now = server.overworld().getGameTime();
        LAST.values().removeIf(t -> now - t > REST_TICKS);
        SettlementData towns = SettlementData.get(server);
        for (ServerLevel level : server.getAllLevels()) {
            if (level.players().isEmpty()) continue;
            Set<UUID> looked = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator()) continue;
                Optional<SettlementData.Town> town = towns.townAt(level, player.blockPosition());
                if (town.isPresent() && looked.add(town.get().settlement.id)) look(server, level, town.get(), player);
            }
        }
    }

    /** Starts a scene round {@code player} in {@code town} if it has room for one and a tied pair stands free. */
    private static void look(MinecraftServer server, ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        UUID townId = town.settlement.id;
        int held = (int) SCENES.stream().filter(s -> s.town.equals(townId)).count();
        if (!ChatRules.room(held)) return;
        long dayTime = TownClock.dayTime(level, town), now = level.getGameTime();
        FolkData data = FolkData.get(server);
        List<TownspersonEntity> free = new ArrayList<>(level.getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(LOOK_REACH), t -> free(t, town, dayTime, now)));
        Collections.shuffle(free, new Random(level.random.nextLong()));
        for (int i = 0; i < free.size(); i++) {
            TownspersonEntity a = free.get(i);
            Folk fa = data.folk.get(a.getUUID());
            if (fa == null) continue;
            for (int j = i + 1; j < free.size(); j++) {
                TownspersonEntity b = free.get(j);
                Folk fb = data.folk.get(b.getUUID());
                if (fb == null || a.distanceToSqr(b) > Chatting.REACH * Chatting.REACH) continue;
                Optional<ChatRules.Pair> pair = ChatRules.talk(fa, fb);
                if (pair.isEmpty()) continue;
                begin(level, townId, pair.get().first() == fa ? a : b, pair.get().first() == fa ? b : a, pair.get(), now);
                return;
            }
        }
    }

    /** Free to stop and talk now: one of the town's, awake, idle, at the market hour or the evening, at no gathering. */
    private static boolean free(TownspersonEntity t, SettlementData.Town town, long dayTime, long now) {
        if (!t.isAlive() || t.isSleeping() || t.isBaby() || t.isBound() || t.getTarget() != null || t.chatting().on()
                || t.showing().on() || t.isGuard() || t.keepsPost() || town.settlement.person(t.getUUID()).isEmpty()) return false;
        Long last = LAST.get(t.getUUID());
        if (last != null && now - last < REST_TICKS) return false;
        DayPlan.Phase phase = DayPlan.at(dayTime, DayPlan.offset(t.getUUID()));
        if (phase != DayPlan.Phase.MARKET && phase != DayPlan.Phase.EVENING) return false;
        return Gatherings.at(town.settlement.id, t.getUUID(), false, phase, now).isEmpty();
    }

    private static void begin(ServerLevel level, UUID town, TownspersonEntity first, TownspersonEntity second,
                              ChatRules.Pair pair, long now) {
        first.chatting().begin(second, SCENE_TICKS);
        second.chatting().begin(first, SCENE_TICKS);
        LAST.put(first.getUUID(), now);
        LAST.put(second.getUUID(), now);
        int line = level.random.nextInt(ChatRules.LINES);
        Scene s = new Scene(town, first, second, pair.kind(), line, now);
        SCENES.add(s);
        FolkData data = FolkData.get(level.getServer());
        // What is between them comes first; two friends may have the town's latest to tell; else the old pleasantries.
        Cue.say(first, TaleTalk.chat(data, pair.first(), pair.second(), false)
                .or(() -> pair.kind() == ChatRules.Kind.FRIEND && line == 2
                        ? TaleTalk.gossip(data, town, pair.first(), pair.second(), Towns.day(level.getServer())) : Optional.empty())
                .orElseGet(() -> Component.translatable(ChatRules.key(pair.kind(), false, line), pair.second().name)));
        if (pair.kind() == ChatRules.Kind.ARGUE) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, first.getX(), first.getEyeY() + 0.4, first.getZ(), 2, 0.3, 0.2, 0.3, 0);
        }
    }

    /** The answer when its time comes, with Eavesdrop's news; scenes over are dropped. */
    private static void step(MinecraftServer server) {
        for (Scene s : SCENES) {
            long now = s.first.level().getGameTime();
            if (!s.going(now)) {
                SCENES.remove(s);
                if (s.first.chatting().with() == s.second) s.first.chatting().end();
                if (s.second.chatting().with() == s.first) s.second.chatting().end();
                continue;
            }
            if (s.answered || now < s.answerAt) continue;
            s.answered = true;
            FolkData data = FolkData.get(server);
            Folk first = data.folk.get(s.first.getUUID()), second = data.folk.get(s.second.getUUID());
            if (first == null || second == null) continue;
            Cue.say(s.second, TaleTalk.chat(data, second, first, true)
                    .orElseGet(() -> Component.translatable(ChatRules.key(s.kind, true, s.line), first.name)));
            if (s.kind == ChatRules.Kind.ARGUE && s.second.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, s.second.getX(), s.second.getEyeY() + 0.4, s.second.getZ(),
                        2, 0.3, 0.2, 0.3, 0);
            }
            eavesdrop(server, s, first, second);
        }
    }

    /** Eavesdrop: each player near with the perk hears the news the pair pass, from whichever of them holds it. */
    private static void eavesdrop(MinecraftServer server, Scene s, Folk first, Folk second) {
        if (!(s.first.level() instanceof ServerLevel level)) return;
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.distanceToSqr(s.first) <= EAVESDROP_REACH * EAVESDROP_REACH && ExileSkills.has(p, EAVESDROP)) near.add(p);
        }
        if (near.isEmpty()) return;
        Map<UUID, String> names = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) names.put(Characters.id(p), Characters.name(p));
        Optional<Word> news = ChatRules.news(first, second, names.keySet(), Towns.day(server));
        if (news.isEmpty()) return;
        Word w = news.get();
        TownspersonEntity teller = first.words.contains(w) ? s.first : s.second;
        Component line = Component.translatableWithFallback(ChatRules.toldKey(w.deed()), "Did you hear about %1$s?",
                names.get(w.player()), w.subjectName(), w.place());
        for (ServerPlayer p : near) Cue.overheard(p, teller, line);
    }
}
