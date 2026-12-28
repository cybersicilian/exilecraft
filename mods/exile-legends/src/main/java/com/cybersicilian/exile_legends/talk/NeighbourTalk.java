package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownTongues;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Dialogues;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkOffers;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.Progress;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.PersonalStories;
import com.cybersicilian.exile_legends.talk.TalkActions.Ctx;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Under Town, without another top-level button. Nothing in a ticket retains an entity, inventory or world. */
final class NeighbourTalk implements Dialogues.Host {
    private static final String KEY = "exile_legends.neighbours.";
    private static final TalkOffers<Ticket> OFFERS = new TalkOffers<>("neighbours", 1200);
    // TownTopics calls answer, then follow in the same server tick. A missing follow restores the everyday menu.
    private static final Map<ServerPlayer, List<Talk.Option>> NEXT = new WeakHashMap<>();

    sealed interface Choice permits Page, Script, LocalSpeech.Lesson, TownSteward.Stock,
            TownSteward.Shelf, TownSteward.Production, TownSteward.Building, TownSteward.Delivery {}
    enum Page implements Choice { BACK, TOWN, GROWTH, RECRUIT, WORK, STORES, BUILD, SPEECH }
    record Script(String book, String node) implements Choice {}
    record Ticket(UUID town, Choice choice) {}

    final Ctx ctx;
    final ServerPlayer player;
    final TownspersonEntity speaker;
    final SettlementData.Town home;
    final Settlement town;
    final String trade;
    final int act;
    private final UUID listener;
    private final PersonalStories stories;
    private boolean later;
    final List<Talk.Option> buttons = new ArrayList<>();

    NeighbourTalk(Ctx ctx, TownspersonEntity speaker) {
        this.ctx = ctx;
        this.speaker = speaker;
        player = ctx.player();
        listener = Characters.id(player);
        stories = ctx.folk().stories;
        home = ctx.found().town();
        town = home.settlement;
        String job = ctx.person().profession;
        trade = job != null && !job.startsWith("road_") && job.matches("[a-z0-9_]+")
                && Dialogues.exists(book(job)) ? job : "local";
        act = Acts.of(player);
    }

    static Component text(String id, Object... args) {
        return Component.translatable(KEY + id, args);
    }

    private static ResourceLocation book(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_legends", "neighbours/" + name);
    }

    private static Optional<NeighbourTalk> current(ServerPlayer p, TownspersonEntity e) {
        return TalkActions.ctx(p, e).filter(c -> !c.person().isChild(c.town().day)
                && !c.folk().refuses(Characters.id(p), c.day())
                && TalkRules.visible(TalkBook.options(), TalkActions.facts(c)).stream().anyMatch(o -> o.id().equals("town")))
                .map(c -> new NeighbourTalk(c, e));
    }

    static Optional<List<Talk.Option>> open(ServerPlayer p, TownspersonEntity e) {
        return current(p, e).map(n -> {
            n.menu();
            return List.copyOf(n.buttons);
        });
    }

    static boolean handles(String option) { return OFFERS.handles(option); }

    static Optional<Component> answer(ServerPlayer p, TownspersonEntity e, String option) {
        NEXT.remove(p);
        Optional<Ticket> ticket = OFFERS.take(p, e, option);
        Optional<NeighbourTalk> now = current(p, e);
        if (now.isEmpty()) return Optional.empty();
        NeighbourTalk n = now.get();
        if (ticket.isEmpty() || !n.town.id.equals(ticket.get().town())) return Optional.of(text("changed"));
        Component line = n.reply(ticket.get().choice());
        if (!n.buttons.isEmpty()) NEXT.put(p, List.copyOf(n.buttons));
        return Optional.of(line);
    }

    static Optional<List<Talk.Option>> follow(ServerPlayer p) {
        return Optional.ofNullable(NEXT.remove(p));
    }

    void add(Choice choice, Component label, List<ItemStack> icons) {
        buttons.add(OFFERS.issue(player, speaker, new Ticket(town.id, choice), label, icons));
    }

    void add(Choice choice, Component label) { add(choice, label, List.of()); }

    void back() { add(Page.TOWN, text("back.town")); }

    boolean here() {
        return home.contains(player.serverLevel(), player.blockPosition())
                && home.contains(player.serverLevel(), speaker.blockPosition());
    }

