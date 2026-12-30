package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.economy.ShortWord;
import com.cybersicilian.exile_commons.law.talk.LawTalk;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_commons.town.Affinities;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Talking to a townsperson, as Terraria's NPCs talk (Ian, 2026-11-29): right-click opens a box with their line and
 * buttons. Shop is there for everyone who keeps one ({@link TownShop#keeps}), sold out or not, and opens their trade
 * window; a specialist's verb is its own button (Heal, Quest, Help); Happiness says how they feel about their
 * neighbours and the land, and what that does to their prices if they keep a shop. Close ends it. A topic provider may
 * hold the box ({@link TownTopics.Provider#holds}): a witness opens on what they saw, with only its buttons. Someone may
 * greet you for your kind or calling first, and offer replies only it can make ({@link TaggedTalk}).
 */
final class TownTalk {
    static final String SHOP = "shop", HAPPINESS = "happiness", COMMISSIONS = "commissions";
    static final int GREETINGS = 4;

    private TownTalk() {
    }

    /** Opens the box with a greeting: what holds it (a witness's accusation), else the specialist's own line, else a townsperson's. */
    static void greet(ServerPlayer player, TownspersonEntity e) {
        if (e.heldFrom(player)) return;
        Optional<TownTopics.Held> held = TownTopics.held(player, e);
        if (held.isPresent()) {
            say(player, e, held.get().line());
            return;
        }
        var rumour=e.talkTown(player.serverLevel()).flatMap(t->com.cybersicilian.exile_commons.law.CrimePerks.rumour(
                player.serverLevel(),t.settlement.id,com.cybersicilian.exile_core.character.Characters.id(player)));
        if (rumour.isPresent() && !e.isGuard()) {
            say(player,e,Component.translatableWithFallback("exile_commons.law.fear_name",
                    "%s? People here know that name. Nobody’s saying a word.",rumour.get()));
            return;
        }
        if (!e.isGuard()) {
            var tale=e.talkTown(player.serverLevel()).flatMap(t->com.cybersicilian.exile_commons.law.LawPerks.tale(
                    player.serverLevel(),t.settlement.id,com.cybersicilian.exile_core.character.Characters.id(player)));
            if (tale.isPresent()) {
                say(player,e,tale.get());
                return;
            }
        }
        Optional<Component> scripted = TownChatter.scriptGreeting(player.serverLevel(), e, player);
        if (scripted.isPresent()) {
            say(player, e, scripted.get());
            return;
        }
        Optional<Component> kind = TaggedTalk.greeting(player, e);   // their word for your kind (dialogue tags)
        if (kind.isPresent()) {
            say(player, e, kind.get());
            return;
        }
        Optional<Component> lack = shortOf(player, e);   // what the town is short of, once a day (#2124)
        if (lack.isPresent()) {
            say(player, e, lack.get());
            return;
        }
        ResidentDefinition def = e.residentId().map(ResidentDefinitions::get).orElse(null);
        List<String> lines = def == null ? List.of() : def.dialogue().greet();
        if (lines.isEmpty()) {
            say(player, e, TownChatter.greeting(player.serverLevel(), e, player));   // where you stand with them (2026-12-11)
            return;
        }
        say(player, e, Component.translatable(lines.get(e.getRandom().nextInt(lines.size()))));
    }

    /** Who has told whom what the town lacks today, as "person/player"; cleared when the day turns. */
    private static final Set<String> TOLD_SHORT = new HashSet<>();
    private static long toldDay = Long.MIN_VALUE;

    /**
     * Their town's worst shortage among the goods they use, said once a day to each player (#2124): "No fuel in town
     * for 2 days." Empty when nothing they use went short, or they said it already today.
     */
    private static Optional<Component> shortOf(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return Optional.empty();
        Optional<ShortWord.Line> line = TownWants.shortWord(town.get().settlement, person.get(), DailyTick.goods);
        if (line.isEmpty()) return Optional.empty();
        long today = WorldCalendar.today(player.server);
        if (today != toldDay) {
            TOLD_SHORT.clear();
            toldDay = today;
        }
        if (!TOLD_SHORT.add(e.getUUID() + "/" + player.getUUID())) return Optional.empty();
        String good = line.get().good();
        Component name = Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
        return Optional.of(Component.translatable(line.get().key(), name, line.get().days()));
    }

    /** Shows {@code line} in the box, with the buttons that fit now: only the holder's while one holds it. */
    static void say(ServerPlayer player, TownspersonEntity e, Component line) {
        List<Talk.Option> options = TownTopics.held(player, e).map(h -> h.provider().options(player, e))
                .orElseGet(() -> everyday(player, e));
        say(player, e, line, options);
    }

    /** Shows {@code line} with just these buttons (and Close), as an errand's offer does. */
    static void say(ServerPlayer player, TownspersonEntity e, Component line, List<Talk.Option> options) {
        e.listenTo(player);
        Talk.open(player, e, line, options);
    }

    /** Shop, their verb, Commissions, their errand, Rent and Happiness where they fit, then every topic. */
    private static List<Talk.Option> everyday(ServerPlayer player, TownspersonEntity e) {
        List<Talk.Option> options = new ArrayList<>();
        if (TownShop.keeps(player.serverLevel(), e.getUUID())) {
            options.add(new Talk.Option(SHOP, Component.translatable("exile_commons.talk.shop"),
                    List.of(Purse.coin(Purse.Kind.TOPAZ, 1))));
        }
        verb(player, e).ifPresent(v -> options.add(v.verb().button(v.context())));
        if (e.residentId().filter(id -> !Commissions.by(id).isEmpty()).isPresent()) {
            options.add(new Talk.Option(COMMISSIONS, Component.translatable("exile_commons.talk.commissions")));
        }
        TownErrands.option(player, e).ifPresent(option -> {
            if (ResidentAccounts.priority(player, e)) options.add(0, option);
            else options.add(option);
        });   // everyday errands (#2279, #2514)
        TownTongues.option(player, e).ifPresent(options::add);   // bilingual interpreter for the town's tongue (#2277)
        Lettings.option(player, e).ifPresent(options::add);
        RoomOffers.option(player, e).ifPresent(options::add);   // a free bedroom you stand in (docs/houses.md § Whose room)
        Relocations.option(player, e).ifPresent(options::add);   // a specialist, to another town (2026-12-18)
        if (e.talkPerson(player.serverLevel()).isPresent()) {
            options.add(new Talk.Option(HAPPINESS, Component.translatable("exile_commons.talk.happiness")));
        }
        options.addAll(TownTopics.options(player, e));
        return options;
    }

    static void choose(ServerPlayer player, TownspersonEntity e, String option) {
        if (e.heldFrom(player)) return;
        if (option.equals(Talk.CLOSE)) {
            e.listenTo(null);
            return;
        }
        ServerLevel level = player.serverLevel();
        if (e.refusesTalk(level, player)) {
            e.listenTo(null);
            return;
        }
        Optional<TownTopics.Held> held = TownTopics.held(player, e);
        if (held.isEmpty()) {
            Optional<Component> gesture = LawTalk.gesture(player, e, option);
            if (gesture.isPresent()) {
                e.listenTo(player);
                Talk.open(player, e, gesture.get(), everyday(player, e), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN);
                return;
            }
        }
        if (held.isPresent() && !held.get().provider().handles(option)) {
            say(player, e, held.get().line());   // a button from before the box was held
            return;
        }
        if (!option.equals(SHOP)) TownHaggle.spoke(player, e);   // talk before business (#2280)
        switch (option) {
            case SHOP -> {
                e.listenTo(null);
                TownShop.serve(player, e).ifPresent(line -> say(player, e, line));
            }
            case HAPPINESS -> e.talkPerson(level).ifPresent(p -> e.talkTown(level)
                    .ifPresent(t -> say(player, e, happiness(t, p, TownShop.keeps(level, e.getUUID())))));
            case Verbs.BUTTON -> verb(player, e).ifPresent(v -> {
                Component reply = v.verb().press(v.context());
                SettlementData.get(level.getServer()).setDirty();
                if (reply == null) e.listenTo(null);
                else say(player, e, reply);
            });
            case Lettings.RENT -> say(player, e, Lettings.rent(player, e));
            case RoomOffers.OFFER -> say(player, e, RoomOffers.press(player, e));
            case Relocations.MOVE -> Relocations.press(player, e);
            case TownErrands.ERRAND -> TownErrands.press(player, e);
            case TownErrands.TAKE -> TownErrands.take(player, e);
            case TownTongues.INTERPRET -> say(player, e, TownTongues.hire(player, e));
            case COMMISSIONS -> e.residentId().ifPresent(id -> e.talkTown(level).ifPresent(t ->
                    Commissions.read(player, t, id).ifPresentOrElse(line -> say(player, e, line), () -> e.listenTo(null))));
            default -> TownTopics.choose(player, e, option);
        }
    }

    static Optional<Verbs.Bound> verb(ServerPlayer player, TownspersonEntity e) {
        ResidentDefinition def = e.residentId().map(ResidentDefinitions::get).orElse(null);
        if (def == null) return Optional.empty();
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return Optional.empty();
        return Verbs.of(player, town.get(), person.get(), e, def);
    }

    /** Their mood in a word, what it does to their prices if they keep a shop, then the neighbour they like and the one they don't, then the land. */
    static Component happiness(SettlementData.Town town, Townsperson p, boolean shop) {
        Mood.Band band = Mood.band(p.needs.mood());
        String mood = band.name().toLowerCase(Locale.ROOT);
        MutableComponent line = Component.translatable("exile_commons.happiness." + mood);
        if (shop && band != Mood.Band.CONTENT) line.append(" ").append(Component.translatable("exile_commons.happiness.prices." + mood));
        Affinities.Feelings f = Affinities.feelings(town.settlement, p);
        if (!f.likedNear().isEmpty()) line.append(" ").append(Component.translatable("exile_commons.happiness.likes_near", name(f.likedNear().get(0))));
        if (!f.dislikedNear().isEmpty()) line.append(" ").append(Component.translatable("exile_commons.happiness.dislikes_near", name(f.dislikedNear().get(0))));
        line.append(" ").append(Component.translatable("exile_commons.happiness.room." + room(town, p)));
        if (f.likesLand()) line.append(" ").append(Component.translatable("exile_commons.happiness.likes_land"));
        if (f.dislikesLand()) line.append(" ").append(Component.translatable("exile_commons.happiness.dislikes_land"));
        return line;
    }

    /** Room values at which their own room is a poor one, and a fine one (the survey's {@code TownRooms.ownValue}). */
    static final double POOR_ROOM = 15, FINE_ROOM = 45;

    /** How they find their own room: none of their own, still in their parents', poor, plain or fine. */
    static String room(SettlementData.Town town, Townsperson p) {
        if (!p.housed) return "none";
        if (p.livesAtHome(town.settlement.day)) return "at_home";
        return p.homeValue < POOR_ROOM ? "poor" : p.homeValue >= FINE_ROOM ? "fine" : "plain";
    }

    /** A neighbour kind's name: a specialist's own name, else the trade's. */
    private static Component name(String key) {
        if (key.contains(":")) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            @Nullable ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
            if (def != null) return Component.translatable(def.name());
        }
        return Component.translatable("exile_commons.trade." + key);
    }
}
