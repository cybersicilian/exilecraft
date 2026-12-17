package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.ArcShape;
import com.cybersicilian.exile.rules.story.Archetype;
import com.cybersicilian.exile.rules.story.Cast;
import com.cybersicilian.exile.rules.story.Choices;
import com.cybersicilian.exile.rules.story.Circle;
import com.cybersicilian.exile.rules.story.Diary;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.Ending;
import com.cybersicilian.exile.rules.story.Happening;
import com.cybersicilian.exile.rules.story.Happenings;
import com.cybersicilian.exile.rules.story.Hook;
import com.cybersicilian.exile.rules.story.Letter;
import com.cybersicilian.exile.rules.story.Mood;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Reply;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.Storyteller;
import com.cybersicilian.exile.rules.story.Telling;
import com.cybersicilian.exile.rules.story.Tenor;
import com.cybersicilian.exile.rules.story.Tension;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.pace.TownPace;
import com.cybersicilian.exile_legends.raids.RaidDirector;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.Trick;
import com.cybersicilian.exile_legends.realm.RealmOrders;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.roads.TravelerEntity;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Events and the letters that bring them (docs/exile-ai.md § Events, #1698). Once a day near each character the
 * storyteller picks at most one of what the season offers them ({@link Happenings#find}, by their ties, deeds and
 * name), within its budget and the tension of the town they are in. Someone comes with it (a courier, or a visitor
 * for a thing brought in person) and it is a sealed letter in the pack: the body, then a line for each reply with
 * its price beside it. Clicking a line is the answer. A reply with nothing to go and do lands at once: its deeds (to
 * the simulation and the character's tally), its terms, and the ties after. A reply with a road becomes a small
 * undertaking of the reader's own, tracked as any other, and lands when its road is done. What is not answered by its
 * day is answered by silence; after each season events lose the replies their dead can no longer take.
 *
 * <p>The calendar's feasts are gatherings too ({@link #feast}); a feast attended tells the matter its host has open,
 * and a strike answered with steel brings the plotter's blades and, met, the matter held against them (#3456).
 */
public final class StoryEvents {
    /** The prefix of the questline an event's road is. */
    static final String EVENT = "event:";
    private static final String BEARER = "bearer:";
    private static final Storyteller TELLER = Storyteller.defaults();
    /** Seasons an event's road stays open after it was picked. */
    private static final int ROAD_SEASONS = 2;

    private StoryEvents() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        RealmStory.register(StoryEvents::season);
        StoryActors.part(BEARER, new StoryActors.Part() {
            @Override
            public void spoke(ServerLevel level, TravelerEntity body, String key, ServerPlayer by) {
                Cue.say(body, Component.translatable(StoryText.BASE + "say.bearer"));
            }

            @Override
            public void fell(ServerLevel level, TravelerEntity body, String key, DamageSource source) {
            }
        });
    }

    /** Whether a questline is an event's road. */
    static boolean is(Questline q) {
        return q.id().startsWith(EVENT);
    }

    /** A character as the storyteller reads them. */
    static Circle circle(MinecraftServer server, StoryWorld w, StoryData data, UUID character) {
        StoryData.Sheet s = data.sheet(character);
        ServerPlayer p = Characters.awake(server, character);
        Optional<Ref.TownRef> home = p == null ? Optional.empty() : townOf(server, w, p);
        return new Circle(character, w, s.ties(), s.titles(), p == null ? Optional.empty() : RealmOrders.playerHouse(p),
                home, false, s.renown(), s.done(), home.isEmpty() ? List.of() : words(server, p, home.get()),
                home.map(t -> gatherings(server, w, t)).orElse(List.of()));
    }

    /** The gatherings a town's people may be bidden to: the season's court day, and a feast of the calendar near at hand. */
    private static List<Circle.Gathering> gatherings(MinecraftServer server, StoryWorld w, Ref.TownRef town) {
        List<Circle.Gathering> out = new ArrayList<>(courtDay(w, town));
        out.addAll(feast(server, w, town));
        return out;
    }

    /** Days ahead of a feast that its board is laid and the bidding goes out. */
    private static final long FEAST_AHEAD = 2;

    /**
     * The calendar's next feast (#1641), when it falls today or within {@link #FEAST_AHEAD} days: the house whose
     * realm the town lies in keeps it and bids the town's people to its board. One gathering a feast a year.
     */
    private static List<Circle.Gathering> feast(MinecraftServer server, StoryWorld w, Ref.TownRef town) {
        long today = WorldCalendar.today(server);
        Optional<Reckoning.Upcoming> next = WorldCalendar.reckoning().next(today).filter(u -> u.inDays(today) <= FEAST_AHEAD);
        if (next.isEmpty()) return List.of();
        return w.landOf(town).flatMap(l -> w.ix.realmHouse(l)).filter(w::living)
                .map(h -> List.of(new Circle.Gathering("feast:" + next.get().feast().id() + ":" + next.get().day() + ":" + h.v(),
                        Happening.Kind.FEAST, town, h)))
                .orElse(List.of());
    }

    /** The season's court day of the house whose realm a town lies in: a gathering the town's people may be bidden to. */
    private static List<Circle.Gathering> courtDay(StoryWorld w, Ref.TownRef town) {
        return w.landOf(town).flatMap(l -> w.ix.realmHouse(l)).filter(w::living)
                .map(h -> List.of(new Circle.Gathering("court:" + h.v() + ":" + w.turn(), Happening.Kind.COURT_DAY, town, h)))
                .orElse(List.of());
    }

    /** Chronicle kinds that are a town's own doings, and the event each is word of. */
    private static final Map<String, Happening.Kind> WORD = Map.of("townsfolk_couple", Happening.Kind.COURTSHIP,
            "townsfolk_quarrel", Happening.Kind.QUARREL, "townsfolk_rivals", Happening.Kind.QUARREL,
            "townsfolk_mentor", Happening.Kind.AMBITION, "tale_feud_quarrel", Happening.Kind.QUARREL);
    /** Days a town's doings are still word in it. */
    private static final long WORD_DAYS = 8;

    /**
     * What the town a player stands in is talking of: its townsfolk's ties formed and quarrels of the last days, as
     * the Chronicle keeps them (Legends' folk write them there).
     */
    private static List<Circle.Word> words(MinecraftServer server, ServerPlayer p, Ref.TownRef town) {
        Optional<SettlementData.Town> here = town(server, p);
        if (here.isEmpty()) return List.of();
        long day = ChronicleData.day(server);
        String dim = p.serverLevel().dimension().location().toString();
        int x = here.get().center.getX(), z = here.get().center.getZ();
        List<Circle.Word> out = new ArrayList<>();
        for (Chronicle.Entry e : ChronicleData.get(server).chronicle.page(c -> WORD.containsKey(c.kind())
                && c.day() >= day - WORD_DAYS && !c.people().isEmpty() && c.distanceSq(dim, x, z) <= 160 * 160, 0, 8)) {
            out.add(new Circle.Word("c" + e.id(), WORD.get(e.kind()), town, e.people().get(0),
                    e.people().size() > 1 ? Optional.of(e.people().get(1)) : Optional.empty()));
        }
        return out;
    }

    /** Townsfolk an event touched remember what was done about it: a kindness, or a side taken against them. */
    private static void remembered(MinecraftServer server, ServerPlayer p, Happening h, Reply r) {
        if (h.folk().isEmpty()) return;
        if (h.kind() == Happening.Kind.QUARREL && r.does() == Reply.Does.MEDIATE) {
            com.cybersicilian.exile_legends.tale.TaleHooks.brokered(server, h.folk(), Characters.id(p), Characters.name(p));
        }
        FolkData folk = FolkData.get(server);
        long day = Towns.day(server);
        UUID me = Characters.id(p);
        List<UUID> slighted = r.prices().stream().filter(x -> x instanceof Reply.Price.Slights)
                .map(x -> ((Reply.Price.Slights) x).who()).toList();
        boolean any = false;
        for (UUID who : h.folk()) {
            Folk f = folk.folk.get(who);
            if (f == null) continue;
            if (slighted.contains(who)) f.remember(new Memory("story_slight", -5, day, 10, me, Characters.name(p)), day);
            else if (r.does().kind() || r.does() == Reply.Does.SIDE) {
                f.remember(new Memory("story_kind", 4, day, 8, me, Characters.name(p)), day);
            } else continue;
            any = true;
        }
        if (any) folk.setDirty();
    }

    /** The ledger's town for the town a player stands in: the one of its land. */
    static Optional<Ref.TownRef> townOf(MinecraftServer server, StoryWorld w, ServerPlayer p) {
        if (p.serverLevel().dimension() != Level.OVERWORLD) return Optional.empty();
        return town(server, p).flatMap(t -> com.cybersicilian.exile_legends.realm.RealmTrade.land(server, t.settlement.id))
                .flatMap(l -> w.w.towns().stream().filter(v -> v.land().equals(l)).findFirst()).map(v -> Ref.of(v.id()));
    }

    private static Optional<SettlementData.Town> town(MinecraftServer server, ServerPlayer p) {
        return SettlementData.get(server).townAt(p.serverLevel(), p.blockPosition());
    }

    // ---- The day -------------------------------------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 200 != 53) return;
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty()) return;
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        long day = WorldCalendar.today(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            try {
                day(server, w, data, p, day);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("The day's event for {} could not be told", p.getGameProfile().getName(), ex);
            }
        }
    }

    private static void day(MinecraftServer server, StoryWorld w, StoryData data, ServerPlayer p, long day) {
        UUID me = Characters.id(p);
        Diary diary = data.sheet(me).diary();
        Circle circle = circle(server, w, data, me);
        Storyteller.Lapsed lapsed = TELLER.lapsed(diary, circle, day);
        if (!lapsed.diary().equals(diary)) {
            data.sheet(me, s -> s.diary(lapsed.diary()));
            for (Storyteller.Outcome o : lapsed.outcomes()) {
                land(server, w, data, p, o.event(), o.reply());
                LedgerNotes.add(server, me, StoryText.BASE + "note.unanswered", List.of(title(o.event())));
            }
            diary = lapsed.diary();
        }
        if (diary.lastDay() >= day) return;   // today's has come already: the season's offers need no reading
        Optional<Ref.TownRef> where = townOf(server, w, p);
        Tension here = town(server, p).map(t -> TownPace.get(server).tension(t.settlement.id)).orElse(TownPace.PACE.fresh());
        List<Happening> offered = Happenings.find(circle(server, w, data, me), diary);
        Storyteller.Today today = TELLER.day(diary, offered, w.turn(), day, where, here);
        if (today.event().isEmpty()) return;
        data.sheet(me, s -> s.diary(today.diary()));
        deliver(server, w, p, today.event().get());
        LedgerNotes.add(server, me, StoryText.BASE + "note.event", List.of(title(today.event().get())));
    }

    private static MutableComponent title(Happening h) {
        return Component.translatable(Letter.of(h).title());
    }

    /** Someone brings it: they stand a few steps off and say so, and the letter is in the pack. */
    private static void deliver(MinecraftServer server, StoryWorld w, ServerPlayer p, Happening h) {
        Letter letter = Letter.of(h);
        String from = letter.from().map(r -> StoryText.name(server, r)).filter(n -> !n.isBlank()).orElse("-");
        String about = h.cast().stream().map(Cast::ref).filter(r -> letter.from().filter(r::equals).isEmpty())
                .findFirst().map(r -> StoryText.name(server, r)).orElse(from);
        String where = h.town().map(t -> StoryText.name(server, t)).orElse("");
        List<Words.Reply> replies = new ArrayList<>();
        for (Letter.Line line : letter.lines()) {
            MutableComponent text = Component.translatable(line.key());
            for (Reply.Price price : line.prices()) text.append(" ").append(price(server, price));
            replies.add(new Words.Reply(text, "/legends answer " + h.id() + " " + line.key()));
        }
        String kind = h.kind().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        Words.letter(p, Character.toUpperCase(kind.charAt(0)) + kind.substring(1), from,
                Component.translatable(letter.body(), from, about, where), replies);
        if (p.serverLevel().dimension() != Level.OVERWORLD) return;
        boolean visitor = h.kind().delivery() == Happening.Delivery.VISITOR;
        double angle = p.getRandom().nextDouble() * Math.PI * 2;
        int x = (int) Math.floor(p.getX() + Math.cos(angle) * 5), z = (int) Math.floor(p.getZ() + Math.sin(angle) * 5);
        String key = BEARER + Characters.id(p);
        StoryActors.dismiss(p.serverLevel(), key);
        StoryActors.stand(p.serverLevel(), key, visitor ? "courtier" : "courier", new UUID(0x626561726572L, h.id().hashCode()),
                Component.translatable(StoryText.BASE + (visitor ? "name.visitor" : "name.courier"), from), x, z)
                .ifPresent(b -> Cue.say(b, Component.translatable(StoryText.BASE + (visitor ? "say.visitor" : "say.courier"),
                        Characters.name(p), from)));
    }

    /** What a reply says it costs, beside its line. */
    private static Component price(MinecraftServer server, Reply.Price price) {
        return switch (price) {
            case Reply.Price.Wrongs x -> Component.translatable(StoryText.BASE + "price.wrongs", StoryText.name(server, x.house()));
            case Reply.Price.Slights x -> Component.translatable(StoryText.BASE + "price.slights");
            case Reply.Price.Gives x -> Component.translatable(StoryText.BASE + "price.gives", Component.translatable(
                    StoryText.BASE + "token." + x.what().name().toLowerCase(Locale.ROOT)), StoryText.name(server, x.to()));
            case Reply.Price.Risks x -> Component.translatable(StoryText.BASE + "price.risks", StoryText.name(server, x.from()));
        };
    }

    // ---- The answer ----------------------------------------------------------------------------------------------

    /** A letter's line clicked ({@code /legends answer <event> <reply>}): the reader's answer to one of their open events. */
    public static boolean answer(ServerPlayer p, String event, String reply) {
        MinecraftServer server = p.server;
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty()) return false;
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(p);
        Diary diary = data.sheet(me).diary();
        Optional<Happening> open = diary.open().stream().map(Diary.Open::event).filter(h -> h.id().equals(event)).findFirst();
        Optional<Reply> picked = open.flatMap(h -> h.replies().stream().filter(r -> r.key().equals(reply)).findFirst());
        if (picked.isEmpty()) return false;
        Happening h = open.get();
        Reply r = picked.get();
        data.sheet(me, s -> s.diary(TELLER.pick(s.diary(), h, r)));
        LedgerNotes.add(server, me, StoryText.BASE + "note.answered", List.of(title(h), Component.translatable(r.key())));
        p.playNotifySound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.1F);
        if (r.road().isEmpty()) {
            land(server, w, data, p, h, r);
            return true;
        }
        // A road to go and do: a questline of the reader's own, with the one ending.
        Questline q = new Questline(EVENT + h.id(), Archetype.BOARD, Optional.empty(), ArcShape.RESTORATION,
                new Hook(Hook.Kind.OFFER, 0L, w.turn()), new ActBand(0, 0), h.cast(), List.of(),
                List.of(Ending.of(r.key(), List.of(r.road().get()), r.deeds(), r.terms())),
                Telling.of(Tenor.DUTY, Mood.WRY), Letter.of(h).title());
        data.sheet(me, s -> s.picking(new StoryData.Picked(h, r.key(), w.turn())));
        data.open(q, w.turn());
        StoryRun run = StoryRun.begun(q.id(), me, WorldCalendar.today(server)).pick(q, r.key()).put();
        data.run(run);
        Undertakings.repin(server, w, data, run);
        return true;
    }

    /**
     * A reply carried out: its deeds to the simulation and the character's tally, their ties after, its terms paid,
     * the diary closed on it, and the questline it opens taken up where the ledger offers one.
     */
    private static void land(MinecraftServer server, StoryWorld w, StoryData data, ServerPlayer p, Happening h, Reply r) {
        UUID me = Characters.id(p);
        Storyteller.Outcome out = TELLER.land(data.sheet(me).diary(), h, r, circle(server, w, data, me));
        data.sheet(me, s -> s.diary(out.diary()).unpicked(h.id()));
        Undertakings.did(server, w, data, p, h.id(), r.key(), r.deeds(), r.terms());
        Undertakings.reward(server, w, data, StoryRun.begun(EVENT + h.id(), me, WorldCalendar.today(server)), r.terms(),
                List.of(p));
        remembered(server, p, h, r);
        r.opens().ifPresent(o -> opens(server, w, data, p, o));
        if (h.kind() == Happening.Kind.STRIKE) struck(w, p, h, r);
    }

    /** Blades that answer steel: how many come. */
    private static final int BLADES = 3;
    /** How far off they come out of the dark. */
    private static final double BLADES_OFF = 12;

    /**
     * A strike met in the world (#3456): answered with steel, the plotter's blades come at the reader where they
     * stand, a small band of the land's own raiders (the act's kind, as a raid's are) set on them. Met with steel or
     * a guard, the reader learns whose hand it was: the matter the ledger holds against the plotter is told
     * ({@link Undertakings#tell}).
     */
    private static void struck(StoryWorld w, ServerPlayer p, Happening h, Reply r) {
        if (r.does() != Reply.Does.FIGHT && r.does() != Reply.Does.GUARD) return;
        if (r.does() == Reply.Does.FIGHT) {
            ServerLevel level = p.serverLevel();
            BlockPos at = p.blockPosition();
            int act = RaidManager.act(level, at);
            List<RaidRole> band = RaidDirector.band(BLADES, Trick.NONE);
            double turn = p.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < band.size(); i++) {
                double angle = turn + i * Math.PI * 2 / band.size();
                int x = (int) Math.floor(p.getX() + Math.cos(angle) * BLADES_OFF);
                int z = (int) Math.floor(p.getZ() + Math.sin(angle) * BLADES_OFF);
                BlockPos from = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                Mob m = RaidManager.spawnRaider(level, from, band.get(i), Trick.NONE, Optional.empty(), act, at, at);
                if (m != null) m.setTarget(p);
            }
            p.playNotifySound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON.value(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.7F);
        }
        Optional<PersonId> plotter = h.role(Role.TARGET).flatMap(x -> StoryText.person(w, x));
        plotter.ifPresent(who -> Undertakings.tell(p, q -> q.cast().stream()
                .anyMatch(c -> StoryText.person(w, c.ref()).filter(who::equals).isPresent()), "note.strike"));
    }

    /** A feast attended (#3456): at the host's board the reader hears the matter that house has open. */
    private static void feasted(StoryWorld w, ServerPlayer p, Happening h, Reply r) {
        if (h.kind() != Happening.Kind.FEAST || r.does() != Reply.Does.ATTEND) return;
        Optional<HouseId> host = h.role(Role.PATRON).flatMap(x -> StoryText.person(w, x)).flatMap(w::houseOf);
        host.ifPresent(house -> Undertakings.tell(p, q -> q.role(Role.PATRON).flatMap(x -> StoryText.person(w, x))
                .flatMap(w::houseOf).filter(house::equals).isPresent(), "note.feast"));
    }

    /** An event's road is done ({@link Undertakings} landed its ending): the diary closes on it. */
    static void roadDone(MinecraftServer server, StoryWorld w, StoryData data, Questline q, StoryRun run) {
        String event = q.id().substring(EVENT.length());
        for (UUID c : run.members()) {
            Optional<StoryData.Picked> picked = data.sheet(c).picked().stream().filter(x -> x.event().id().equals(event)).findFirst();
            if (picked.isEmpty()) continue;
            Happening h = picked.get().event();
            Optional<Reply> r = h.replies().stream().filter(x -> x.key().equals(picked.get().reply())).findFirst();
            // The ties and the tally moved with the ending; only the diary's own part is left to do.
            r.ifPresent(reply -> data.sheet(c, s -> s.diary(TELLER.land(s.diary(), h, reply, circle(server, w, data, c)).diary())));
            data.sheet(c, s -> s.unpicked(event));
            ServerPlayer p = Characters.awake(server, c);
            if (p != null) r.flatMap(Reply::opens).ifPresent(o -> opens(server, w, data, p, o));
            if (p != null && r.isPresent()) feasted(w, p, h, r.get());
        }
    }

    /** The questline a reply opens: the ledger's lead of that subject, planned for the reader and taken up. */
    private static void opens(MinecraftServer server, StoryWorld w, StoryData data, ServerPlayer p, Reply.Opens o) {
        String id = o.archetype().name().toLowerCase(Locale.ROOT) + ":" + o.subject();
        if (data.ended(id)) return;
        if (data.questline(id).isPresent()) {
            Undertakings.take(p, id);
            return;
        }
        UUID me = Characters.id(p);
        StoryWorld mine = new StoryWorld(w.s, w.w, w.c, w.history());
        List<com.cybersicilian.exile.rules.story.Bond> ties = data.sheet(me).ties();
        com.cybersicilian.exile.rules.story.Variety.Memory memory = data.memory(me);
        long seed = RealmStory.seed(server);
        CompletableFuture.supplyAsync(() -> Director.planFor(mine, Director.Config.inPlay(), Choices.seeded(seed), ties, memory)
                .questlines().stream().filter(q -> q.id().equals(id)).findFirst())
                .whenComplete((found, ex) -> server.execute(() -> {
                    if (ex != null || found == null || found.isEmpty() || !server.isRunning()) return;
                    StoryData now = StoryData.get(server);
                    if (now.questline(id).isEmpty()) now.open(found.get(), w.turn());
                    ServerPlayer still = Characters.awake(server, me);
                    if (still != null) Undertakings.take(still, id);
                }));
    }

    // ---- The season ----------------------------------------------------------------------------------------------

    /** After a season: open events lose what their dead can no longer answer, and a road too long untaken closes. */
    private static void season(MinecraftServer server, SimService.Season s, StoryWorld w) {
        StoryData data = StoryData.get(server);
        for (UUID c : data.characters()) {
            StoryData.Sheet sheet = data.sheet(c);
            if (sheet.diary().open().isEmpty() && sheet.diary().signed().isEmpty() && sheet.picked().isEmpty()) continue;
            Diary after = TELLER.season(sheet.diary(), circle(server, w, data, c));
            data.sheet(c, x -> x.diary(after));
            for (StoryData.Picked p : sheet.picked()) {
                boolean dead = p.event().replies().stream().filter(r -> r.key().equals(p.reply())).findFirst()
                        .flatMap(Reply::road).map(o -> !w.resolves(o.target()) || StoryText.person(w, o.target())
                                .filter(x -> !w.alive(x)).isPresent()).orElse(true);
                if (!dead && w.turn() - p.turn() < ROAD_SEASONS) continue;
                String id = EVENT + p.event().id();
                data.sheet(c, x -> x.unpicked(p.event().id()));
                data.close(id);
                LedgerNotes.add(server, c, StoryText.BASE + "note.lapsed", List.of(title(p.event())));
                ServerPlayer awake = Characters.awake(server, c);
                if (awake != null) Undertakings.unpin(awake, id);
            }
        }
    }
}
