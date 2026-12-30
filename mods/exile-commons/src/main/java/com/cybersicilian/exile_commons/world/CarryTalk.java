package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkOffers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Show one direct hand-in or a short list of individually priced loads. Reordering is never consent. */
final class CarryTalk implements TownTopics.Provider {
    static final CarryTalk INSTANCE = new CarryTalk();
    private static final int PAGE = 4;
    private sealed interface Action permits Browse, Store, Explain {}
    private record Browse(int offset) implements Action {}
    private record Store(Errands.Promise promise, CarryTransfer.Quote quote) implements Action {}
    private record Explain(CarryTransfer.Result reason) implements Action {}
    private static final TalkOffers<Errand> TAKES = new TalkOffers<>("errand", 1200);
    private static final TalkOffers<Action> OFFERS = new TalkOffers<>("parcel", 600);
    private final Map<ServerPlayer, List<Talk.Option>> next = new WeakHashMap<>();

    private CarryTalk() {}

    private static Component words(String id, String fallback, Object... args) {
        return Component.translatableWithFallback("exile_commons.errand.receipt." + id, fallback, args);
    }

    static Talk.Option takeButton(ServerPlayer player, TownspersonEntity speaker, Errand offered, List<ItemStack> icons) {
        return TAKES.issue(player, speaker, offered, Component.translatable("exile_commons.talk.errand_take"), icons);
    }

    static Talk.Option button(ServerPlayer player, TownspersonEntity speaker,
            List<Map.Entry<String, Errands.Promise>> shipments) {
        if (shipments.size() == 1) return offer(player, speaker, shipments.get(0).getValue(), false);
        return OFFERS.issue(player, speaker, new Browse(0),
                words("choose", "Choose load (%s)", shipments.size()), List.of());
    }

    private static Talk.Option offer(ServerPlayer player, TownspersonEntity speaker, Errands.Promise promise, boolean list) {
        CarryTransfer.Delivery preview = CarryTransfer.preview(player, speaker, promise);
        CarryTransfer.Quote q = preview.quote();
        if (q == null) {
            ItemStack icon = TownErrands.icon(promise.ask());
            Component line = words("problem", "Check %1$s · %2$s left", promise.name(), promise.ask().remaining());
            return OFFERS.issue(player, speaker, new Explain(preview.result()), line,
                    icon.isEmpty() ? List.of() : List.of(icon));
        }
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(q.item())), q.units());
        Component label = offerLine(q);
        if (list) label = words("from", "%1$s · %2$s", promise.name(), label);
        return OFFERS.issue(player, speaker, new Store(promise, q), label, List.of(stack));
    }

    static Component offerLine(CarryTransfer.Quote quote) {
        String amount = Coins.format(quote.pay());
        int left = quote.due() - quote.units();
        return left == 0
                ? words("finish", "Store %1$s · collect %2$s", quote.units(), amount)
                : words("part", "Store %1$s · %2$s left · %3$s at end", quote.units(), left, amount);
    }

    static Component receiptLine(CarryTransfer.Quote quote, int stored) {
        String amount = Coins.format(quote.pay());
        int left = quote.due() - stored;
        return left == 0
                ? words("paid", "Stored %1$s. Paid %2$s.", stored, amount)
                : words("unpaid", "Stored %1$s. Bring %2$s more for %3$s. Nothing paid yet.", stored, left, amount);
    }

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity speaker) {
        return List.of(); // The everyday errand button already holds the entry point.
    }

    @Override
    public boolean handles(String id) { return TAKES.handles(id) || OFFERS.handles(id); }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity speaker, String id) {
        next.remove(player);
        if (TAKES.displayed(player, id)) {
            return Optional.of(TAKES.take(player, speaker, id)
                    .map(offer -> TownErrands.acceptOffer(player, speaker, offer))
                    .orElseGet(CarryTransfer.Result.CLOSED::words));
        }
        if (!OFFERS.displayed(player, id)) return Optional.empty();
        Action action = OFFERS.take(player, speaker, id).orElse(null);
        if (action == null) return Optional.of(CarryTransfer.Result.CLOSED.words());
        if (action instanceof Browse browse) {
            var shipments = TownCarries.to(player, speaker.getUUID());
            int at = browse.offset();
            if (at < 0 || at >= shipments.size()) return Optional.of(CarryTransfer.Result.CLOSED.words());
            int end = Math.min(shipments.size(), at + PAGE);
            List<Talk.Option> choices = new ArrayList<>();
            for (int i = at; i < end; i++) choices.add(offer(player, speaker, shipments.get(i).getValue(), true));
            if (shipments.size() > PAGE) choices.add(OFFERS.issue(player, speaker,
                    new Browse(end < shipments.size() ? end : 0), words("more", "Other loads"), List.of()));
            next.put(player, choices);
            return Optional.of(words("select", "Store one load. A partial delivery pays only on the final receipt."));
        }
        if (action instanceof Explain problem) return Optional.of(problem.reason().words());
        Store store = (Store) action;
        var receipt = CarryTransfer.handIn(player, speaker, store.promise(), store.quote());
        if (receipt.stored() <= 0) return Optional.of(receipt.result().words());
        TownErrands.received();
        // The carrier can count their own goods even when they don't speak the receiver's language.
        // The selected offer was consumed. Keep this private receipt open instead of starting another dialogue.
        Cue.read(player, List.of(receiptLine(receipt.quote(), receipt.stored())));
        return Optional.empty();
    }

    @Override
    public Optional<List<Talk.Option>> follow(ServerPlayer player, TownspersonEntity speaker, String id) {
        return Optional.ofNullable(next.remove(player));
    }
}
