package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.TraitExchange;
import com.cybersicilian.exile.rules.character.TraitPrice;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.tongue.Heard;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The price belongs to one customer. Never put a permanent exchange in a vanilla shift-click merchant slot. */
final class BoulMarket {
    private BoulMarket() {}
    static final int RECEIPT = -3, SURGERY = -4, AFTERCARE = -5;
    static final String CANT = "cant";
    record Card(ItemStack item, String label, String consequence, String pitch, String snag, boolean sold, boolean affordable) {
        boolean available() { return !sold && affordable; }
        String tag() { return sold ? "Sold" : affordable ? label : "You can't afford me"; }
    }
    record Page(UUID ticket, List<Card> cards, boolean signed, int focus, String notice, Heard script, boolean lens, java.util.BitSet read) implements CustomPacketPayload {
        static final Type<Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends", "boul_page"));
        public Type<Page> type() { return TYPE; }
        static final StreamCodec<RegistryFriendlyByteBuf,Page> CODEC = StreamCodec.of((b, page) -> {
            b.writeUUID(page.ticket);
            b.writeCollection(page.cards, (buf, card) -> {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(b, card.item);
                buf.writeUtf(card.label).writeUtf(card.consequence).writeUtf(card.pitch).writeUtf(card.snag).writeBoolean(card.sold).writeBoolean(card.affordable);
            });
            b.writeBoolean(page.signed).writeInt(page.focus);
            b.writeUtf(page.notice);
            Heard.CODEC.encode(b,page.script);
            b.writeBoolean(page.lens); b.writeBitSet(page.read);
        }, b -> new Page(b.readUUID(), b.readList(buf -> new Card(ItemStack.OPTIONAL_STREAM_CODEC.decode(b),
                buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readBoolean())), b.readBoolean(), b.readInt(), b.readUtf(), Heard.CODEC.decode(b),b.readBoolean(),b.readBitSet()));
    }
    record Buy(UUID ticket, int slot, boolean sign) implements CustomPacketPayload {
        static final Type<Buy> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends", "boul_buy"));
        public Type<Buy> type() { return TYPE; }
        static final StreamCodec<RegistryFriendlyByteBuf,Buy> CODEC = StreamCodec.of((b, buy) -> {
            b.writeUUID(buy.ticket); b.writeInt(buy.slot); b.writeBoolean(buy.sign);
        }, b -> new Buy(b.readUUID(), b.readInt(), b.readBoolean()));
    }

