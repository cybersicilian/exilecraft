package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.AskStars;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.ask.Places;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Townsfolk's everyday errands (#2279), radiant: each townsperson asks, at most one at a time, in one of the data's errand
 * forms ({@link Errands#templates}, Millénaire's quest steps adapted), its slot filled from what is true where they live:
 * a good their town ran short of ({@link TownWants#shortages}) to bring them (DELIVERY) or fetch from a nearby town that
 * has it to spare (ERRAND), or a pest that comes up where the town stands to clear (HUNT, {@link TownPests}). Each is
 * rated one to five stars from what it asks ({@code Stars}, data {@code exile_core:exile/stars.json}), and its stars
 * pick the reward ({@link ErrandRewards}): pay, regard, and from three stars a gift of the giver's own goods. A promised
 * errand that lapses costs regard. A form may name its months and goods ({@link Errand.Template#months}), so a town
 * asks what its own season needs (docs/seasons.md N6): seed grain in Thaw, salt in Leaffall, fuel in Salting, grain
 * fetched in Hunger. Shown through Exile Core's {@link Asks}, like every other ask, and on the town's notice board
 * ({@link ErrandBoard}).
 */
public final class TownErrands {
    /** How many of the worst shortages neighbours spread their asks over. */
    static final int SPREAD = 3;
    /** How far a nearby town may be for an ERRAND, in blocks from centre to centre. */
    static final double NEAR = 2048;
    /** How far from the town a CLEAR errand may send the player. */
    static final double PLACE_REACH = 1536;

    private TownErrands() {
    }

    static void init() {
        TownTopics.register(CarryTalk.INSTANCE);
        Diary.source((player, tasks, finished) -> {
            for (var promise : Errands.get(player.server).promises(Characters.id(player)).values()) {
                Ask a = promise.ask();
                var row = tasks.get(a);
                if (row == null) continue;
                // The HUD icon can be a spawn egg or an empty map. Write the actual target here.
                var progress = row.body().copy();
                if (a.kind() == Ask.Kind.DELIVERY || a.kind() == Ask.Kind.ERRAND)
                    progress.append("\n").append(Component.translatable("exile_core.ledger.diary.pack",
                            held(player, a.want()), a.remaining()));
                tasks.put(a, new Diary.Line(row.kind(), a.giver(), row.day(), subject(player, a), progress,
                        row.by(), row.extra()));
            }
        });
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return marked(player, giver);
            }

            @Override
            public boolean canHandIn(ServerPlayer player, Ask ask) {
                if (Errands.templates(player.server).stream().anyMatch(t -> t.to() == Errand.Binding.PERSON
                        && ask.id().startsWith(t.id() + ":"))) return false;
                return switch (ask.kind()) {
                    case DELIVERY, ERRAND -> TownErrands.held(player, ask.want()) >= ask.remaining();
                    case HUNT, CLEAR -> Errands.get(player.server).progress(Characters.id(player), ask.id()) >= ask.amount();
                    default -> false;
                };
            }

            @Override
            public boolean handIn(ServerPlayer player, Entity giver, Ask ask) {
                MARKED.clear();
                return errand(player, giver).filter(e -> e.to() == null && e.ask().equals(ask))
                        .flatMap(e -> ErrandRewards.handIn(player, (TownspersonEntity) giver, e)).isPresent();
            }

            @Override
            public void take(ServerPlayer player, Entity giver, Ask ask) {
                MARKED.clear();
                // Generic marks have no quote. The board and conversation bind the exact destination before issuing.
                errand(player, giver).filter(e -> e.to() == null && e.ask().equals(ask)).ifPresent(e -> {
                    Errands.get(player.server).promise(Characters.id(player), e, giver.getName().getString());
                });
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return TownErrands.held(player);
            }
        });
        TownPests.init();
    }

    /** The errands {@code player} promised that still stand, as the quest tracker shows them (#2683). */
    /** What each person asks of each player, as the marks over heads last read it. */
    private record Asked(UUID player, UUID giver) {
    }

    private record Kept(long until, Collection<Ask> asks) {
    }

    private static final java.util.Map<Asked, Kept> MARKED = new java.util.concurrent.ConcurrentHashMap<>();
    /** Ticks a read stands. The marks ask about everyone near each player once a second, and working an errand out
     * reads the town's shortages, pests and places, so a town of fifty paid for fifty of those a second a player. */
    private static final int MARK_TICKS = 100;

    /** {@link #errand} for the marks: kept {@link #MARK_TICKS}, and dropped when any errand is taken or handed in. */
    private static Collection<Ask> marked(ServerPlayer player, Entity giver) {
        long now = player.server.getTickCount();
        Asked key = new Asked(Characters.id(player), giver.getUUID());
        Kept kept = MARKED.get(key);
        if (kept != null && now < kept.until() && now + MARK_TICKS >= kept.until()) return kept.asks();
        Collection<Ask> asks = errand(player, giver).map(e -> List.<Ask>of(e.ask())).orElse(List.of());
        if (MARKED.size() >= 4096) MARKED.clear();
        MARKED.put(key, new Kept(now + MARK_TICKS + Math.floorMod(key.hashCode(), 20), asks));
        return asks;
    }

    static List<Asks.Held> held(ServerPlayer player) {
        long today = WorldCalendar.today(player.server);
        List<Asks.Held> out = new ArrayList<>();
        for (Errands.Promise p : Errands.get(player.server).promises(Characters.id(player)).values()) {
            Ask a = p.ask();
            if (a.want().isEmpty() || a.due() < today) continue;   // saved before the tracker, or lapsed and not yet charged
            boolean carry = p.to() != null;
            boolean ready = carry ? CarryTransfer.ready(player, p) : ready(player, a);
            UUID from = ready && !carry ? null : p.from();
            Component where = carry ? carryTo(player, p) : where(player, a.town(), from);
            Asks.Held row = new Asks.Held(a, Component.literal(p.name()), where, icon(a), ready);
            // A parcel names its recipient town in from. A fetch turns home once the goods are in hand.
            UUID at = carry || !ready ? from : a.town();
            if (at != null) {
                var town = SettlementData.get(player.server).town(at);
                if (town.isPresent()) {
                    var t = town.get();
                    Component label = carry ? where : row.giver().copy().append(" · ").append(where);
                    row = row.at(t.dimension, t.center.getX(), t.center.getZ(), label,
                            ready ? QuestPins.Rank.RETURN : QuestPins.Rank.TRAVEL);
                }
            }
            out.add(row);
        }
        return out;
    }

    /** Where an errand sends you: the town to fetch from (ERRAND), else the giver's own town; empty when unnamed. */
    private static Component where(ServerPlayer player, UUID town, UUID from) {
        UUID at = from != null ? from : town;
        if (at == null) return Component.empty();
        Optional<String> name = SettlementData.get(player.server).town(at).map(t -> t.settlement.name);
        if (name.isEmpty() || name.get() == null) return Component.empty();
        return from != null ? Component.translatableWithFallback("exile_commons.errand.fetch_from", "from %s", name.get())
                : Component.literal(name.get());
    }

    /** Where a carry goes, as the tracker says it: "to Aldo, Ferrin". */
    private static Component carryTo(ServerPlayer player, Errands.Promise p) {
        String town = SettlementData.get(player.server).town(p.from()).map(t -> t.settlement.name).orElse("");
        return Component.translatable("exile_commons.errand.carry_to", TownCarries.name(player.server, p.to(), p.from()),
                town == null ? "" : town);
    }

    /** Every share a good's last day can have met: {@link Errand.Template#lacking} picks each form's own. */
    static final double ANY_SHARE = 2.0;

    /** The errand {@code giver} asks of {@code player} now; lapsed promises are charged first. */
    static Optional<Errand> errand(ServerPlayer player, Entity giver) {
        ServerLevel level = player.serverLevel();
        if (!(giver instanceof TownspersonEntity e) || e.isSleeping() || e.refusesTalk(level, player)) return Optional.empty();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = town.flatMap(t -> t.settlement.person(e.getUUID()));
        return person.isEmpty() ? Optional.empty() : errand(player, town.get(), person.get());
    }

    /** The month where a town stands: its own season's (docs/sky.md), else the calendar's. */
    static String month(net.minecraft.server.MinecraftServer server, Settlement s) {
        var r = WorldCalendar.reckoning();
        return s.season != null ? r.months().get(s.season.month()).id() : r.month(WorldCalendar.today(server)).id();
    }

    /** The errand townsperson {@code p} of {@code home} asks of {@code player} now, whether or not they stand loaded. */
    static Optional<Errand> errand(ServerPlayer player, SettlementData.Town home, Townsperson p) {
        ServerLevel level = player.serverLevel();
        UUID who = Characters.id(player);
        long today = WorldCalendar.today(player.server);
        Errands book = Errands.get(player.server);
        lapse(level, book, who, today);
        List<Errand.Template> forms = Errands.templates(player.server);
        if (forms.isEmpty()) return Optional.empty();
        Settlement s = home.settlement;
        String month = month(player.server, s);
        int act = Acts.of(player);
        List<Errand.Shortage> lacking = TownWants.shortages(s, DailyTick.goods, ANY_SHARE).stream()
                .filter(sh -> canAsk(s, sh.good(), act)).toList();
        Set<String> tags = book.tags(who);
        int regard = p.relationship(who);
        Stars.Table stars = AskStars.table(player.server);
        List<String> pests = null;
        List<Errand.Place> places = null;
        Optional<Errand> hoped = hoped(book, who, forms, s, p, month, today, tags, regard, stars, act);
        if (hoped.isPresent()) return hoped;
        int start = Math.floorMod(p.id.hashCode(), forms.size());
        for (int i = 0; i < forms.size(); i++) {
            Errand.Template t = forms.get((start + i) % forms.size());
            if (!t.inMonth(month)) continue;
            long posted = Errand.posted(today, t.days());
            Optional<Errand> out;
            if (t.kind() == Ask.Kind.HUNT) {
                if (pests == null) pests = TownPests.of(level, home);
                Optional<String> pest = Errand.pick(pests, p.id, posted, SPREAD);
                if (pest.isEmpty()) continue;
                out = Errand.compileHunt(t, pest.get(), p.id, s.id, p.purse, today, tags, regard, stars);
            } else if (t.to() == Errand.Binding.PERSON) {
                out = TownCarries.compile(level, home, p, t, today, tags, regard, stars);
            } else if (t.kind() == Ask.Kind.CLEAR) {
                if (places == null) places = Places.near(player.server, home.dimension, home.center, PLACE_REACH);
                Optional<Errand.Place> place = Errand.pick(places, p.id, posted, SPREAD);
                if (place.isEmpty()) continue;
                out = Errand.compilePlace(t, place.get(), p.id, s.id, Places.distance(place.get(), home.center),
                        p.purse, today, tags, regard, stars);
            } else {
                Optional<Errand.Shortage> sh = Errand.pick(t.lacking(lacking), p.id, posted, SPREAD);
                if (sh.isEmpty()) continue;
                Optional<SettlementData.Town> from = t.to() == Errand.Binding.NEARBY_TOWN
                        ? spare(level, home, sh.get().good()) : Optional.empty();
                if (t.to() == Errand.Binding.NEARBY_TOWN && from.isEmpty()) continue;
                double travel = from.map(f -> Math.sqrt(f.center.distSqr(home.center))).orElse(0.0);
                out = Errand.compile(t, sh.get(), p.id, s.id, from.map(f -> f.settlement.id).orElse(null), travel,
                        p.purse, today, tags, regard, stars);
            }
            if (out.isEmpty() || book.met(who, out.get().ask().id())) continue;
            Errand job = out.get();
            if (job.to() != null && book.promised(who, job.ask().id())) continue;
            if (job.to() == null && job.stars() >= Errand.LEAD_STARS) {
                job = job.withLead(Places.lead(player.server, s.id, home.dimension, home.center).orElse(null));
            }
            int done = book.progress(who, job.ask().id());   // a hunt's heads or a clear so far
            return Optional.of(done == 0 ? job : job.withDone(done));
        }
        return Optional.empty();
    }

    // A delivery is stored as its canonical good. It must be live, in reach and open in the recipient's town.
    private static boolean canAsk(Settlement s, String good, int act) {
        return DailyTick.goods.get(good).filter(c -> c.canSupply(s.tier, act)).isPresent()
                && TownShop.goods(good).filter(i -> StockActs.open(i, act)).isPresent();
    }

    /**
     * The errand a person's own hope makes (#1899, {@link TownHopes}): while the stores hold none of the good they
     * hope for, a delivery of it to them, by the first delivery form open to this player this month.
     */
    private static Optional<Errand> hoped(Errands book, UUID who, List<Errand.Template> forms, Settlement s, Townsperson p,
                                          String month, long today, Set<String> tags, int regard, Stars.Table stars, int act) {
        Optional<String> good = TownHopes.good.apply(s, p).filter(id -> canAsk(s, id, act));
        if (good.isEmpty() || s.market.stock(good.get()) >= 1) return Optional.empty();
        Optional<Commodity> c = DailyTick.goods.get(good.get());
        if (c.isEmpty()) return Optional.empty();
        long price = s.market.price(c.get(), s.target(c.get()));
        if (price <= 0) return Optional.empty();
        Errand.Shortage wanted = new Errand.Shortage(good.get(), 0, 1, price);
        for (Errand.Template t : forms) {
            if (t.kind() != Ask.Kind.DELIVERY || t.to() != Errand.Binding.GIVER || !t.inMonth(month)
                    || !(t.goods().isEmpty() || t.goods().contains(good.get()))) continue;
            Optional<Errand> out = Errand.compile(t, wanted, p.id, s.id, null, 0, p.purse, today, tags, regard, stars);
            if (out.isPresent() && !book.met(who, out.get().ask().id())) return out;
        }
        return Optional.empty();
    }

    /** The nearest other town in reach that holds more of a good than it needs. */
    static Optional<SettlementData.Town> spare(ServerLevel level, SettlementData.Town home, String good) {
        Optional<Commodity> c = DailyTick.goods.get(good);
        if (c.isEmpty()) return Optional.empty();
        SettlementData.Town best = null;
        double reach = NEAR * com.cybersicilian.exile_commons.town.RoomVerbs.errandReach(home.settlement);   // a post house's letters (#3198)
        double bestDist = reach * reach;
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (t == home || !t.dimension.equals(home.dimension)) continue;
            double d = t.center.distSqr(home.center);
            if (d <= bestDist && t.settlement.market.stock(good) > t.settlement.target(c.get())) {
                best = t;
                bestDist = d;
            }
        }
        return Optional.ofNullable(best);
    }

    // --- talk (#2514) ---

    /** TAKE remains a route for old clients only. A live offer always gets its own button id. */
    static final String ERRAND = "errand", TAKE = "errand_take";

    static void received() {
        MARKED.clear();
    }

    /**
     * The errand's talk button: Errand, or Hand in when the player can meet it now, with its stars; the thing wanted and
     * the pay as icons.
     */
    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        var shipments = TownCarries.to(player, e.getUUID());
        if (!shipments.isEmpty()) return Optional.of(CarryTalk.button(player, e, shipments));
        return errand(player, e).map(x -> new Talk.Option(ERRAND, Component.translatable(x.to() == null && ready(player, x.ask())
                        ? "exile_commons.talk.errand_hand_in" : "exile_commons.talk.errand")
                .append(" ").append(stars(x.stars())), icons(x)));
    }

    /** What a giver adds to their thanks for an errand done. */
    @FunctionalInterface
    public interface Word {
        Optional<Component> after(ServerPlayer player, TownspersonEntity giver);
    }

    private static volatile Word word = (player, giver) -> Optional.empty();

    /**
     * Sets what a thankful giver has to tell (#1660's errand hook, #3456: Legends gives word of an undertaking the
     * town has heard of). One teller; the last set stands.
     */
    public static void word(Word teller) {
        word = teller;
    }

    /** Errand pressed: hand it in when the player can meet it, else say what is wanted and offer to take it on. */
    static void press(ServerPlayer player, TownspersonEntity e) {
        // A generic button from an older screen may refresh the offers. It cannot deliver any cargo.
        if (!TownCarries.to(player, e.getUUID()).isEmpty()) {
            TownTalk.say(player, e, CarryTransfer.Result.CLOSED.words());
            return;
        }
        Optional<Errand> found = errand(player, e);
        if (found.isEmpty()) {
            TownTalk.say(player, e, Component.translatable("exile_commons.errand.none"));
            return;
        }
        Errand x = found.get();
        if (x.to() == null && ready(player, x.ask())) {
            Optional<ErrandRewards.Paid> paid = ErrandRewards.handIn(player, e, x);
            MutableComponent said = paid.<MutableComponent>map(TownErrands::thanks)
                    .orElse(Component.translatable("exile_commons.errand.no_room"));
            if (paid.isPresent() && x.lead() != null) {
                Places.say(player.server, x.lead()).ifPresent(l -> said.append(" ").append(l));
                Places.pointed(player, x.lead());
            }
            if (paid.isPresent()) word.after(player, e).ifPresent(l -> said.append(" ").append(l));
            TownTalk.say(player, e, said);
            return;
        }
        boolean promised = Errands.get(player.server).promised(Characters.id(player), x.ask().id());
        MutableComponent line = stars(x.stars()).append(" ").append(describe(player, x));
        if (x.to() == null && x.gift() > 0) line.append(" ").append(Component.translatable("exile_commons.errand.gift_offered"));
        if (x.lead() != null) line.append(" ").append(Component.translatable("exile_commons.errand.lead_offered"));
        if (promised) line.append(" ").append(Component.translatable("exile_commons.errand.promised"));
        TownTalk.say(player, e, line, promised ? List.of() : List.of(CarryTalk.takeButton(player, e, x, icons(x))));
    }

    /** An old unquoted Take must never accept what has since replaced it. */
    static void take(ServerPlayer player, TownspersonEntity e) {
        TownTalk.say(player, e, CarryTransfer.Result.CLOSED.words());
    }

    /** Recheck the whole shown offer. The same giver and seasonal id can describe different goods or terms. */
    static Component acceptOffer(ServerPlayer player, TownspersonEntity giver, Errand offered) {
        MARKED.clear();
        Errand current = errand(player, giver).orElse(null);
        Errands book = Errands.get(player.server);
        UUID me = Characters.id(player);
        Ask ask = offered.ask();
        if (!offered.equals(current) || !ask.stands(WorldCalendar.today(player.server))
                || book.met(me, ask.id()) || book.promised(me, ask.id())) return CarryTransfer.Result.CLOSED.words();
        if (offered.to() != null) {
            return CarryTransfer.accept(player, giver.talkTown(player.serverLevel()).orElse(null),
                    offered, giver.getName().getString()).words();
        }
        // Promise just this ask. Other sources can offer separate work through the same speaker.
        if (ready(player, ask)) return CarryTransfer.Result.CLOSED.words();
        book.promise(me, offered, giver.getName().getString());
        return Component.translatable("exile_commons.errand.taken");
    }

    /** The giver's thanks, naming the gift when there was one. */
    private static MutableComponent thanks(ErrandRewards.Paid paid) {
        return paid.gift().isEmpty() ? Component.translatable("exile_commons.errand.thanks")
                : Component.translatable("exile_commons.errand.thanks_gift", paid.gift().getCount(),
                paid.gift().getHoverName());
    }

    /** Whether the player can meet an errand now: holds the goods, or has taken the hunt's heads. */
    static boolean ready(ServerPlayer player, Ask a) {
        return a.kind() == Ask.Kind.HUNT || a.kind() == Ask.Kind.CLEAR ? a.done() >= a.amount()
                : held(player, a.want()) >= a.remaining();
    }

    /** The stars as gilt glyphs ("★★★☆☆"), with the plain count for a hover or a reader. */
    static MutableComponent stars(int n) {
        return Component.literal(Stars.glyphs(n)).withStyle(net.minecraft.ChatFormatting.GOLD);
    }

    /**
     * What the errand asks, in its form's own words ({@code <ns>.errand.<form>}): %1$s how many, %2$s of what (a good, or
     * a pest for a hunt), %3$s within how many days, %4$s the nearby town to fetch it from (ERRAND forms; else empty).
     */
    static MutableComponent describe(ServerPlayer player, Errand x) {
        Ask a = x.ask();
        Component what = subject(player, a);
        if (a.kind() != Ask.Kind.CLEAR && TownTongues.needsGating(player, a.town())) {
            what = Component.literal(what.getString().toLowerCase(Locale.ROOT));
        }
        long days = Math.max(1, a.due() - WorldCalendar.today(player.server) + 1);
        Component town = x.from() == null ? Component.empty() : SettlementData.get(player.server).town(x.from())
                .filter(t -> t.settlement.name != null).<Component>map(t -> Component.literal(t.settlement.name)).orElse(Component.empty());
        Component to = x.to() == null || x.from() == null ? Component.empty() : TownCarries.name(player.server, x.to(), x.from());
        // Only a named, intelligible destination, never the pool of possible tasks.
        if (x.from() != null && !town.getString().isBlank() && !TownTongues.needsGating(player, a.town()))
            TownBook.mention(player, x.from());
        MutableComponent request = Component.translatable(formKey(a), a.remaining(), what, days, town, to);
        if (x.to() != null) request.append(" ").append(Component.translatableWithFallback(
                "exile_commons.errand.shipment.pay", "On delivery: %s garnet beads.", x.pay()));
        return request;
    }

    static Component subject(ServerPlayer player, Ask a) {
        return switch (a.kind()) {
            case HUNT -> TownPests.name(a.want());
            case CLEAR -> placeName(player, a);
            default -> TownShop.goods(a.want()).<Component>map(Item::getDescription).orElse(Component.literal(a.want()));
        };
    }

    /** A CLEAR errand's place as the giver names it, with which way it lies and how far ("Hrolf's camp, north, 900"). */
    private static Component placeName(ServerPlayer player, Ask a) {
        Optional<SettlementData.Town> home = a.town() == null ? Optional.empty() : SettlementData.get(player.server).town(a.town());
        if (home.isEmpty()) return Component.literal(a.want());
        return Places.near(player.server, home.get().dimension, home.get().center, PLACE_REACH * 2).stream()
                .filter(p -> p.id().equals(a.want())).findFirst()
                .<Component>map(p -> Component.translatable("exile_commons.errand.place_at", p.name(),
                        Component.translatable("exile_commons.direction." + bearing(home.get().center, p)),
                        Math.round(Places.distance(p, home.get().center) / 50.0) * 50))
                .orElse(Component.literal(a.want()));
    }

    /** One of eight compass points from {@code from} to the place (north is -z). */
    static String bearing(net.minecraft.core.BlockPos from, Errand.Place to) {
        double deg = Math.toDegrees(Math.atan2(to.x() - from.getX(), -(to.z() - from.getZ())));
        String[] points = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return points[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    /** A form's line key from its ask, whose id starts with the form's id ({@code ns:form:want:giver:day}). */
    static String formKey(Ask a) {
        String[] parts = a.id().split(":", 3);
        return parts.length < 3 ? "exile_commons.errand." + a.kind().name().toLowerCase(Locale.ROOT)
                : parts[0] + ".errand." + parts[1];
    }

    /** What an ask wants as an icon: the good (one stack at most), or a hunt's pest as its egg. */
    static ItemStack icon(Ask a) {
        if (a.kind() == Ask.Kind.HUNT) return TownPests.icon(a.want(), a.remaining());
        if (a.kind() == Ask.Kind.CLEAR) return new ItemStack(net.minecraft.world.item.Items.FILLED_MAP);
        return TownShop.goods(a.want())
                .map(i -> new ItemStack(i, Math.max(1, Math.min(a.remaining(), i.getDefaultMaxStackSize()))))
                .orElse(ItemStack.EMPTY);
    }

    /** The thing wanted and the pay in coins, at most four icons (Talk's limit). */
    private static List<ItemStack> icons(Errand x) {
        List<ItemStack> out = new ArrayList<>();
        ItemStack want = icon(x.ask());
        if (!want.isEmpty()) out.add(want);
        for (ItemStack c : Purse.asCoins(x.pay())) if (out.size() < 4) out.add(c);
        return out;
    }

    /** Charges the regard of every promise {@code who} let lapse, against the townsperson who was promised. */
    private static void lapse(ServerLevel level, Errands book, UUID who, long today) {
        for (Errands.Promise lapsed : book.lapse(who, today)) {
            for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
                t.settlement.person(lapsed.giver()).ifPresent(p -> {
                    p.relationships.put(who, Regard.move(p.relationship(who), -lapsed.penalty(), 0, 0));
                    SettlementData.get(level.getServer()).setDirty();
                });
            }
        }
    }

    /** How many of a good's items the player carries (any item of its tag). */
    static int held(ServerPlayer player, String good) {
        TagKey<Item> tag = EconomyData.tag(good).orElse(null);
        if (tag == null) return 0;
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(tag)) n += s.getCount();
        }
        return n;
    }
}
