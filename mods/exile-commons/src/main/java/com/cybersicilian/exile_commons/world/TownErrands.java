package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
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
 * Townsfolk's everyday errands (#2279): each asks, at most one at a time, for a good their town ran short of
 * ({@link TownWants#shortages}), in one of the data's errand forms ({@link Errands#templates}, Millénaire's quest steps
 * adapted): bring it to them (DELIVERY), or fetch it from a nearby town that has it to spare (ERRAND). Handing it in
 * puts the goods in the town's storage, pays from the giver's own purse and moves their regard; a promised errand that
 * lapses costs regard. Shown through Exile Core's {@link Asks}, like every other ask.
 */
final class TownErrands {
    /** How many of the worst shortages neighbours spread their asks over. */
    static final int SPREAD = 3;
    /** How far a nearby town may be for an ERRAND, in blocks from centre to centre. */
    static final double NEAR = 2048;

    private TownErrands() {
    }

    static void init() {
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return errand(player, giver).map(e -> List.of(e.ask())).orElse(List.of());
            }

            @Override
            public boolean canHandIn(ServerPlayer player, Ask ask) {
                return ask.kind() == Ask.Kind.DELIVERY || ask.kind() == Ask.Kind.ERRAND
                        ? held(player, ask.want()) >= ask.remaining() : false;
            }

            @Override
            public boolean handIn(ServerPlayer player, Entity giver, Ask ask) {
                return errand(player, giver).filter(e -> e.ask().id().equals(ask.id()))
                        .map(e -> deliver(player, (TownspersonEntity) giver, e)).orElse(false);
            }

            @Override
            public void take(ServerPlayer player, Entity giver, Ask ask) {
                errand(player, giver).filter(e -> e.ask().id().equals(ask.id())).ifPresent(e ->
                        Errands.get(player.server).promise(Characters.id(player), e, giver.getName().getString()));
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return TownErrands.held(player);
            }
        });
    }

    /** The errands {@code player} promised that still stand, as the quest tracker shows them (#2683). */
    static List<Asks.Held> held(ServerPlayer player) {
        long today = WorldCalendar.today(player.server);
        List<Asks.Held> out = new ArrayList<>();
        for (Errands.Promise p : Errands.get(player.server).promises(Characters.id(player)).values()) {
            Ask a = p.ask();
            if (a.want().isEmpty() || a.due() < today) continue;   // saved before the tracker, or lapsed and not yet charged
            ItemStack icon = TownShop.goods(a.want())
                    .map(i -> new ItemStack(i, Math.max(1, Math.min(a.remaining(), i.getDefaultMaxStackSize()))))
                    .orElse(ItemStack.EMPTY);
            out.add(new Asks.Held(a, Component.literal(p.name()), where(player, a.town(), p.from()), icon,
                    held(player, a.want()) >= a.remaining()));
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

    /** The errand {@code giver} asks of {@code player} now; lapsed promises are charged first. */
    static Optional<Errand> errand(ServerPlayer player, Entity giver) {
        ServerLevel level = player.serverLevel();
        if (!(giver instanceof TownspersonEntity e) || e.isSleeping() || e.refusesTalk(level, player)) return Optional.empty();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = town.flatMap(t -> t.settlement.person(e.getUUID()));
        if (person.isEmpty()) return Optional.empty();
        UUID who = Characters.id(player);
        long today = WorldCalendar.today(player.server);
        Errands book = Errands.get(player.server);
        lapse(level, book, who, today);
        List<Errand.Template> forms = Errands.templates(player.server);
        if (forms.isEmpty()) return Optional.empty();
        Settlement s = town.get().settlement;
        Townsperson p = person.get();
        List<Errand.Shortage> lacking = TownWants.shortages(s, DailyTick.goods, 1.0);
        Set<String> tags = book.tags(who);
        int regard = p.relationship(who);
        int start = Math.floorMod(p.id.hashCode(), forms.size());
        for (int i = 0; i < forms.size(); i++) {
            Errand.Template t = forms.get((start + i) % forms.size());
            long posted = Errand.posted(today, t.days());
            Optional<Errand.Shortage> sh = Errand.pick(Errand.worst(lacking, t.below()), p.id, posted, SPREAD);
            if (sh.isEmpty()) continue;
            UUID from = t.to() == Errand.Binding.NEARBY_TOWN ? spare(level, town.get(), sh.get().good()) : null;
            Optional<Errand> out = Errand.compile(t, sh.get(), p.id, s.id, from, p.purse, today, tags, regard);
            if (out.isPresent() && !book.met(who, out.get().ask().id())) return out;
        }
        return Optional.empty();
    }

    /** The nearest other town in reach that holds more of a good than it needs, or null. */
    static UUID spare(ServerLevel level, SettlementData.Town home, String good) {
        Optional<Commodity> c = DailyTick.goods.get(good);
        if (c.isEmpty()) return null;
        UUID best = null;
        double bestDist = NEAR * NEAR;
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (t == home || !t.dimension.equals(home.dimension)) continue;
            double d = t.center.distSqr(home.center);
            if (d <= bestDist && t.settlement.market.stock(good) > t.settlement.target(c.get())) {
                best = t.settlement.id;
                bestDist = d;
            }
        }
        return best;
    }

    /** Hands an errand in: the goods into the town's storage, the pay from the giver's purse, their regard moved. */
    static boolean deliver(ServerPlayer player, TownspersonEntity giver, Errand e) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = giver.talkTown(level);
        Optional<Townsperson> person = town.flatMap(t -> t.settlement.person(giver.getUUID()));
        Optional<Item> item = TownShop.goods(e.ask().want());
        if (person.isEmpty() || item.isEmpty()) return false;
        int units = e.ask().remaining();
        if (!TownStock.put(level, town.get(), new ItemStack(item.get(), units), true).isEmpty()) return false;
        TagKey<Item> tag = EconomyData.tag(e.ask().want()).orElse(null);
        if (tag == null || held(player, e.ask().want()) < units) return false;
        int left = units;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.is(tag)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        TownStock.put(level, town.get(), new ItemStack(item.get(), units), false);
        Townsperson p = person.get();
        UUID who = Characters.id(player);
        long pay = Math.min(e.pay(), p.purse);   // never money from nowhere: only what they hold now
        p.purse -= pay;
        if (pay > 0) Purse.add(player, pay);
        p.relationships.put(who, Regard.move(p.relationship(who), e.regard(), Relationship.warmth.applyAsDouble(who),
                java.util.concurrent.ThreadLocalRandom.current().nextDouble()));
        Relationship.witness.felt(p, who, Relationship.Event.WORK_ORDER_DONE);
        Errands.get(player.server).done(who, e);
        SettlementData.get(player.server).setDirty();
        return true;
    }

    // --- talk (#2514) ---

    /** Talk option ids: the errand's button, and taking it on from its offer. */
    static final String ERRAND = "errand", TAKE = "errand_take";

    /** The errand's talk button: Errand, or Hand in when the player holds the goods; the good and the pay as icons. */
    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        return errand(player, e).map(x -> new Talk.Option(ERRAND, Component.translatable(ready(player, x)
                ? "exile_commons.talk.errand_hand_in" : "exile_commons.talk.errand"), icons(x)));
    }

    /** Errand pressed: hand it in when the player holds the goods, else say what is wanted and offer to take it on. */
    static void press(ServerPlayer player, TownspersonEntity e) {
        Optional<Errand> found = errand(player, e);
        if (found.isEmpty()) {
            TownTalk.say(player, e, Component.translatable("exile_commons.errand.none"));
            return;
        }
        Errand x = found.get();
        if (ready(player, x)) {
            boolean in = Asks.handIn(player, e) > 0;
            TownTalk.say(player, e, Component.translatable(in ? "exile_commons.errand.thanks" : "exile_commons.errand.no_room"));
            return;
        }
        boolean promised = Errands.get(player.server).promised(Characters.id(player), x.ask().id());
        MutableComponent line = describe(player, x);
        if (promised) line.append(" ").append(Component.translatable("exile_commons.errand.promised"));
        TownTalk.say(player, e, line, promised ? List.of()
                : List.of(new Talk.Option(TAKE, Component.translatable("exile_commons.talk.errand_take"), icons(x))));
    }

    /** Take pressed: the player promises the errand (a lapse now costs regard). */
    static void take(ServerPlayer player, TownspersonEntity e) {
        Asks.take(player, e);
        TownTalk.say(player, e, Component.translatable("exile_commons.errand.taken"));
    }

    private static boolean ready(ServerPlayer player, Errand x) {
        return held(player, x.ask().want()) >= x.ask().remaining();
    }

    /**
     * What the errand asks, in its form's own words ({@code <ns>.errand.<form>}): %1$s how many, %2$s of what, %3$s
     * within how many days, %4$s the nearby town to fetch it from (ERRAND forms; empty for DELIVERY).
     */
    static MutableComponent describe(ServerPlayer player, Errand x) {
        Ask a = x.ask();
        Component good = TownShop.goods(a.want()).<Component>map(Item::getDescription).orElse(Component.literal(a.want()));
        long days = Math.max(1, a.due() - WorldCalendar.today(player.server) + 1);
        Component town = x.from() == null ? Component.empty() : SettlementData.get(player.server).town(x.from())
                .filter(t -> t.settlement.name != null).<Component>map(t -> Component.literal(t.settlement.name)).orElse(Component.empty());
        return Component.translatable(formKey(a), a.remaining(), good, days, town);
    }

    /** A form's line key from its ask, whose id starts with the form's id ({@code ns:form:good:giver:day}). */
    static String formKey(Ask a) {
        String[] parts = a.id().split(":", 3);
        return parts.length < 3 ? "exile_commons.errand." + a.kind().name().toLowerCase(Locale.ROOT)
                : parts[0] + ".errand." + parts[1];
    }

    /** The good (as many as one stack shows) and the pay in coins, at most four icons (Talk's limit). */
    private static List<ItemStack> icons(Errand x) {
        List<ItemStack> out = new ArrayList<>();
        TownShop.goods(x.ask().want()).ifPresent(i ->
                out.add(new ItemStack(i, Math.min(x.ask().remaining(), i.getDefaultMaxStackSize()))));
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