    private void menu() {
        add(new Script(trade, "start"), trade.equals("local") ? text("settling") :
                text("work.ask", Component.translatableWithFallback("exile_commons.trade." + trade, trade)));
        add(new Script(trade, "personal"), text(stories.hasNews(listener, trade, ctx.day())
                ? "personal.ready" : "personal.ask"));
        if (act <= 3) add(new Script("road_" + act, "start"), text("road." + act));
        add(Page.GROWTH, text("growth.ask", town.population()));
        if (here()) {
            add(Page.STORES, text("stores.ask"));
            add(Page.BUILD, text("build.ask"));
        }
        if (LocalSpeech.available()) TownTongues.speakerTongue(player.serverLevel(), home, ctx.person())
                .ifPresent(t -> add(Page.SPEECH, text("speech.ask", t.name())));
        add(Page.BACK, text("back.everyday"));
    }

    Component reply(Choice choice) {
        return switch (choice) {
            case Page page -> switch (page) {
                case BACK -> text("back.reply");
                case TOWN -> {
                    menu();
                    yield TalkActions.townReport(ctx);
                }
                case GROWTH -> TownSteward.growth(this);
                case RECRUIT -> TownSteward.recruit(this);
                case WORK -> TownSteward.work(this);
                case STORES -> TownSteward.stores(this);
                case BUILD -> TownSteward.build(this);
                case SPEECH -> LocalSpeech.begin(this);
            };
            case Script script -> script(script);
            case LocalSpeech.Lesson lesson -> LocalSpeech.reply(this, lesson);
            case TownSteward.Shelf shelf -> TownSteward.stores(this, shelf.offset());
            case TownSteward.Stock stock -> TownSteward.stock(this, stock);
            case TownSteward.Production line -> TownSteward.production(this, line);
            case TownSteward.Building feature -> TownSteward.building(this, feature);
            case TownSteward.Delivery delivery -> TownSteward.sell(this, delivery);
        };
    }

    private Component script(Script s) {
        boolean job = s.book().equals(trade);
        if (!job && !(act <= 3 && s.book().equals("road_" + act))) return changed();
        PersonalStories.Visit visit = null;
        if (job && PersonalStories.personal(s.node())) {
            visit = stories.visit(listener, trade, s.node(), ctx.day(), fact(player, "confides")).orElse(null);
            if (visit == null) return changed();
            later = visit.later();
        }
        var page = Dialogues.visit(player, book(s.book()), visit == null ? s.node() : visit.node(), this);
        if (page.isEmpty()) return changed();
        for (var o : page.get().offers()) {
            String to = o.choice().to();
            Component label = Component.translatable(o.choice().key());
            if (job && s.node().equals("personal")) {
                label = switch (stories.stage(listener, trade, to, ctx.day())) {
                    case NEW -> label;
                    case WAIT -> text("personal.later", label);
                    case READY -> text("personal.return", label);
                    case DONE -> text("personal.done", label);
                };
            }
            add(new Script(s.book(), to), label);
        }
        if (visit != null) {
            if (visit.commit()) {
                FolkData.get(ctx.server()).setDirty();
                if (visit.rapport()) {
                    ctx.person().feel(listener, Relationship.Event.RAPPORT);
                    SettlementData.get(ctx.server()).setDirty();
                }
            }
            add(new Script(trade, "personal"), text("personal.ask"));
        } else if (job) {
            add(Page.WORK, text("work.here"));
            if (TownShop.keeps(player.serverLevel(), speaker.getUUID())) {
                buttons.add(new Talk.Option("shop", Component.translatable("exile_commons.talk.shop")));
            }
        }
        back();
        Component line = Component.translatable(page.get().line().key());
        return visit != null && visit.waiting() ? text("personal.pause", line) : line;
    }

    Component changed() {
        back();
        return text("changed");
    }

    @Override
    public boolean fact(ServerPlayer p, String name) {
        if (name.equals("later")) return later;
        if (name.equals("confides")) return fact(p, "friendly") || stories.confides(listener, trade);
        if (name.equals("friendly")) return ctx.person().relationship(listener) >= Relationship.Level.FRIENDLY.from;
        if (!name.startsWith("earned:")) return false;
        ResourceLocation id = ResourceLocation.tryParse(name.substring("earned:".length()));
        return id != null && Progress.has(p, id);
    }
}