    static Consumer<Page> receive = page -> {};
    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        FinePrint.register(r);
        r.playToClient(Page.TYPE, Page.CODEC, (page, ctx) -> ctx.enqueueWork(() -> receive.accept(page)));
        r.playToServer(Buy.TYPE, Buy.CODEC, (buy, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) accept(player, buy);
        }));
    }

    private record Price(TraitPrice term, long coins) {}
    private record Quote(UUID character, UUID seller, long seed, Page page, List<Price> prices, boolean browsing,
                         List<MeatLab.Procedure> treatments) {}
    private static final Map<ServerPlayer, Quote> QUOTES = new WeakHashMap<>();
    static void forget(ServerPlayer player) { QUOTES.remove(player); }

    static boolean readingAllowed(ServerPlayer p,UUID ticket) {
        var q = QUOTES.get(p);
        return q != null && q.browsing && q.page.ticket.equals(ticket) && Characters.created(p)
                && (q.treatments.isEmpty()
                    ? p.serverLevel().getEntity(q.seller) instanceof RhevBoulEntity rhev && valid(q,p,rhev)
                    : p.serverLevel().getEntity(q.seller) instanceof Meatboy tech && valid(q,p,tech));
    }

    private static long value(ItemStack stack) { return Purse.value(stack) * stack.getCount(); }

    static long funds(ServerPlayer p) {
        long total = Purse.spendable(p);
        for (var stack : p.getInventory().items) total += value(stack);
        return total;
    }

    private static long seed(long visit, UUID character) {
        return visit ^ character.getLeastSignificantBits() ^ Long.rotateLeft(character.getMostSignificantBits(),23);
    }

    /** Only an intentional inspection counts as studying a page. Walking past the cases pays no XP. */
    private static Heard reading(ServerPlayer p, String lesson) {
        if (lesson != null) return Hearing.page(p,CANT,"emporium/" + lesson);
        var tongue = Tongues.get(CANT).orElse(null);
        if (tongue == null) return Heard.PLAIN;
        int level = ExileSkills.level(p, Skill.require(Hearing.SKILL));
        return new Heard(CANT,(float)Fluency.reading(level,Hearing.withHelp(p,tongue)),(float)Fluency.guess(level),false);
    }

    static void refresh(RhevBoulEntity rhev, ServerPlayer player) {
        var old = QUOTES.get(player);
        if (old != null && valid(old, player, rhev) && old.page.cards.size() == rhev.getOffers().size()) {
            long available = funds(player);
            boolean changed = old.page.lens != FinePrint.worn(player) || !old.page.script.equals(reading(player,null));
            for (int i = 0; i < old.page.cards.size(); i++) {
                var price = old.prices.get(i);
                var card = old.page.cards.get(i);
                if (card.sold != rhev.getOffers().get(i).isOutOfStock()
                        || price.term == null && card.affordable != (price.coins > 0 && available >= price.coins)) changed = true;
            }
            if (!changed) return;
        }
        send(rhev, player, -2, "");
    }

    private static boolean valid(Quote q, ServerPlayer p, RhevBoulEntity rhev) {
        return q.character.equals(Characters.id(p)) && q.seller.equals(rhev.getUUID()) && q.seed == rhev.stockSeed
                && RhevTalk.current(rhev, p);
    }

    static void send(RhevBoulEntity rhev, ServerPlayer p, int focus, String notice) {
        if (!RhevTalk.current(rhev, p) || MeatLabRoom.LAB.contains(rhev.position())) return;
        var character = Characters.id(p);
        var data = EmporiumData.get(p.serverLevel().getServer());
        var offers = rhev.getOffers();
        var old = QUOTES.get(p);
        var eligible = TraitExchange.terms(p);
        boolean lens = FinePrint.worn(p);
        long personal = seed(rhev.stockSeed,character);
        long available = funds(p);
        var terms = BoulBargains.prices(personal, eligible, offers.size());
        // Preserve outstanding terms when a neighbour buys. Reprice only now-impossible costs.
        if (old != null && valid(old,p,rhev) && old.prices.size() == offers.size()) {
            var spare = new ArrayList<>(eligible);
            for (var previous : old.prices) if (previous.term != null) spare.remove(previous.term);
            for (int i = 0; i < offers.size(); i++) {
                TraitPrice prior = old.prices.get(i).term;
                if (prior == null || eligible.contains(prior)) terms.set(i, prior);
                else terms.set(i, spare.isEmpty() ? null : spare.removeLast());
            }
        }
        List<Card> cards = new ArrayList<>();
        List<Price> prices = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) {
            var o = offers.get(i);
            var item = o.getResult().copy();
            var snag = BoulSnags.read(item);
            long cost = BoulBargains.beads(value(o.getCostA()) + value(o.getCostB()), personal, i, lens);
            TraitPrice t = terms.get(i);
            prices.add(new Price(t, cost));
            cards.add(new Card(item, t == null ? Purse.format(cost) : BoulBargains.label(t),
                    t == null ? "Pay " + BeadText.readable(Purse.format(cost)) + " from your purse or loose beads." : BoulBargains.consequence(t),
                    t == null ? "Lovely, ordinary money. My creditors will be astonished." : BoulBargains.pitch(t),
                    snag == null ? "" : snag.description(), o.isOutOfStock(), t != null || cost > 0 && available >= cost));
        }
        String lesson = null;
        if (focus >= 0 && focus < cards.size() && cards.get(focus).available() && notice.isEmpty()) {
            var price = prices.get(focus).term;
            lesson = price == null ? "beads" : price.id();
        }
        var page = new Page(UUID.randomUUID(), List.copyOf(cards), data.signatories.contains(character),
                focus, notice, reading(p,lesson), lens, data.bookmark(character));
        QUOTES.put(p, new Quote(character, rhev.getUUID(), rhev.stockSeed, page, prices,
                focus >= -1 || old != null && old.browsing && valid(old,p,rhev), List.of()));
        ToClient.send(p, page);
    }

    private static boolean valid(Quote q, ServerPlayer p, Meatboy tech) {
        return tech.current(p) && q.character.equals(Characters.id(p)) && q.seed==tech.visitSeed();
    }

    static void operation(Meatboy doctor, ServerPlayer p, TraitExchange.Removal flaw) {
        var id = Characters.id(p);
        var data = EmporiumData.get(p.server);
        boolean lens = FinePrint.worn(p);
        var options = MeatLab.prices(p,flaw,seed(doctor.visitSeed(),id),lens);
        var cards = options.stream().map(o -> o.card(p)).toList();
        String note = options.size()==1 ? "Hold a relic or heirloom to offer it instead." : "Choose beads or the treasure in your hand.";
        var page = new Page(UUID.randomUUID(),cards,data.signatories.contains(id),SURGERY,note,
                reading(p,"surgery/"+flaw.id()),lens,data.bookmark(id));
        QUOTES.put(p,new Quote(id,doctor.getUUID(),doctor.visitSeed(),page,List.of(),true,options));
        ToClient.send(p,page);
    }

    private static void operate(ServerPlayer p, Meatboy doctor, Quote q, Buy request) {
        int i = request.slot;
        if (!MeatLabRoom.LAB.contains(p.position()) || !Characters.created(p) || p.distanceToSqr(doctor)>36
                || i<0 || i>=q.treatments.size() || !q.page.signed && !request.sign) return;
        var procedure = q.treatments.get(i);
        forget(p);
        boolean paid = q.page.cards.get(i).available() && q.page.lens==FinePrint.worn(p)
                && procedure.settle(p,seed(q.seed,q.character),q.page.lens);
        String message = "The terms have changed. No payment taken. No operation performed.";
        if (paid) {
            var data = EmporiumData.get(p.server);
            data.signatories.add(q.character);
            data.setDirty();
            message = procedure.receipt();
        }
        p.sendSystemMessage(Component.literal("Meat Lab • " + message));
        ToClient.send(p,new Page(q.page.ticket,q.page.cards,paid || q.page.signed,AFTERCARE,message,
                q.page.script,q.page.lens,q.page.read));
    }

    private static void accept(ServerPlayer p, Buy request) {
        var q = QUOTES.get(p);
        if (q == null || !request.ticket.equals(q.page.ticket) || !EmporiumRoom.inside(p.serverLevel())) return;
        if (!q.browsing) return;
        if (p.containerMenu != p.inventoryMenu) return;
        var seller = p.serverLevel().getEntity(q.seller);
        if (!q.treatments.isEmpty()) {
            if (seller instanceof Meatboy tech && valid(q,p,tech)) operate(p,tech,q,request);
            return;
        }
        if (!(seller instanceof RhevBoulEntity rhev) || !valid(q,p,rhev)) return;
        if (!Characters.created(p) || p.distanceToSqr(rhev) > 144) {
            send(rhev,p,-2,Characters.created(p) ? "Come closer to the counter." : "Create a character first.");
            return;
        }
        int i = request.slot;
        if (i < 0 || i >= q.prices.size() || i >= rhev.getOffers().size()) return;
        var offer = rhev.getOffers().get(i);
        var card = q.page.cards.get(i);
        var price = q.prices.get(i);
        var data = EmporiumData.get(p.serverLevel().getServer());
        if (!data.signatories.contains(q.character) && !request.sign) return;
        if (q.page.lens != FinePrint.worn(p)) {
            send(rhev,p,i,"Your price has changed. Nothing taken.");
            return;
        }
        if (!card.affordable) {
            send(rhev,p,-2,"You can't afford me");
            return;
        }
        if (card.sold || offer.isOutOfStock() || !ItemStack.matches(card.item, offer.getResult())
                || Artefacts.refuses(p.serverLevel().getServer(), card.item)) {
            send(rhev,p,i,"Someone else got there first. Nothing taken.");
            return;
        }
        int free = p.getInventory().getFreeSlot();
        if (free < 0) {
            send(rhev,p,i,"Make room in your pack first. Nothing taken.");
            return;
        }
        ItemStack bought = card.item.copy();
        boolean paid = price.term != null ? TraitExchange.apply(p, price.term)
                : price.coins > 0 && price.coins == BoulBargains.beads(value(offer.getCostA()) + value(offer.getCostB()),
                        seed(q.seed,q.character),i,q.page.lens) && Purse.pay(p,price.coins);
        if (!paid) {
            send(rhev,p,i,price.term == null ? "You can't afford me" : "Those terms have expired. Nothing taken.");
            return;
        }
        offer.increaseUses();
        p.getInventory().setItem(free, bought);
        p.getInventory().setChanged();
        Artefacts.sweep(p);
        data.signatories.add(q.character);
        data.setDirty();
        rhev.showStock(p.serverLevel());
        Cue.say(rhev, rhev.line("sold", 6));
        String receipt = receipt(card);
        p.sendSystemMessage(Component.literal("Rhev Boul • " + receipt));
        send(rhev,p,RECEIPT,receipt);
        for (var customer : p.serverLevel().players()) if (customer != p) send(rhev,customer,-2,"");
    }

    static String receipt(Card card) {
        String cost = card.consequence.startsWith("Pay ") ? "Paid " + card.consequence.substring(4)
                : card.consequence.startsWith("Permanently surrender ")
                ? "You permanently surrendered " + card.consequence.substring("Permanently surrender ".length())
                : card.consequence;
        return "Received " + card.item.getCount() + " × " + card.item.getHoverName().getString() + ".\n\n"
                + cost + "\n\n" + (card.snag.isEmpty() ? "No extra defect." : card.snag);
    }
}
