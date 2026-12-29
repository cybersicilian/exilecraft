package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Adapted;
import com.cybersicilian.exile.rules.story.Bond;
import com.cybersicilian.exile.rules.story.Bonds;
import com.cybersicilian.exile.rules.story.Choices;
import com.cybersicilian.exile.rules.story.Circle;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.Ending;
import com.cybersicilian.exile.rules.story.Epithet;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Renown;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.SeasonPass;
import com.cybersicilian.exile.rules.story.Signature;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.Variety;
import com.cybersicilian.exile.rules.story.Verb;
import com.cybersicilian.exile.rules.story.WorldDeeds;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownErrands;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.lore.LoreBooks;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelveData;
import com.cybersicilian.exile_legends.delve.DelveGoods;
import com.cybersicilian.exile_legends.realm.RealmOrders;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.realm.RealmTrade;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Undertakings in play (docs/exile-ai.md § What a questline is, #1660; the season's pass and players' deeds, #3135;
 * ties and epithets, #1716; variety, #1732). After each season of the realms the director plans for the characters
 * awake, the pass keeps, recasts or closes what is open and opens what the realms the parties stand in have room
 * for, and the story ledger keeps it ({@link StoryData}). A questline is offered by a town's talk, its notice board
 * and its patron; taking it starts a {@link StoryRun} the party shares. Once a second each run's open objectives are
 * tested against the world, and what an ending lands (its deeds, to the simulation and to each character's ties and
 * renown; its rewards) is paid out. The Ledger's Diary is the Journal: dated lines for what happened, and a line for
 * each objective still open; the atlas pins the places.
 */
public final class Undertakings {
    /** The prefix of a notice-board card that is a questline. */
    public static final String BOARD = "story:";
    /** The kind of an atlas pin that is an objective's place. */
    static final String PIN = "undertaking";
    /** A token's custom data: {@code <questline>|<carry>}. */
    static final String TOKEN = "exile_story_token";
    /** Standing a reward gives or takes with a house. */
    static final int STANDING = 10;
    /** The most coin one reward pays, and the weregild a player carries, in copper. */
    static final long COIN_CAP = 2_000, WEREGILD = 1_000;
    /** Blocks from a town a questline's patron may hold court for the town to talk of it. */
    private static final double WORD_REACH = 3_000;
    /** Seconds of the night a party stands watch at a town to have defended it. */
    private static final int WATCH = 450;
    /** Chronicle kinds that say a town's attackers were beaten off. */
    private static final Set<String> BEATEN = Set.of("invasion_won", "invasion_leader_slain", "raid_leader_slain",
            "raid_leader_ended");

    /** What was said or handed over to a figure since the last test: an objective's {@link #key}. */
    private static final Set<String> SAID = new HashSet<>();
    /** Seconds of watch kept, by objective key. */
    private static final Map<String, Integer> WATCHED = new HashMap<>();
    private static boolean passing;

    private Undertakings() {}

    static void init() {
        RealmStory.register(Undertakings::season);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) joined(p);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            SAID.clear();
            WATCHED.clear();
            passing = false;
            StoryActors.reset();
        });
        LedgerNotes.source(Undertakings::journal);
        LoreBooks.onSiteRead(Undertakings::bookRead);                       // a book about a storied place (#3456)
        TownErrands.word((p, giver) -> rumour(p, giver.blockPosition()));   // thanks for an errand come with word
    }

    // ---- The season's pass (#3135) -------------------------------------------------------------------------------

    /** Who the director plans for: a character awake, with what the story knows of them. */
    private record Reader(UUID character, List<Bond> ties, Variety.Memory memory) {
    }

    /** A season turned: plan, adapt and open, off the server's tick; the ledger takes the result on it. */
    static void season(MinecraftServer server, SimService.Season s, StoryWorld now) {
        StoryData data = StoryData.get(server);
        data.buried(p -> !now.alive(new PersonId(p)));
        if (passing) return;
        passing = true;
        List<Reader> readers = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID c = Characters.id(p);
            wed(data, now, c);
            readers.add(new Reader(c, data.sheet(c).ties(), data.memory(c)));
        }
        Map<Integer, Integer> parties = parties(server, now);
        // An event's road is not the director's to adapt: the storyteller closes it (StoryEvents).
        List<Questline> open = data.open().stream().filter(q -> !StoryEvents.is(q)).toList();
        SeasonPass.Memory last = data.memory();
        Set<String> ended = data.endedIds();
        long seed = RealmStory.seed(server);
        // The ledger's index fills as it is read: the pass reads a ledger of its own.
        StoryWorld mine = new StoryWorld(now.s, now.w, now.c, now.history());
        CompletableFuture.supplyAsync(() -> pass(mine, readers, parties, open, last, seed, ended::contains))
                .whenComplete((r, ex) -> server.execute(() -> {
                    passing = false;
                    if (ex != null || r == null) {
                        ExileLegends.LOG.error("The season's story pass failed ({})", s.turn(), ex);
                        return;
                    }
                    if (server.isRunning()) passed(server, s.turn(), r);
                }));
    }

    private static SeasonPass.Result pass(StoryWorld w, List<Reader> readers, Map<Integer, Integer> parties,
                                          List<Questline> open, SeasonPass.Memory last, long seed,
                                          java.util.function.Predicate<String> ended) {
        Director.Config cfg = Director.Config.inPlay();
        Choices choices = Choices.seeded(seed);
        List<List<Questline>> plans = new ArrayList<>();
        if (readers.isEmpty()) plans.add(Director.plan(w, cfg, choices).questlines());
        for (Reader r : readers) plans.add(Director.planFor(w, cfg, choices, r.ties(), r.memory()).questlines());
        // Each reader's plan in turn, so the realm's few openings go round the characters awake.
        Map<String, Questline> merged = new LinkedHashMap<>();
        int longest = plans.stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < longest; i++) {
            for (List<Questline> plan : plans) {
                if (i >= plan.size()) continue;
                Questline q = plan.get(i);
                if (!ended.test(q.id())) merged.putIfAbsent(q.id(), q);
            }
        }
        Director.Plan plan = new Director.Plan(List.copyOf(merged.values()), List.of(), List.of());
        return SeasonPass.run(w, open, plan, parties, last, SeasonPass.Config.defaults());
    }

    /** Parties standing in each realm: a company's party counts once, wherever its members are; one alone is a party. */
    private static Map<Integer, Integer> parties(MinecraftServer server, StoryWorld w) {
        Map<Integer, Set<UUID>> in = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            Optional<LandId> land = RealmTrade.landAt(server, p.serverLevel(), p.blockPosition()).map(l -> l.id());
            if (land.isEmpty()) continue;
            UUID party = Fellows.party(p).map(c -> c.id()).orElse(Characters.id(p));
            in.computeIfAbsent(SeasonPass.realm(w, land.get()), k -> new HashSet<>()).add(party);
        }
        Map<Integer, Integer> out = new HashMap<>();
        in.forEach((realm, who) -> out.put(realm, who.size()));
        return out;
    }

    /** The pass's result joins the ledger: those who shared what closed or was recast read of it in their Journal. */
    private static void passed(MinecraftServer server, int turn, SeasonPass.Result r) {
        StoryData data = StoryData.get(server);
        Map<String, Questline> was = new HashMap<>();
        data.open().forEach(q -> was.put(q.id(), q));
        for (Adapted a : r.closed()) {
            Questline q = a.questline();
            data.run(q.id()).ifPresent(run -> {
                String key = a.closure().map(Adapted.Closure::key).orElse("story.closed.settled");
                for (UUID c : run.members()) {
                    LedgerNotes.add(server, c, key, List.of(StoryText.title(q)));
                    ServerPlayer p = Characters.awake(server, c);
                    if (p != null) unpin(p, q.id());
                }
            });
        }
        for (Questline q : r.open()) {
            Questline old = was.get(q.id());
            if (old == null || old.equals(q)) continue;
            data.run(q.id()).ifPresent(run -> run.members().forEach(c ->
                    LedgerNotes.add(server, c, StoryText.BASE + "note.recast", List.of(StoryText.title(q)))));
        }
        List<Questline> now = new ArrayList<>(r.open());
        data.open().stream().filter(StoryEvents::is).forEach(now::add);
        data.passed(now, r.next(), turn);
        RealmStory.world(server).ifPresent(w -> {
            data.runs().forEach(run -> repin(server, w, data, run));
            StoryWriting.ask(server, w, data);   // the writer writes the new hooks ahead of the players (#3466)
        });
        ExileLegends.LOG.info("The season's story ({}): {} open, {} opened, {} closed", turn, r.open().size(),
                r.opened().size(), r.closed().size());
    }

    /** Runs the pass now on the ledger as it stands (an op's command). */
    static boolean passNow(MinecraftServer server) {
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty()) return false;
        season(server, new SimService.Season(w.get().turn(), List.of(), w.get().s), w.get());
        return true;
    }

    // ---- Offers: talk, the board, the patron ---------------------------------------------------------------------

    /** The questlines a character could take up, in the ledger's order: open, and not theirs already. */
    static List<Questline> offered(StoryData data, UUID character) {
        return data.open().stream().filter(q -> !StoryEvents.is(q))   // an event's road is its reader's own
                .filter(q -> data.run(q.id()).filter(r -> r.shares(character)).isEmpty()).toList();
    }

    /** Those of them a town at {@code town} has word of: its own realm's, and those whose patron holds court near. */
    static List<Questline> wordOf(MinecraftServer server, StoryWorld w, StoryData data, UUID character, BlockPos town) {
        int realm = RealmTrade.landAt(server, server.overworld(), town).map(l -> SeasonPass.realm(w, l.id()))
                .orElse(SeasonPass.NO_REALM);
        return offered(data, character).stream().filter(q -> {
            if (realm != SeasonPass.NO_REALM && SeasonPass.realm(w, q) == realm) return true;
            return q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w, r))
                    .filter(pl -> pl.distance(town.getX(), town.getZ()) <= WORD_REACH).isPresent();
        }).toList();
    }

    /**
     * A townsperson's word of an undertaking (talk's news): the one the character has not been told that differs most
     * from what they remember ({@link Variety#offer}, #1732), opened as its mood opens, with its patron's court pinned.
     */
    public static Optional<Component> rumour(ServerPlayer player, BlockPos town) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty() || player.serverLevel().dimension() != Level.OVERWORLD) return Optional.empty();
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(player);
        Optional<Questline> pick = Variety.offer(wordOf(server, w.get(), data, me, town), data.memory(me), w.get());
        if (pick.isEmpty()) return Optional.empty();
        Questline q = pick.get();
        data.told(List.of(me), new Variety.Told(q.id(), Signature.of(q, w.get()), w.get().turn()));
        q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w.get(), r))
                .ifPresent(pl -> pin(player, BOARD + q.id() + ":hook", pl, StoryText.patron(server, q)));
        return Optional.of(StoryText.opening(data, me, q.telling().mood()).append(" ")
                .append(StoryText.hook(server, w.get(), q)));
    }

    /** A board's card for a questline: its title, and its hook as townsfolk tell it. */
    public record Card(String id, ItemStack icon, Component title, Component hook) {
    }

    /** The undertakings a town's board has word of, as cards. */
    public static List<Card> cards(ServerPlayer player, BlockPos town) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty() || player.serverLevel().dimension() != Level.OVERWORLD) return List.of();
        StoryData data = StoryData.get(server);
        List<Card> out = new ArrayList<>();
        for (Questline q : wordOf(server, w.get(), data, Characters.id(player), town)) {
            out.add(new Card(BOARD + q.id(), new ItemStack(Items.WRITABLE_BOOK), StoryText.title(q),
                    StoryText.hook(server, w.get(), q)));
        }
        return out;
    }

    /** A board's card picked: the questline is taken up. */
    public static boolean pick(ServerPlayer player, String card) {
        return card.startsWith(BOARD) && take(player, card.substring(BOARD.length()));
    }

    /** A character takes a questline up; the members of their party awake take it with them. */
    public static boolean take(ServerPlayer player, String questline) {
        MinecraftServer server = player.server;
        StoryData data = StoryData.get(server);
        Optional<StoryWorld> w = RealmStory.world(server);
        Optional<Questline> q = data.questline(questline);
        UUID me = Characters.id(player);
        if (w.isEmpty() || q.isEmpty() || data.run(questline).filter(r -> r.shares(me)).isPresent()) return false;
        StoryRun run = data.run(questline).map(r -> r.with(me))
                .orElseGet(() -> StoryRun.begun(questline, me, WorldCalendar.today(server)));
        List<UUID> fresh = new ArrayList<>(List.of(me));
        for (ServerPlayer o : Fellows.partyAwake(player)) {
            UUID c = Characters.id(o);
            if (!run.shares(c)) fresh.add(c);
            run = run.with(c);
        }
        data.run(run);
        data.told(fresh, new Variety.Told(questline, Signature.of(q.get(), w.get()), w.get().turn()));
        for (UUID c : fresh) {
            LedgerNotes.add(server, c, StoryText.BASE + "note.taken",
                    List.of(StoryText.title(q.get()), Component.literal(StoryText.patron(server, q.get()))));
            ServerPlayer p = Characters.awake(server, c);
            if (p != null) p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        repin(server, w.get(), data, run);
        return true;
    }

    /** A character awake again shares what their party took up while they slept, and has their pins. */
    private static void joined(ServerPlayer player) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty()) return;
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(player);
        Set<UUID> party = Fellows.partyAwake(player).stream().map(Characters::id).collect(Collectors.toSet());
        for (StoryRun run : data.runs()) {
            if (run.shares(me) || run.members().stream().noneMatch(party::contains)) continue;
            data.questline(run.questline()).ifPresent(q -> {
                data.run(run.with(me));
                data.told(List.of(me), new Variety.Told(q.id(), Signature.of(q, w.get()), w.get().turn()));
                LedgerNotes.add(server, me, StoryText.BASE + "note.taken",
                        List.of(StoryText.title(q), Component.literal(StoryText.patron(server, q))));
            });
        }
        data.runsOf(me).forEach(run -> repin(server, w.get(), data, run));
    }

    // ---- The second's test ---------------------------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 11) return;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty()) return;
        StoryData data = StoryData.get(server);
        for (StoryRun run : data.runs()) {
            Optional<Questline> q = data.questline(run.questline());
            List<ServerPlayer> awake = awake(server, run);
            if (q.isEmpty() || awake.isEmpty()) continue;
            try {
                advance(server, w.get(), data, q.get(), run, awake);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("The undertaking {} could not be read", run.questline(), ex);
            }
        }
        SAID.clear();
        if (server.getTickCount() % 100 == 11) {
            StoryFigures.tend(server, w.get(), data);
            written(server, w.get(), data);
        }
        if (server.getTickCount() % 1200 == 11) StoryWriting.ask(server, w.get(), data);   // the hooks unwritten (#3466)
    }

    /**
     * What is written at a place offers the matter that turns on it (the lore's hook): a character who comes to a
     * site an open questline casts, and has not been told of it, reads the place's name and the hook there, and the
     * patron's court is pinned.
     */
    private static void written(MinecraftServer server, StoryWorld w, StoryData data) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            UUID me = Characters.id(p);
            Set<String> heard = data.sheet(me).told().stream().map(Variety.Told::questline).collect(Collectors.toSet());
            for (Questline q : offered(data, me)) {
                if (heard.contains(q.id())) continue;
                Optional<StoryPlaces.Place> site = q.role(Role.SITE).flatMap(r -> StoryPlaces.of(server, w, r));
                if (site.isEmpty() || !StoryPlaces.at(p, site.get())) continue;
                data.told(List.of(me), new Variety.Told(q.id(), Signature.of(q, w), w.turn()));
                q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w, r))
                        .ifPresent(pl -> pin(p, BOARD + q.id() + ":hook", pl, StoryText.patron(server, q)));
                Cue.read(p, List.of(Component.literal(site.get().name()), StoryText.hook(server, w, q)));
                break;
            }
        }
    }

    static List<ServerPlayer> awake(MinecraftServer server, StoryRun run) {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID c : run.members()) {
            ServerPlayer p = Characters.awake(server, c);
            if (p != null && !p.isSpectator()) out.add(p);
        }
        return out;
    }

    /** An objective's key: the questline, where the run stands, and the objective's place in it. */
    static String key(StoryRun run, int at) {
        return run.questline() + "#" + run.step() + "/" + run.stage() + "/" + run.road().orElse("") + "/" + at;
    }

    /** Marks an objective as said or handed over: the next test meets it. */
    static void said(StoryRun run, int at) {
        SAID.add(key(run, at));
    }

    private static void advance(MinecraftServer server, StoryWorld w, StoryData data, Questline q, StoryRun run,
                                List<ServerPlayer> awake) {
        List<Ending> choice = run.choice(q);
        if (!choice.isEmpty() && run.picked(q).isEmpty()) {
            if (!run.asked()) {
                awake.forEach(p -> ask(server, p, q, choice));
                data.run(run.put());
            }
            return;
        }
        for (StoryRun.Open o : run.open(q)) {
            StoryRun ready = ready(server, w, data, q, run, o.objective(), awake);
            if (!ready.equals(run)) {   // something was handed out: the run is read again next second
                data.run(ready);
                return;
            }
            if (!met(server, w, data, run, o, awake)) continue;
            StoryRun now = data.run(run.questline()).orElse(run);   // the test may have handed something out
            landed(server, w, data, q, now.met(q, o.at()), awake);
            return;
        }
    }

    /** The roads of an open choice, put to a character as a letter with a line each. */
    private static void ask(MinecraftServer server, ServerPlayer p, Questline q, List<Ending> choice) {
        RealmStory.world(server).ifPresent(w -> {
            MutableComponent body = Component.translatable(StoryText.BASE + "roads.body", StoryText.title(q));
            List<Words.Reply> replies = new ArrayList<>();
            for (Ending e : choice) {
                MutableComponent line = StoryText.road(e);
                if (!e.objectives().isEmpty()) {
                    line.append(": ").append(StoryText.objective(server, w, e.objectives().get(0)));
                }
                replies.add(new Words.Reply(line, "/legends road " + q.id() + " " + e.key()));
            }
            String from = StoryText.patron(server, q);
            Words.letter(p, title(q), from.isEmpty() ? "-" : from, body, replies);
        });
        LedgerNotes.add(server, Characters.id(p), StoryText.BASE + "note.roads", List.of(StoryText.title(q)));
    }

    /** A letter's title: a book's is plain text, so the questline's key stands in where no English is at hand. */
    private static String title(Questline q) {
        String[] parts = q.id().split(":");
        String kind = parts[0].replace('_', ' ');
        return kind.isEmpty() ? "A matter" : Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
    }

    /** A road picked (the letter's line, {@code /legends road}). */
    public static boolean road(ServerPlayer player, String questline, String ending) {
        MinecraftServer server = player.server;
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(player);
        Optional<Questline> q = data.questline(questline);
        Optional<StoryRun> run = data.run(questline).filter(r -> r.shares(me));
        Optional<StoryWorld> w = RealmStory.world(server);
        if (q.isEmpty() || run.isEmpty() || w.isEmpty()) return false;
        Optional<Ending> e = run.get().choice(q.get()).stream().filter(x -> x.key().equals(ending)).findFirst();
        if (e.isEmpty()) return false;
        StoryRun picked = run.get().pick(q.get(), ending);
        data.run(picked);
        for (UUID c : picked.members()) {
            LedgerNotes.add(server, c, StoryText.BASE + "note.road", List.of(StoryText.title(q.get()), StoryText.road(e.get())));
        }
        repin(server, w.get(), data, picked);
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    // ---- What an objective needs in hand ---------------------------------------------------------------------------

    /** A token of something carried: a sealed paper the story knows by its questline and what it is. */
    static ItemStack token(String questline, Objective.Carry carry) {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.CUSTOM_NAME, Component.translatable(StoryText.BASE + "token."
                + carry.name().toLowerCase(Locale.ROOT)));
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString(TOKEN, questline + "|" + carry.name()));
        return s;
    }

    private static boolean isToken(ItemStack s, String questline, Objective.Carry carry) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return !s.isEmpty() && d != null && d.contains(TOKEN)
                && d.copyTag().getString(TOKEN).equals(questline + "|" + carry.name());
    }

    /** The slot of the first stack a player carries that {@code is} takes; -1 when none. */
    private static int slot(ServerPlayer p, java.util.function.Predicate<ItemStack> is) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (is.test(p.getInventory().getItem(i))) return i;
        return -1;
    }

    static boolean holdsHeirloom(ServerPlayer p, int artifact) {
        return DelveGoods.carries(p, artifact);
    }

    private static boolean paper(Objective.Carry c) {
        return switch (c) {
            case PETITION, ENVOY_OFFER, WARNING, RELIEF, LEVY, PROOF -> true;
            default -> false;
        };
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1.0F);
    }

    /**
     * Hands out what an open objective has the party carry, once: a paper for a petition, an offer, a warning, relief,
     * a levy's roll or a proof not lifted by hand; an heirloom that lies in the open, where it was lost, once a member
     * stands there. The run after, or the same run when nothing was due.
     */
    private static StoryRun ready(MinecraftServer server, StoryWorld w, StoryData data, Questline q, StoryRun run,
                                  Objective o, List<ServerPlayer> awake) {
        if ((o.verb() == Verb.DELIVER || o.verb() == Verb.ESCORT) && paper(o.carry())) {
            String given = o.carry() == Objective.Carry.PROOF ? "token:PROOF" : "token:" + o.carry() + ":" + run.step();
            if (!run.given().contains(given)) {
                give(awake.get(0), token(q.id(), o.carry()));
                return run.gave(given);
            }
        }
        if ((o.verb() == Verb.RECOVER || o.verb() == Verb.TAKE) && o.target() instanceof Ref.ArtifactRef a) {
            String given = "heirloom:" + a.v();
            Optional<Artifact> art = w.artifact(a.id());
            if (run.given().contains(given) || art.isEmpty() || art.get().holder().isPresent()) return run;
            Optional<StoryPlaces.Place> at = StoryPlaces.of(server, w, a);
            if (at.isEmpty() || at.get().site().isPresent() && hoarded(server, at.get())) return run;
            ServerLevel level = server.overworld();
            for (ServerPlayer p : awake) {
                if (p.serverLevel() != level || at.get().distance(p.getX(), p.getZ()) > 24) continue;
                BlockPos ground = at.get().ground(level);
                level.addFreshEntity(new ItemEntity(level, ground.getX() + 0.5, ground.getY() + 0.5, ground.getZ() + 0.5,
                        DelveGoods.heirloom(level, art.get())));
                return run.gave(given);
            }
        }
        return run;
    }

    /** Whether a site has a delve whose hoard holds what was lost in it: then the hoard is where it is found. */
    private static boolean hoarded(MinecraftServer server, StoryPlaces.Place place) {
        return DelveData.get(server).delve(place.site().getAsInt()).isPresent();
    }

    // ---- Whether an objective is met -------------------------------------------------------------------------------

    private static boolean met(MinecraftServer server, StoryWorld w, StoryData data, StoryRun run, StoryRun.Open open,
                               List<ServerPlayer> awake) {
        Objective o = open.objective();
        String key = key(run, open.at());
        if (SAID.contains(key)) return true;
        Optional<StoryPlaces.Place> place = StoryPlaces.of(server, w, o.at().map(l -> (Ref) l).orElse(o.target()));
        Optional<StoryPlaces.Place> target = StoryPlaces.of(server, w, o.target()).or(() -> place);
        Optional<PersonId> who = StoryText.person(w, o.target());
        return switch (o.verb()) {
            case REACH -> target.isPresent() && awake.stream().anyMatch(p -> StoryPlaces.at(p, target.get()));
            case READ -> {
                Optional<ServerPlayer> reader = target.flatMap(t -> awake.stream().filter(p -> StoryPlaces.at(p, t)).findFirst());
                reader.ifPresent(p -> read(server, w, p, o, target.get()));
                yield reader.isPresent();
            }
            // Speaking, finding and handing over are done to the figure's face (StoryFigures); a target with no
            // living body (a town, a land) is met where it is.
            case TALK, FIND -> who.isEmpty() ? target.isPresent() && awake.stream().anyMatch(p -> StoryPlaces.at(p, target.get()))
                    : o.verb() == Verb.FIND && StoryFigures.near(server, who.get(), awake, 16);
            case DELIVER -> who.isEmpty() && target.isPresent() && awake.stream()
                    .filter(p -> StoryPlaces.at(p, target.get())).anyMatch(p -> pay(p, run, o));
            case ESCORT -> {
                if (target.isEmpty()) yield false;
                if (o.carry() == Objective.Carry.PERSON) {
                    yield o.with().flatMap(r -> StoryText.person(w, r))
                            .filter(c -> StoryFigures.brought(server, c, target.get(), awake)).isPresent();
                }
                yield awake.stream().filter(p -> StoryPlaces.at(p, target.get())).anyMatch(p -> pay(p, run, o));
            }
            case SLAY -> switch (o.target()) {
                case Ref.BeastRef b -> w.beast(b.id()).map(x -> x.slain().isPresent()).orElse(true)
                        || DelveData.get(server).isBeastSlain(b.v());
                default -> who.isPresent() ? !w.alive(who.get()) || data.isSlain(who.get().v()) : !w.alive(o.target());
            };
            case RECOVER -> o.target() instanceof Ref.ArtifactRef a && awake.stream().anyMatch(p -> holdsHeirloom(p, a.v()));
            case TAKE -> {
                if (o.target() instanceof Ref.ArtifactRef a) yield awake.stream().anyMatch(p -> holdsHeirloom(p, a.v()));
                // A proof is lifted where it is kept, by one who goes in quiet.
                Optional<ServerPlayer> thief = target.flatMap(t -> awake.stream()
                        .filter(p -> p.isShiftKeyDown() && StoryPlaces.at(p, t)
                                && (t.range() <= 0 || StoryPlaces.away(p, t) <= 12)).findFirst());
                if (thief.isPresent() && !run.given().contains("token:PROOF")) {
                    give(thief.get(), token(run.questline(), Objective.Carry.PROOF));
                    data.run(run.gave("token:PROOF"));
                }
                yield thief.isPresent();
            }
            case DEFEND -> target.isPresent() && defended(server, key, target.get(), awake);
        };
    }

    /** A place's account read out to the one who came to read it. */
    private static void read(MinecraftServer server, StoryWorld w, ServerPlayer p, Objective o, StoryPlaces.Place place) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(place.name().isBlank() ? StoryText.name(server, o.target()) : place.name()));
        if (place.site().isPresent()) {
            com.cybersicilian.exile_legends.realm.RealmData.siteAccount(server, place.site().getAsInt())
                    .ifPresent(a -> a.lines().forEach(l -> lines.add(Component.literal(l))));
        }
        if (lines.size() == 1) lines.add(Component.translatable(StoryText.BASE + "read.bare"));
        Cue.read(p, lines);
    }

    /**
     * What a delivery takes from the one who brings it: the heirloom, the weregild from their purse, the paper. True
     * when they had it and it went.
     */
    static boolean pay(ServerPlayer p, StoryRun run, Objective o) {
        switch (o.carry()) {
            case NONE, PERSON -> {
                return true;
            }
            case WEREGILD -> {
                return Purse.take(p, WEREGILD);
            }
            case HEIRLOOM -> {
                int slot = slot(p, s -> o.with().filter(r -> r instanceof Ref.ArtifactRef).map(r -> DelveGoods.heirloomId(s)
                        .stream().anyMatch(id -> id == r.v())).orElseGet(() -> DelveGoods.heirloomId(s).isPresent()));
                if (slot < 0) return false;
                p.getInventory().setItem(slot, ItemStack.EMPTY);
                return true;
            }
            default -> {
                int slot = slot(p, s -> isToken(s, run.questline(), o.carry()));
                if (slot < 0) return false;
                p.getInventory().getItem(slot).shrink(1);
                return true;
            }
        }
    }

    /** Whether a delivery could be made now, without making it. */
    static boolean canPay(ServerPlayer p, StoryRun run, Objective o) {
        return switch (o.carry()) {
            case NONE, PERSON -> true;
            case WEREGILD -> Purse.spendable(p) >= WEREGILD;
            case HEIRLOOM -> slot(p, s -> o.with().filter(r -> r instanceof Ref.ArtifactRef).map(r -> DelveGoods
                    .heirloomId(s).stream().anyMatch(id -> id == r.v())).orElseGet(() -> DelveGoods.heirloomId(s).isPresent())) >= 0;
            default -> slot(p, s -> isToken(s, run.questline(), o.carry())) >= 0;
        };
    }

    /**
     * A town defended: its attackers beaten off today with a member there (the Chronicle says so), or a night's watch
     * kept by the party at it.
     */
    private static boolean defended(MinecraftServer server, String key, StoryPlaces.Place town, List<ServerPlayer> awake) {
        if (awake.stream().noneMatch(p -> StoryPlaces.at(p, town))) return false;
        long day = ChronicleData.day(server);
        String overworld = Level.OVERWORLD.location().toString();
        boolean beaten = !ChronicleData.get(server).chronicle.page(e -> e.day() == day && BEATEN.contains(e.kind())
                && e.distanceSq(overworld, town.x(), town.z()) <= 200 * 200, 0, 1).isEmpty();
        if (beaten) {
            WATCHED.remove(key);
            return true;
        }
        if (!LocalSky.isNightAt(server.overworld(), new BlockPos(town.x(), 0, town.z()))) return false;
        if (WATCHED.merge(key, 1, Integer::sum) < WATCH) return false;
        WATCHED.remove(key);
        return true;
    }

    // ---- What a move lands ---------------------------------------------------------------------------------------

    private static void landed(MinecraftServer server, StoryWorld w, StoryData data, Questline q, StoryRun.Moved moved,
                               List<ServerPlayer> awake) {
        StoryRun run = moved.run();
        for (StoryRun.Landed l : moved.landed()) {
            switch (l) {
                case StoryRun.Landed.StepDone s -> {
                    reward(server, w, data, run, s.step().rewards(), awake);
                    run.members().forEach(c -> LedgerNotes.add(server, c, StoryText.BASE + "note.step",
                            List.of(StoryText.title(q), Component.translatable(s.step().key()))));
                }
                case StoryRun.Landed.Ended e -> ended(server, w, data, q, run, e.ending(), awake);
            }
        }
        awake.forEach(p -> p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.9F));
        if (moved.over()) {
            data.end(q.id());
            awake.forEach(p -> unpin(p, q.id()));
            return;
        }
        data.run(run);
        repin(server, w, data, run);
    }

    /**
     * An ending landed (#3135, #1716): its deeds go to the simulation for the next season and into each member's
     * tally, their ties with the figures it touched move, an epithet may come of it, its rewards are paid, and the
     * Chronicle and the Journal tell it.
     */
    private static void ended(MinecraftServer server, StoryWorld w, StoryData data, Questline q, StoryRun run,
                              Ending ending, List<ServerPlayer> awake) {
        List<Epithet.Rule> table = EpithetTable.INSTANCE.rules();
        Map<UUID, List<Bond>> before = new HashMap<>();
        for (UUID c : run.members()) {
            StoryData.Sheet sheet = data.sheet(c);
            before.put(c, sheet.ties());
            Bonds.Result after = Bonds.after(c, sheet.ties(), q.id(), ending, w);
            Renown renown = sheet.renown().after(after.deeds(), table);
            List<Circle.Done> done = after.deeds().stream().map(d -> new Circle.Done(d, w.turn())).toList();
            data.sheet(c, s -> s.ties(after.ties()).renown(renown).did(done));
            named(server, c, sheet.renown(), renown);
            LedgerNotes.add(server, c, StoryText.BASE + "note.ended", List.of(StoryText.title(q), StoryText.road(ending)));
        }
        Optional<HouseId> keeper = awake.stream().map(RealmOrders::playerHouse).flatMap(Optional::stream).findFirst();
        // What the ties made of it goes too: an oath broken is a deed of its own (Bonds.Result).
        List<Deed> all = run.members().stream().findFirst()
                .map(c -> Bonds.after(c, before.get(c), q.id(), ending, w).deeds()).orElse(ending.deeds());
        send(server, data, all, w, keeper);
        reward(server, w, data, run, ending.rewards(), awake);
        if (!StoryEvents.is(q)) treatise(q, ending, awake);
        if (StoryEvents.is(q)) {   // an event's road done: its diary closes it, and the Chronicle keeps to questlines
            StoryEvents.roadDone(server, w, data, q, run);
            return;
        }
        ServerPlayer first = awake.get(0);
        String who = awake.stream().map(Characters::name).collect(Collectors.joining(" and "));
        ChronicleData.record(first.serverLevel(), "story.ended", first.blockPosition(),
                Map.of("who", who, "patron", StoryText.patron(server, q)),
                awake.stream().map(ServerPlayer::getUUID).toList(), true);
    }

    /**
     * A treatise for an ending that leaves nothing in the hand (#1660's reward list, #3456): where the road chosen
     * pays no coin, heirloom or place, the patron gives a book from their shelves instead, a treatise of the acts the
     * questline belongs to. Each member awake gets one they have not read, picked by the questline's id so it is the
     * same book however often the ending is asked for; a member who has read them all gets none.
     */
    private static void treatise(Questline q, Ending ending, List<ServerPlayer> awake) {
        boolean inHand = ending.rewards().stream().anyMatch(r -> r instanceof Reward.Coin || r instanceof Reward.Heirloom
                || r instanceof Reward.Place);
        if (inHand) return;
        List<LoreBooks.Definition> shelf = LoreBooks.treatises(q.band().low(), q.band().high());
        for (ServerPlayer p : awake) {
            List<LoreBooks.Definition> unread = shelf.stream()
                    .filter(d -> !p.getData(LoreBooks.LIBRARY).has(d.id().toString())).toList();
            if (unread.isEmpty()) continue;
            LoreBooks.Definition book = unread.get(Math.floorMod(q.id().hashCode(), unread.size()));
            give(p, LoreBooks.copy(book));
            LedgerNotes.add(p.server, Characters.id(p), StoryText.BASE + "note.treatise",
                    List.of(Component.literal(StoryText.patron(p.server, q)), Component.literal(book.title())));
        }
    }

    /**
     * Word of an undertaking that reaches a character outside talk (#3456): from a book about a storied place, at a
     * feast's board, behind a strike. Of the questlines open to them that {@code which} picks and they have not been
     * told, the one least like what they remember ({@link Variety#offer}) is told: it joins their memory, its patron's
     * court is pinned, and the Journal notes it under {@code note} (the questline's title, then who asks). False
     * when there is none to tell.
     */
    static boolean tell(ServerPlayer player, java.util.function.Predicate<Questline> which, String note) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty()) return false;
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(player);
        List<Questline> open = offered(data, me).stream().filter(which).toList();
        Optional<Questline> pick = Variety.offer(open, data.memory(me), w.get());
        if (pick.isEmpty()) return false;
        Questline q = pick.get();
        data.told(List.of(me), new Variety.Told(q.id(), Signature.of(q, w.get()), w.get().turn()));
        q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w.get(), r))
                .ifPresent(pl -> pin(player, BOARD + q.id() + ":hook", pl, StoryText.patron(server, q)));
        LedgerNotes.add(server, me, StoryText.BASE + note,
                List.of(StoryText.title(q), Component.literal(StoryText.patron(server, q))));
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    /**
     * A lore book that tells a storied place's account was read (Core's {@code LoreBooks.onSiteRead}, #1660's
     * lore-book hook): the matter that turns on that place is told, wherever the book was opened.
     */
    static void bookRead(ServerPlayer player, int site) {
        tell(player, q -> q.role(Role.SITE).filter(r -> r instanceof Ref.SiteRef s && s.id().v() == site).isPresent(),
                "note.book");
    }

    /** A name earned (#1716): the Journal says so, and the Chronicle where the character is awake to be seen. */
    private static void named(MinecraftServer server, UUID c, Renown was, Renown now) {
        if (now.epithet().isEmpty() || now.epithet().equals(was.epithet())) return;
        Epithet e = now.epithet().get();
        LedgerNotes.add(server, c, StoryText.BASE + "note.epithet", List.of(Component.translatable(e.key())));
        ServerPlayer p = Characters.awake(server, c);
        if (p == null) return;
        String word = e.key().substring(e.key().lastIndexOf('.') + 1);
        ChronicleData.record(p.serverLevel(), "story.epithet", p.blockPosition(), Map.of("who", Characters.name(p),
                "name", "the " + Character.toUpperCase(word.charAt(0)) + word.substring(1)), List.of(p.getUUID()), true);
    }

    /** Days on which a character has been told their name already, so a town says it once a day. */
    private static final Map<UUID, Long> NAMED = new HashMap<>();

    /** What townsfolk say of a character who has a name (#1716): the name, once a day. */
    public static Optional<Component> named(ServerPlayer player) {
        UUID me = Characters.id(player);
        Optional<Epithet> e = StoryData.get(player.server).sheet(me).renown().epithet();
        long day = WorldCalendar.today(player.server);
        if (e.isEmpty() || NAMED.getOrDefault(me, Long.MIN_VALUE) >= day) return Optional.empty();
        NAMED.put(me, day);
        return Optional.of(Component.translatable(StoryText.BASE + "rumour.named", Characters.name(player),
                Component.translatable(e.get().key())));
    }

    /**
     * A character seated in a house of the ledger is tied to whom they wed there (#1716): the couple's tie is the
     * player's end of a family's marriage, and {@link Bonds#after} leaves it be until a deed wrongs them.
     */
    private static void wed(StoryData data, StoryWorld w, UUID character) {
        String me = character.toString();
        for (com.cybersicilian.exile.rules.realm.model.Seat seat : w.s.seats()) {
            if (!seat.character().equals(me)) continue;
            Optional<PersonId> spouse = w.person(seat.person()).flatMap(x -> x.spouse()).filter(x -> w.alive(x));
            if (spouse.isEmpty()) continue;
            data.sheet(character, sheet -> {
                if (Bonds.with(sheet.ties(), spouse.get()).filter(b -> b.kind() == Bond.Kind.COUPLE).isPresent()) return sheet;
                List<Bond> ties = new ArrayList<>(sheet.ties());
                ties.removeIf(b -> b.other().equals(spouse.get()));
                ties.add(new Bond(character, spouse.get(), Bond.Kind.COUPLE, "marriage", "wed", w.turn()));
                ties.sort(java.util.Comparator.comparingInt(b -> b.other().v()));
                return sheet.ties(ties);
            });
        }
    }

    /** Deeds done in play, to the simulation: each under an id of its own, so none counts twice. */
    static void send(MinecraftServer server, StoryData data, List<Deed> deeds, StoryWorld w, Optional<HouseId> keeper) {
        WorldDeeds.of(deeds, w, keeper).forEach(d -> ExileServices.sim().deed("story/" + data.nextDeed(), d));
    }

    /**
     * Deeds done outside an ending (a figure killed on the road, an event's reply, a scene's choice) for one
     * character: the simulation, their tally and ties, and an epithet if one comes of it.
     */
    static void did(MinecraftServer server, StoryWorld w, StoryData data, ServerPlayer p, String story, String chosen,
                    List<Deed> deeds, List<Reward> terms) {
        UUID c = Characters.id(p);
        StoryData.Sheet sheet = data.sheet(c);
        Bonds.Result after = Bonds.after(c, sheet.ties(), story, chosen, deeds, terms, w);
        Renown renown = sheet.renown().after(after.deeds(), EpithetTable.INSTANCE.rules());
        List<Circle.Done> done = after.deeds().stream().map(d -> new Circle.Done(d, w.turn())).toList();
        data.sheet(c, s -> s.ties(after.ties()).renown(renown).did(done));
        named(server, c, sheet.renown(), renown);
        send(server, data, after.deeds(), w, RealmOrders.playerHouse(p));
    }

    /** Pays rewards out: standing and titles to every member, things and coin to those awake. */
    static void reward(MinecraftServer server, StoryWorld w, StoryData data, StoryRun run, List<Reward> rewards,
                       List<ServerPlayer> awake) {
        for (Reward r : rewards) {
            switch (r) {
                case Reward.Standing s -> run.members().forEach(c ->
                        data.sheet(c, x -> x.stood(s.with().v(), s.gained() ? STANDING : -STANDING)));
                case Reward.Title t -> run.members().forEach(c -> {
                    if (data.sheet(c).titles().contains(t)) return;
                    data.sheet(c, x -> x.titled(t));
                    LedgerNotes.add(server, c, StoryText.BASE + "note.title", List.of(Component.translatable(
                            StoryText.BASE + "rank." + t.rank().name().toLowerCase(Locale.ROOT)), StoryText.named(server, t.of())));
                });
                case Reward.Heirloom h -> {
                    if (awake.stream().anyMatch(p -> holdsHeirloom(p, h.artifact().v()))) continue;
                    w.artifact(h.artifact().id()).ifPresent(a -> give(awake.get(0), DelveGoods.heirloom(server.overworld(), a)));
                }
                case Reward.Coin c -> {
                    long sum = coin(server, w, c);
                    if (sum <= 0) continue;
                    long each = Math.max(1, sum / awake.size());
                    awake.forEach(p -> {
                        Purse.add(p, each);
                        p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.6F);
                    });
                }
                case Reward.Place p -> {
                    ItemStack deed = new ItemStack(CommonsRegistries.OUTPOST_DEED.get());
                    deed.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                            Component.translatable(StoryText.BASE + "deed.lore", StoryText.name(server, p.land())))));
                    give(awake.get(0), deed);
                }
            }
        }
    }

    /** A town's coin for a reward: a tenth of the treasury of the town that stands there, capped; the town pays it. */
    private static long coin(MinecraftServer server, StoryWorld w, Reward.Coin c) {
        Optional<SettlementData.Town> town = w.landOf(c.paidBy()).flatMap(l -> StoryPlaces.town(server, l));
        if (town.isPresent()) {
            long sum = Math.min(COIN_CAP, town.get().settlement.market.treasury() / 10);
            if (sum > 0) {
                town.get().settlement.market.addTreasury(-sum);
                SettlementData.get(server).setDirty();
            }
            return sum;
        }
        return w.town(c.paidBy().id()).map(t -> Math.min(COIN_CAP, t.treasuryCopper() / 10)).orElse(0L);
    }

    // ---- The atlas' pins and the Journal's open lines --------------------------------------------------------------

    static void pin(ServerPlayer player, String key, StoryPlaces.Place place, String name) {
        pin(player, key, place, name, false);
    }

    private static void pin(ServerPlayer player, String key, StoryPlaces.Place place, String name, boolean objective) {
        CompoundTag places = player.getPersistentData().getCompound(LedgerPlaces.KEY);
        BlockPos at = place.pin(player.server.overworld());
        CompoundTag pin = new CompoundTag();
        pin.putString("name", name.isBlank() ? place.name() : name);
        pin.putString("kind", PIN);
        // Keep the Ledger entry, but leave live objectives off permanent map sheets and the discovery compass.
        if (objective) pin.putBoolean("objective", true);
        pin.putInt("x", at.getX());
        pin.putInt("y", at.getY());
        pin.putInt("z", at.getZ());
        pin.putLong("day", player.level().getDayTime() / 24_000L);
        places.put(key, pin);
        player.getPersistentData().put(LedgerPlaces.KEY, places);
    }

    static void unpin(ServerPlayer player, String questline) {
        CompoundTag places = player.getPersistentData().getCompound(LedgerPlaces.KEY);
        String prefix = BOARD + questline + ":";
        Set<String> mine = new LinkedHashSet<>(places.getAllKeys());
        mine.removeIf(k -> !k.startsWith(prefix));
        if (mine.isEmpty()) return;
        mine.forEach(places::remove);
        player.getPersistentData().put(LedgerPlaces.KEY, places);
    }

    /** A run's pins for its members awake: one for each open objective's place, and none of what is behind it. */
    static void repin(MinecraftServer server, StoryWorld w, StoryData data, StoryRun run) {
        Optional<Questline> q = data.questline(run.questline());
        if (q.isEmpty()) return;
        for (ServerPlayer p : awake(server, run)) {
            unpin(p, run.questline());
            for (StoryRun.Open o : run.open(q.get())) {
                Objective ob = o.objective();
                StoryFigures.destination(server, w, ob)
                        .ifPresent(pl -> pin(p, BOARD + run.questline() + ":" + o.at(), pl, StoryText.name(server, ob.target()), true));
            }
        }
    }

    /** The Journal's lines for what a character has open: one for each objective, or that a road is to be picked. */
    private static List<LedgerNotes.Note> journal(ServerPlayer player) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> w = RealmStory.world(server);
        if (w.isEmpty()) return List.of();
        StoryData data = StoryData.get(server);
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (StoryRun run : data.runsOf(Characters.id(player))) {
            Optional<Questline> q = data.questline(run.questline());
            if (q.isEmpty()) continue;
            if (!run.choice(q.get()).isEmpty() && run.picked(q.get()).isEmpty()) {
                out.add(new LedgerNotes.Note(StoryText.BASE + "journal.choose", LedgerNotes.UNDATED,
                        List.of(StoryText.title(q.get()))));
                continue;
            }
            for (StoryRun.Open o : run.open(q.get())) {
                out.add(new LedgerNotes.Note(StoryText.BASE + "journal.open", LedgerNotes.UNDATED,
                        List.of(StoryText.title(q.get()), StoryText.objective(server, w.get(), o.objective()))));
            }
        }
        return out;
    }

    /** What a figure's house thinks of a character: their standing with it, as rewards left it. */
    public static int standing(MinecraftServer server, UUID character, HouseId house) {
        return StoryData.get(server).sheet(character).standing(house.v());
    }
}
