package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.story.Bond;
import com.cybersicilian.exile.rules.story.Bonds;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Epithet;
import com.cybersicilian.exile.rules.story.Happening;
import com.cybersicilian.exile.rules.story.Letter;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Reply;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.Tutelage;
import com.cybersicilian.exile.rules.story.Variety;
import com.cybersicilian.exile.rules.story.Verb;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.delve.DelveGoods;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.roads.TravelerEntity;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The ledger's figures in a body (docs/exile-ai.md § Places in the story, #1660): a patron, a target, a holder or a
 * charge stands at their court while a player is near, as a walker in a noble's or a courtier's clothes
 * ({@link StoryActors}). Speaking to one does what the open objective asks of them (a word, a thing handed over, an
 * heirloom yielded or lifted, a charge who sets out beside the party); a patron with something to ask offers it; and
 * anyone else greets the player as their ties, their standing and the name their deeds earned them have it (#1716),
 * or, stooped to, teaches them their craft or is taught it (the mentor's and the apprentice's tie).
 * A figure a player kills is dead in the ledger from the next season.
 */
public final class StoryFigures {
    static final String FIGURE = "figure:";
    /** Most figures standing at once. */
    private static final int MOST = 12;
    /** Blocks from a charge within which the party walks with them. */
    private static final double BESIDE = 24;

    /** Charges who have set out with a party, by person. */
    private static final Set<Integer> ESCORTED = new HashSet<>();

    private StoryFigures() {}

    static void init() {
        StoryActors.part(FIGURE, new StoryActors.Part() {
            @Override
            public void spoke(ServerLevel level, TravelerEntity body, String key, ServerPlayer by) {
                StoryFigures.spoke(level, body, person(key), by);
            }

            @Override
            public void fell(ServerLevel level, TravelerEntity body, String key, DamageSource source) {
                StoryFigures.fell(level, body, person(key), source);
            }
        });
        QuestPins.invitations(StoryFigures::invitations);
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return List.of();   // no mark over a figure's head (docs/feedback.md): they are found by word and by pin
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return StoryFigures.held(player);
            }
        });
    }

    private static int person(String key) {
        try {
            return Integer.parseInt(key.substring(FIGURE.length()));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    static String key(PersonId p) {
        return FIGURE + p.v();
    }

    /** The look a figure keeps for life. */
    static UUID look(int person) {
        return new UUID(0x6669677572L, person);
    }

    // ---- Standing them -------------------------------------------------------------------------------------------

    /** Stands the figures the open questlines need where a player is near their court, and takes away the rest. */
    static void tend(MinecraftServer server, StoryWorld w, StoryData data) {
        StoryActors.sweep(server);
        ServerLevel level = server.overworld();
        if (level.players().isEmpty()) return;
        Set<Integer> wanted = new TreeSet<>();
        for (Questline q : data.open()) {
            q.role(Role.PATRON).flatMap(r -> StoryText.person(w, r)).ifPresent(p -> wanted.add(p.v()));
        }
        for (StoryRun run : data.runs()) {
            Optional<Questline> q = data.questline(run.questline());
            if (q.isEmpty()) continue;
            for (StoryRun.Open o : run.open(q.get())) {
                StoryText.person(w, o.objective().target()).ifPresent(p -> wanted.add(p.v()));
                o.objective().with().flatMap(r -> StoryText.person(w, r)).ifPresent(p -> wanted.add(p.v()));
                holder(w, o.objective()).ifPresent(p -> wanted.add(p.v()));
            }
        }
        int standing = StoryActors.standing(FIGURE).size();
        for (int id : wanted) {
            if (standing >= MOST) break;
            PersonId p = new PersonId(id);
            if (!w.alive(p) || data.isSlain(id) || StoryActors.body(level, key(p)).isPresent()) continue;
            Optional<StoryPlaces.Place> court = StoryPlaces.of(server, w, Ref.of(p));
            if (court.isEmpty()) continue;
            int x = court.get().x() + (Math.floorMod(id, 5) - 2) * 2, z = court.get().z() + (Math.floorMod(id / 5, 5) - 2) * 2;
            boolean near = level.players().stream().anyMatch(pl -> !pl.isSpectator()
                    && Math.hypot(pl.getX() - x, pl.getZ() - z) <= StoryActors.NEAR);
            if (!near) continue;
            boolean rules = w.houseOf(p).flatMap(w::ruler).filter(r -> r.id().equals(p)).isPresent();
            if (StoryActors.stand(level, key(p), rules ? "noble" : "courtier", look(id),
                    Component.literal(StoryText.name(server, Ref.of(p))), x, z).isPresent()) standing++;
        }
    }

    /** The one who keeps the heirloom an objective is after: the ruler of the house that holds it. */
    private static Optional<PersonId> holder(StoryWorld w, Objective o) {
        if (o.verb() != Verb.TAKE && o.verb() != Verb.RECOVER || !(o.target() instanceof Ref.ArtifactRef a)) {
            return Optional.empty();
        }
        return w.artifact(a.id()).flatMap(Artifact::holder).flatMap(w::ruler).map(Person::id);
    }

    /** Whether a figure stands within {@code range} blocks of one of these players. */
    static boolean near(MinecraftServer server, PersonId p, List<ServerPlayer> players, double range) {
        return StoryActors.body(server.overworld(), key(p))
                .filter(b -> players.stream().anyMatch(pl -> pl.level() == b.level() && pl.distanceTo(b) <= range)).isPresent();
    }

    /** Whether a charge who set out with the party has been walked to a place, one of them still beside. */
    static boolean brought(MinecraftServer server, PersonId p, StoryPlaces.Place to, List<ServerPlayer> players) {
        Optional<TravelerEntity> body = StoryActors.body(server.overworld(), key(p));
        if (body.isEmpty()) {
            ESCORTED.remove(p.v());   // lost on the way: they are back at their court, to be fetched again
            return false;
        }
        if (!ESCORTED.contains(p.v())) return false;
        TravelerEntity b = body.get();
        double range = to.range() > 0 ? to.range() : StoryPlaces.COURT;
        if (to.distance(b.getX(), b.getZ()) > range || !near(server, p, players, BESIDE)) return false;
        ESCORTED.remove(p.v());
        return true;
    }

    // ---- Speaking to one -----------------------------------------------------------------------------------------

    private static void spoke(ServerLevel level, TravelerEntity body, int person, ServerPlayer by) {
        MinecraftServer server = level.getServer();
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty() || person < 0) return;
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        UUID me = Characters.id(by);
        PersonId id = new PersonId(person);
        for (StoryRun run : data.runsOf(me)) {
            Optional<Questline> q = data.questline(run.questline());
            if (q.isEmpty()) continue;
            for (StoryRun.Open o : run.open(q.get())) {
                Objective ob = o.objective();
                boolean charge = ob.verb() == Verb.ESCORT && ob.carry() == Objective.Carry.PERSON
                        && ob.with().flatMap(r -> StoryText.person(w, r)).filter(id::equals).isPresent();
                if (charge) {
                    Optional<StoryPlaces.Place> to = StoryPlaces.of(server, w, ob.target());
                    if (to.isEmpty()) continue;
                    ESCORTED.add(person);
                    body.walkTo(to.get().x() + 0.5, to.get().z() + 0.5);
                    say(body, "follow", to.get().name());
                    return;
                }
                if (holder(w, ob).filter(id::equals).isPresent() && ob.target() instanceof Ref.ArtifactRef a) {
                    String given = "heirloom:" + a.v();
                    if (run.given().contains(given)) continue;
                    if (ob.verb() == Verb.TAKE && !by.isShiftKeyDown()) {   // taken by stealth, not asked for
                        say(body, "guarded", StoryText.name(server, a));
                        return;
                    }
                    w.artifact(a.id()).ifPresent(art -> {
                        ItemStack s = DelveGoods.heirloom(level, art);
                        if (!by.getInventory().add(s)) by.drop(s, false);
                    });
                    data.run(run.gave(given));
                    if (ob.verb() == Verb.RECOVER) say(body, "yield", StoryText.name(server, a));
                    return;
                }
                if (StoryText.person(w, ob.target()).filter(id::equals).isEmpty()) continue;
                switch (ob.verb()) {
                    case TALK, FIND -> {
                        Undertakings.said(run, o.at());
                        say(body, "talk", Characters.name(by));
                        return;
                    }
                    case DELIVER -> {
                        if (Undertakings.pay(by, run, ob)) {
                            Undertakings.said(run, o.at());
                            say(body, "taken", Characters.name(by));
                        } else {
                            Cue.no(by, body, Why.MISSING);
                            Cue.overheard(by, body, Component.translatable(StoryText.BASE + "say.want", Component.translatable(
                                    StoryText.BASE + "token." + ob.carry().name().toLowerCase(Locale.ROOT))));
                        }
                        return;
                    }
                    case SLAY -> {
                        say(body, "threat", Characters.name(by));
                        return;
                    }
                    default -> { }
                }
            }
        }
        List<Questline> asks = Undertakings.offered(data, me).stream()
                .filter(q -> q.role(Role.PATRON).flatMap(r -> StoryText.person(w, r)).filter(id::equals).isPresent()).toList();
        Optional<Questline> pick = Variety.offer(asks, data.memory(me), w).or(() -> asks.stream().findFirst());
        if (pick.isPresent()) {
            Questline q = pick.get();
            Cue.say(body, StoryText.opening(data, me, q.telling().mood()).append(" ")
                    .append(Component.translatable(StoryText.BASE + "say.ask", StoryText.title(q))));
            Undertakings.take(by, q.id());
            return;
        }
        if (by.isShiftKeyDown() && lesson(server, w, data, body, id, by)) return;
        greet(server, w, data, body, id, by);
    }

    /** Who has had a lesson with which figure today: character, then figure, to the day. In memory; a restart forgives it. */
    private static final Map<UUID, Map<Integer, Long>> TAUGHT = new HashMap<>();

    /**
     * A trade taught (#1716 step 6, #3456): stooping to a figure who asks nothing is asking for a lesson in their craft.
     * The better of the two teaches ({@link Tutelage}): the figure for a town lesson's price, paid into the treasury
     * of the town at their court; the character for nothing. One lesson a figure a day. The first between two with no
     * tie makes the figure the character's mentor, or their apprentice. False when there is no lesson to have, so the
     * figure greets them instead.
     */
    private static boolean lesson(MinecraftServer server, StoryWorld w, StoryData data, TravelerEntity body, PersonId id,
                                  ServerPlayer by) {
        Optional<Person> figure = w.person(id).filter(Person::alive);
        if (figure.isEmpty()) return false;
        UUID me = Characters.id(by);
        Optional<Skill> skill = Skill.byId(Tutelage.craft(figure.get()));
        if (skill.isEmpty()) return false;
        Tutelage.Offer offer = Tutelage.offer(figure.get(), w.turn(), ExileSkills.level(by, skill.get()),
                Bonds.with(data.sheet(me).ties(), id), Market.priceLevel());
        if (offer.way() == Tutelage.Way.NEITHER) return false;
        long day = WorldCalendar.today(server);
        Component craft = Component.translatable("exile_core.skill." + skill.get().id());
        if (TAUGHT.getOrDefault(me, Map.of()).getOrDefault(id.v(), Long.MIN_VALUE) >= day) {
            Cue.say(body, Component.translatable(StoryText.BASE + "say.lesson.tomorrow", Characters.name(by)));
            return true;
        }
        if (offer.way() == Tutelage.Way.FIGURE_TEACHES) {
            long price = offer.lesson().price();
            if (!Purse.pay(by, price)) {
                Cue.no(by, body, Why.EMPTY);
                Cue.say(body, Component.translatable(StoryText.BASE + "say.lesson.short", craft));
                return true;
            }
            // The coin stays in the world: the court's town banks it. A court with no town standing keeps none.
            w.houseOf(id).flatMap(h -> StoryPlaces.town(server, w.home(h))).ifPresent(t -> {
                t.settlement.market.addTreasury(price);
                SettlementData.get(server).setDirty();
            });
            ExileXp.award(by, skill.get(), offer.lesson().xp());
            Cue.say(body, Component.translatable(StoryText.BASE + "say.lesson.teach", Characters.name(by), craft));
        } else {
            Cue.say(body, Component.translatable(StoryText.BASE + "say.lesson.learn", Characters.name(by), craft));
        }
        TAUGHT.computeIfAbsent(me, k -> new HashMap<>()).put(id.v(), day);
        data.sheet(me, sheet -> {
            List<Bond> ties = Tutelage.after(me, sheet.ties(), id, offer.way(), offer.skill(), w.turn());
            if (ties == sheet.ties()) return sheet;
            LedgerNotes.add(server, me, StoryText.BASE + "note." + (offer.way() == Tutelage.Way.FIGURE_TEACHES
                    ? "mentor" : "apprentice"), List.of(StoryText.named(server, Ref.of(id)), craft));
            return sheet.ties(ties);
        });
        return true;
    }

    /** How a figure greets someone they ask nothing of: by their tie, the name the player's deeds earned, their standing. */
    private static void greet(MinecraftServer server, StoryWorld w, StoryData data, TravelerEntity body, PersonId id,
                              ServerPlayer by) {
        StoryData.Sheet sheet = data.sheet(Characters.id(by));
        Optional<Bond> tie = Bonds.with(sheet.ties(), id);
        if (tie.isPresent()) {
            say(body, "greet." + tie.get().kind().name().toLowerCase(Locale.ROOT), Characters.name(by));
            return;
        }
        Optional<Epithet> known = sheet.renown().epithet();
        Optional<Person> p = w.person(id);
        if (known.isPresent() && p.isPresent()) {
            int regard = known.get().regard(p.get().traits());
            if (regard != 0) {
                Cue.say(body, Component.translatable(StoryText.BASE + "say.greet." + (regard > 0 ? "admire" : "scorn"),
                        Characters.name(by), Component.translatable(known.get().key())));
                return;
            }
        }
        int standing = w.houseOf(id).map(h -> sheet.standing(h.v())).orElse(0);
        say(body, standing >= Undertakings.STANDING ? "greet.well" : standing <= -Undertakings.STANDING ? "greet.ill"
                : "greet.plain", Characters.name(by));
    }

    private static void say(TravelerEntity body, String line, String arg) {
        Cue.say(body, Component.translatable(StoryText.BASE + "say." + line, arg));
    }

    // ---- One falls -----------------------------------------------------------------------------------------------

    private static void fell(ServerLevel level, TravelerEntity body, int person, DamageSource source) {
        ESCORTED.remove(person);
        MinecraftServer server = level.getServer();
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty() || person < 0 || !(source.getEntity() instanceof ServerPlayer killer)) return;
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        PersonId id = new PersonId(person);
        data.slain(person);
        Deed deed = Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(id));
        boolean asked = false;
        for (StoryRun run : data.runsOf(Characters.id(killer))) {
            Optional<Questline> q = data.questline(run.questline());
            if (q.isEmpty()) continue;
            StoryRun now = run;
            for (StoryRun.Open o : run.open(q.get())) {
                Objective ob = o.objective();
                if (ob.verb() == Verb.SLAY && StoryText.person(w, ob.target()).filter(id::equals).isPresent()) asked = true;
                // What their house kept falls with them.
                if (holder(w, ob).filter(id::equals).isPresent() && ob.target() instanceof Ref.ArtifactRef a
                        && !now.given().contains("heirloom:" + a.v())) {
                    w.artifact(a.id()).ifPresent(art -> body.spawnAtLocation(DelveGoods.heirloom(level, art)));
                    now = now.gave("heirloom:" + a.v());
                }
            }
            data.run(now);
        }
        // An ending that asked for the death tallies it when it lands; any other killing is tallied now. The
        // simulation hears of it either way, at once: the same death twice does nothing there.
        if (asked) Undertakings.send(server, data, List.of(deed), w, Optional.empty());
        else Undertakings.did(server, w, data, killer, "slain:" + person, "slain", List.of(deed), List.of());
        ChronicleData.record(level, "story.slain", body.blockPosition(), Map.of("who", Characters.name(killer),
                "name", StoryText.name(server, Ref.of(id))), List.of(killer.getUUID()), true);
    }

    // ---- The tracker ---------------------------------------------------------------------------------------------

    /** Preview only the personal appearance on a court letter. An answer replaces it with the chosen road. */
    private static void invitations(ServerPlayer player, long today, List<QuestPins.Target> out) {
        MinecraftServer server = player.server;
        if (player.level().dimension() != Level.OVERWORLD) return;
        var diary = StoryData.get(server).sheet(Characters.id(player)).diary();
        for (var open : diary.open()) {
            Happening event = open.event();
            if (today > open.by() || (event.kind() != Happening.Kind.SUMMONS && event.kind() != Happening.Kind.COURT_DAY)) continue;
            event.replies().stream().filter(r -> r.does() == Reply.Does.GO || r.does() == Reply.Does.ATTEND)
                    .flatMap(r -> r.road().stream()).findFirst()
                    .flatMap(o -> RealmStory.world(server).flatMap(w -> destination(server, w, o)))
                    .ifPresent(p -> out.add(new QuestPins.Target(Level.OVERWORLD.location().toString(), p.x(), p.z(),
                            Component.translatable(Letter.of(event).title()).append(" · ").append(p.name()), QuestPins.Rank.LETTER)));
        }
    }

    static Optional<StoryPlaces.Place> destination(MinecraftServer server, StoryWorld w, Objective ob) {
        return StoryPlaces.of(server, w, ob.target()).or(() -> ob.at().flatMap(l -> StoryPlaces.of(server, w, l)));
    }

    /** A character's open objectives, as the quest tracker shows them. */
    private static List<Asks.Held> held(ServerPlayer player) {
        MinecraftServer server = player.server;
        Optional<StoryWorld> world = RealmStory.world(server);
        if (world.isEmpty()) return List.of();
        StoryWorld w = world.get();
        StoryData data = StoryData.get(server);
        long due = WorldCalendar.today(server) + 365;
        List<Asks.Held> out = new ArrayList<>();
        for (StoryRun run : data.runsOf(Characters.id(player))) {
            Optional<Questline> q = data.questline(run.questline());
            if (q.isEmpty()) continue;
            for (StoryRun.Open o : run.open(q.get())) {
                Objective ob = o.objective();
                Ask ask = new Ask(Ask.Kind.UNDERTAKING, Undertakings.key(run, o.at()), look(o.at()), null, "", 1, 0, due);
                var place = destination(server, w, ob);
                String where = place.map(StoryPlaces.Place::name).orElse("");
                boolean ready = ob.verb() == Verb.DELIVER && Undertakings.canPay(player, run, ob);
                Component action = StoryText.objective(server, w, ob);
                Asks.Held row = new Asks.Held(ask, action, Component.literal(where), icon(ob), ready);
                QuestPins.Rank rank = StoryEvents.is(q.get()) ? QuestPins.Rank.CALL : QuestPins.Rank.STORY;
                out.add(place.map(p -> row.at(Level.OVERWORLD.location().toString(), p.x(), p.z(),
                        where.isBlank() ? action : action.copy().append(" · ").append(where), rank)).orElse(row));
            }
        }
        return out;
    }

    private static ItemStack icon(Objective o) {
        return new ItemStack(switch (o.verb()) {
            case REACH, FIND -> Items.COMPASS;
            case READ -> Items.BOOK;
            case TALK -> Items.WRITABLE_BOOK;
            case DELIVER, ESCORT -> Items.PAPER;
            case DEFEND -> Items.BELL;
            case SLAY -> Items.SKELETON_SKULL;
            case RECOVER, TAKE -> Items.CHEST;
        });
    }
}
