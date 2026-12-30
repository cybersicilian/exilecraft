package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkOffers;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.talk.FavourBook.Job;
import com.cybersicilian.exile_legends.talk.FavourBook.Promise;
import com.cybersicilian.exile_legends.talk.FavourBook.Step;
import com.cybersicilian.exile_legends.talk.TalkActions.Ctx;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** One everyday entry. Only visible one-use replies can accept, abandon, testify or settle. */
final class FavourTalk {
    enum Action {
        MENU, BACK, BOARD, DETAILS, ACCEPT, STATUS, TESTIFY, PAY, DONATE, LEAVE, CANCEL,
        ROOTS, MORE, GUEST, PLACE, WEATHER, MEMORY, STANDING, CHAT
    }

    private record Ticket(UUID town, Action action, Job job, int page, Promise expected, UUID seat, long pay, SmallTalk.Beat beat) {}
    private static final TalkOffers<Ticket> OFFERS = new TalkOffers<>("favours", 1200);
    private static final Map<ServerPlayer, List<Talk.Option>> NEXT = new WeakHashMap<>();

    static final TownTopics.Provider PROVIDER = new TownTopics.Provider() {
        @Override
        public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
            return current(player, e).map(f -> {
                Promise a = f.book.active();
                boolean relevant = a != null && (a.canSpeak(f.town, f.person) || a.giver().equals(f.person));
                f.add(relevant ? Action.STATUS : Action.MENU, text(!relevant ? "open" :
                        a.next() == Step.RETURN ? "report" : a.canSpeak(f.town, f.person) ? "ask" : "status"));
                return List.copyOf(f.buttons);
            }).orElse(List.of());
        }

        @Override public boolean handles(String id) { return OFFERS.handles(id); }

        @Override
        public Optional<Component> answer(ServerPlayer p, TownspersonEntity e, String id) {
            NEXT.remove(p);
            var ticket = OFFERS.take(p, e, id);
            return current(p, e).map(f -> {
                Component line = ticket.filter(t -> t.town.equals(f.town)).map(f::answer).orElseGet(() -> text("changed"));
                if (!f.buttons.isEmpty()) NEXT.put(p, List.copyOf(f.buttons));
                return line;
            });
        }

