package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.delve.RouteSlip;
import com.cybersicilian.exile_command.delve.WaysDown;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_commons.world.Escorts;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Hire the Delve Guide to walk you to the way down (#2764, docs/cavern-towns.md § Delve): a line in their talk box,
 * <i>Walk me down</i> with the fee in coins, gives you the route slip and sends them ahead of you to its spot through
 * Commons' {@link Escorts}: they lead, wait when you fall behind, stop at the way, then walk home. While they walk you
 * the same box asks how far it is or sends them home. Only for a way some distance off: a seam under the town needs
 * no guide, only the slip.
 */
public final class GuideWalk implements TownTopics.Provider {
    static final String WALK = "exile_command:walk", WHERE = "exile_command:walk.where", STOP = "exile_command:walk.stop";
    private static final List<String> MINE = List.of(WALK, WHERE, STOP);
    static final ResourceLocation GUIDE = ResourceLocation.fromNamespaceAndPath(ExileCommand.MODID, "delve_guide");
    /** The walk's price in copper, slip included, before the price level and their mood: twice the slip alone. */
    static final long FEE = 2 * DelveGuides.FEE;
    /** Ways nearer than this need no walk: you can see the spot from the town. */
    static final double WORTH_A_WALK = 16;

    /** A walk on offer: where to, and its price. */
    record Offer(WaysDown.Way way, long fee) {}

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        if (!guide(e)) return List.of();
        Optional<Escorts.Job> job = Escorts.of(player.getServer(), e.getUUID());
        if (job.isPresent()) {
            if (!job.get().employer().equals(Characters.id(player))) return List.of();
            return List.of(new Talk.Option(WHERE, Component.translatable("exile_command.talk.walk.where")),
                    new Talk.Option(STOP, Component.translatable("exile_command.talk.walk.stop")));
        }
        return offer(player, e).map(o -> List.of(new Talk.Option(WALK, Component.translatable("exile_command.talk.walk"),
                Purse.asCoins(o.fee())))).orElse(List.of());
    }

    @Override
    public boolean handles(String option) {
        return MINE.contains(option);
    }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
        return Optional.of(switch (option) {
            case WALK -> walk(player, e);
            case WHERE -> Escorts.of(player.getServer(), e.getUUID())
                    .map(j -> j.line((int) Math.round(j.across(e.position()))))
                    .orElse(Component.translatable("exile_command.walk.none"));
            default -> Component.translatable(Escorts.release(player, e) ? "exile_command.walk.stopped" : "exile_command.walk.none");
        });
    }

    /** Pays, hands over the slip and sets off; what the guide says. */
    static Component walk(ServerPlayer player, TownspersonEntity e) {
        Optional<Offer> offer = offer(player, e);
        if (offer.isEmpty()) return Component.translatable("exile_command.verb.route.none");
        if (Escorts.of(player.getServer(), e.getUUID()).isPresent()) return Component.translatable("exile_command.walk.busy");
        if (!Purse.pay(player, offer.get().fee())) {
            Cue.no(player, e, Why.EMPTY);
            return Component.translatable("exile_command.verb.route.short");
        }
        WaysDown.Way way = offer.get().way();
        if (!Escorts.start(player, e, way.at(), "exile_command.way." + way.kind())) {
            Purse.add(player, offer.get().fee()); // hired for the day meanwhile: nothing taken
            return Component.translatable("exile_command.walk.busy");
        }
        TownTopics.speaker((ServerLevel) e.level(), e).ifPresent(s -> s.town().settlement.market.addTreasury(offer.get().fee()));
        ItemStack slip = RouteSlip.of(way);
        if (!player.getInventory().add(slip)) player.drop(slip, false);
        return Component.translatable("exile_command.walk.yes", way.name(), (int) Math.round(way.across(e.blockPosition())));
    }

    static boolean guide(TownspersonEntity e) {
        return e.residentId().filter(GUIDE::equals).isPresent();
    }

    /** The way this guide would walk {@code player} to and what it costs; empty when none is worth a walk. */
    static Optional<Offer> offer(ServerPlayer player, TownspersonEntity e) {
        if (!(e.level() instanceof ServerLevel level) || !guide(e)) return Optional.empty();
        Optional<TownTopics.Speaker> speaker = TownTopics.speaker(level, e);
        ResidentDefinition def = ResidentDefinitions.get(GUIDE);
        if (speaker.isEmpty() || def == null) return Optional.empty();
        Optional<WaysDown.Way> way = WaysDown.nearest(level, DelveGuides.from(level, speaker.get().town()))
                .filter(w -> w.across(e.blockPosition()) > WORTH_A_WALK);
        if (way.isEmpty()) return Optional.empty();
        return Verbs.of(player, speaker.get().town(), speaker.get().person(), e, def)
                .map(b -> new Offer(way.get(), Verbs.price(b.context(), FEE)));
    }
}