        @Override
        public Optional<List<Talk.Option>> follow(ServerPlayer p, TownspersonEntity e, String id) {
            return Optional.ofNullable(NEXT.remove(p));
        }
    };

    /** Keep the ordinary check-in (including conflict and memories) before inviting a longer chat. */
    static Optional<List<Talk.Option>> afterChat(ServerPlayer player, TownspersonEntity e) {
        return current(player, e).map(f -> {
            SmallTalk.start(f);
            SmallTalk.supper(f);
            SmallTalk.visit(f);
            f.add(Action.MENU, text("menu"));
            f.add(Action.BACK, text("back"));
            return List.copyOf(f.buttons);
        });
    }

    private static Optional<FavourTalk> current(ServerPlayer p, TownspersonEntity e) {
        if (e.isSleeping() || p.isSpectator()) return Optional.empty();
        return TalkActions.ctx(p, e).filter(c -> !c.person().isChild(c.town().day)
                && !c.folk().refuses(Characters.id(p), c.day()))
                .map(c -> new FavourTalk(c, e));
    }

    final Ctx ctx;
    final ServerPlayer player;
    final TownspersonEntity speaker;
    final UUID who, town, person;
    final FavourBook book;
    private final FavourData data;
    private final SettlementData towns;
    private final List<Talk.Option> buttons = new ArrayList<>();

    private FavourTalk(Ctx ctx, TownspersonEntity speaker) {
        this.ctx = ctx;
        this.speaker = speaker;
        player = ctx.player();
        who = Characters.id(player);
        town = ctx.town().id;
        person = ctx.person().id;
        data = FavourData.get(player.server);
        book = data.book(who);
        towns = SettlementData.get(player.server);
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("exile_legends.favours." + key, args);
    }

    static Component name(Town home) {
        String s = home.settlement.name;
        return s == null || s.isBlank() ? text("unnamed") : Component.literal(s);
    }

    private void add(Action action, Job job, int page, UUID seat, long pay, Component label) {
        Ticket t = new Ticket(town, action, job, page, book.active(), seat, pay, null);
        buttons.add(OFFERS.issue(player, speaker, t, label, List.of()));
    }

    void add(Action action, Component label) { add(action, null, 0, null, 0, label); }

    void chat(SmallTalk.Beat beat, Component label) {
        Ticket ticket = new Ticket(town, Action.CHAT, null, 0, book.active(), null, 0, beat);
        buttons.add(OFFERS.issue(player, speaker, ticket, label, List.of()));
    }

    boolean friendly() { return ctx.person().relationship(who) >= Relationship.Level.FRIENDLY.from; }

    private boolean here() {
        Town home = ctx.found().town();
        return home.contains(player.serverLevel(), player.blockPosition())
                && home.contains(player.serverLevel(), speaker.blockPosition());
    }

    /** Do not infer allegiance from a road or mere proximity. Realm membership takes priority over generated hubs. */
    private Optional<Town> parent() {
        var realms = TownLinks.realms.realms(towns);
        var seat = FavourBook.seat(realms, town);
        if (seat.isEmpty() && realms.stream().noneMatch(g -> g.capital().equals(town)))
            seat = FavourBook.seat(TownLinks.hubs.realms(towns), town);
        return seat.flatMap(towns::town).filter(t -> t.dimension.equals(ctx.found().town().dimension));
    }

    private UUID parentId() { return parent().map(t -> t.settlement.id).orElse(null); }

    private Component answer(Ticket t) {
        return switch (t.action) {
            case CHAT -> SmallTalk.answer(this, t.beat);
            case BACK -> text("bye");
            case MENU -> menu();
            case BOARD -> board(t.page);
            case DETAILS, ACCEPT -> offer(t);
            case STATUS -> status();
            case TESTIFY -> testify(t.expected);
            case PAY, DONATE -> settle(t);
            case LEAVE -> {
                if (book.active() == null) yield text("changed");
                add(Action.CANCEL, text("cancel"));
                add(Action.STATUS, text("keep"));
                yield text("confirm", text(book.active().job().key() + ".title"));
            }
            case CANCEL -> {
                if (!book.cancel(t.expected)) yield text("changed");
                data.setDirty();
                yield menuButtons(text("released"));
            }
            case MEMORY -> {
                List<Job> jobs = java.util.Arrays.stream(Job.values()).filter(j -> {
                    var done = book.finished(town, j);
                    return done != null && done.giver().equals(person);
                }).toList();
                if (jobs.isEmpty()) yield text("changed");
                int at = t.page % jobs.size();
                Job job = jobs.get(at);
                if (jobs.size() > 1) add(Action.MEMORY, null, at + 1, null, 0, text("recall"));
                add(Action.MENU, text("menu"));
                yield text(job.key() + ".memory").append(" ")
                        .append(text(book.finished(town, job).donated() ? "gift" : "wage"));
            }
            case STANDING -> {
                add(Action.MENU, text("menu"));
                var seat = parent();
                MutableComponent line = text("standing", name(ctx.found().town()), book.renown(town),
                        ctx.person().relationship(who), Math.round(ctx.town().standing(who)));
                yield line.append(" ").append(seat.map(s -> text("parent", name(s), book.renown(s.settlement.id)))
                        .orElseGet(() -> text("independent")));
            }
            default -> FavourLore.answer(this, t.action);
        };
    }

    private Component menu() {
        String key = book.helped(town, person) ? "again" : friendly() ? "friend" :
                book.renown(town) >= 2 ? "known" : "welcome";
        return menuButtons(text(key, name(ctx.found().town()), book.renown(town)));
    }

    private Component menuButtons(Component line) {
        if (book.active() != null) add(Action.STATUS, text("status"));
        else if (here()) add(Action.BOARD, text("jobs"));
        SmallTalk.start(this);
        FavourLore.options(this);
        add(Action.STANDING, text("standing.ask"));
        add(Action.BACK, text("back"));
        return line;
    }

    private boolean eligible(Job job, UUID seat) {
        var kind = Characters.species(player);
        boolean scarce = job == Job.SEED && SeasonStores.foodDays(ctx.town(), DailyTick.goods) < SeasonStores.BARE;
        if (!job.fits(ctx.person().profession, scarce, ctx.town().population() < 5, ctx.person().species,
                kind == null ? "" : kind.id())) return false;
        return book.available(town, person, job, friendly(), ctx.town().people.stream()
                .anyMatch(p -> !p.id.equals(person) && !p.isChild(ctx.town().day)), seat != null);
    }

    private Component board(int page) {
        if (!here() || book.active() != null) return text("changed");
        UUID seat = parentId();
        List<Job> jobs = java.util.Arrays.stream(Job.values()).filter(j -> eligible(j, seat)).toList();
        int start = page * 4 < jobs.size() ? page * 4 : 0;
        for (Job j : jobs.subList(start, Math.min(start + 4, jobs.size())))
            add(Action.DETAILS, j, start / 4, seat, 0, text(j.key() + ".title"));
        if (jobs.size() > 4) add(Action.BOARD, null, start + 4 >= jobs.size() ? 0 : page + 1, null, 0, text("next"));
        add(Action.MENU, text("menu"));
        return text(jobs.isEmpty() ? "empty" : "board", book.renown(town));
    }

    private Component credit(UUID seat) {
        return seat == null ? text("local") : text("also", name(towns.town(seat).orElseThrow()));
    }

    private Component offer(Ticket t) {
        if (!here() || !eligible(t.job, t.seat) || !java.util.Objects.equals(parentId(), t.seat)) return text("changed");
        Promise a = new Promise(town, person, speaker.getName().getString(), t.job, t.job.road() ? t.seat : null, 0);
        if (t.action == Action.ACCEPT) {
            if (!book.start(a)) return text("changed");
            data.setDirty();
            return status();
        }
        add(Action.ACCEPT, t.job, 0, t.seat, 0, text("accept"));
        add(Action.BOARD, null, t.page, null, 0, text("jobs"));
        return text(t.job.key() + ".offer").append(" ").append(text("terms", Purse.format(t.job.copper), credit(t.seat)));
    }

    private long pay(Promise a) {
        long free = Errands.get(player.server).unpledged(town, person, WorldCalendar.today(player.server), ctx.person().purse);
        return Math.min(a.job().copper, Math.min(free, Long.MAX_VALUE - Purse.balance(player)));
    }

    private Component status() {
        Promise a = book.active();
        if (a == null) return menu();
        boolean withSpeaker = here() && a.canSpeak(town, person);
        if (withSpeaker && a.next() == Step.RETURN) {
            UUID seat = parentId();
            if (a.seat() != null && !a.seat().equals(seat)) return changedRoad();
            long coins = pay(a);
            if (coins > 0) add(Action.PAY, a.job(), 0, seat, coins, text("pay", Purse.format(coins)));
            add(Action.DONATE, a.job(), 0, seat, 0, text("donate"));
            add(Action.MENU, text("menu"));
            return text(a.job().key() + ".end").append(" ").append(credit(seat));
        }
        if (withSpeaker) {
            if (a.next() == Step.SEAT && towns.town(a.town()).isEmpty()) return changedRoad();
            add(Action.TESTIFY, text(a.job().key() + ".ask." + FavourTrail.step(a)));
        }
        add(Action.LEAVE, text("leave"));
        add(Action.MENU, text("menu"));
        return text("doing", text(a.job().key() + ".title"), FavourTrail.objective(player, a));
    }

    private Component changedRoad() {
        add(Action.LEAVE, text("leave"));
        add(Action.MENU, text("menu"));
        return text("lost");
    }

    private Component testify(Promise a) {
        if (!here() || a == null || !a.equals(book.active()) || !a.canSpeak(town, person)
                || !FavourTrail.advance(player, a.next())) return text("changed");
        add(Action.STATUS, text("status"));
        add(Action.MENU, text("menu"));
        if (a.job() == Job.TABLE) return FavourLore.advice(this);
        if (a.job() == Job.CHALK) return FavourLore.custom(this);
        return text(a.job().key() + "." + FavourTrail.step(a));
    }

    private Component settle(Ticket t) {
        Promise a = book.active();
        boolean donated = t.action == Action.DONATE;
        if (!here() || a == null || !a.equals(t.expected) || !java.util.Objects.equals(t.seat, parentId())
                || !donated && t.pay != pay(a) || !book.finish(a, town, person, t.seat, donated)) return text("changed");
        data.setDirty();
        towns.setDirty();
        ctx.person().purse -= t.pay;
        Purse.add(player, t.pay);
        ctx.person().feel(who, Relationship.Event.WORK_ORDER_DONE);
        int points = book.finished(town, a.job()).local();
        spread(ctx.found().town(), points);
        if (t.seat != null) towns.town(t.seat).ifPresent(s -> spread(s, 1));
        return menuButtons(text("thanks", Purse.format(t.pay), ctx.person().relationship(who), points,
                name(ctx.found().town()), book.renown(town), credit(t.seat)));
    }

    private void spread(Town home, int points) {
        for (var listener : home.settlement.people) {
            if (!listener.id.equals(person))
                listener.relationships.put(who, Regard.move(listener.relationship(who), points, 0, 0));
        }
    }
}
