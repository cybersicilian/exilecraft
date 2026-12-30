package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Words;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Signed realm letters delivered to players when a live season turns (#2310, #1698):
 * <ul>
 *   <li>An NPC plot that signs against a player's house ({@link RealmEvent.PlotSigned}) arrives as a sealed warning
 *       letter with clickable answers ({@code EXPOSE} the plot or {@code HOLD_PEACE}).</li>
 *   <li>A forged claim completed for a player's house ({@link RealmEvent.ClaimGained}) arrives as a chancellor's
 *       letter with clickable answers ({@code DECLARE} war for the holding or {@code HOLD_PEACE}).</li>
 * </ul>
 */
public final class RealmLetters {
    private RealmLetters() {}

    /** Processes live season events, clearing prior turn local orders and delivering signed realm letters. */
    static void onSeason(MinecraftServer server, SimService.Season season) {
        RealmOrders.season(season);
        RealmState state = season.after();
        if (state == null || state.seats().isEmpty()) return;

        for (RealmEvent e : season.events()) {
            if (e instanceof RealmEvent.PlotSigned ps) {
                state.plots().stream().filter(p -> p.id().equals(ps.plot())).findFirst().ifPresent(plot -> {
                    for (ServerPlayer player : onlineMembers(server, state, plot.against())) {
                        deliverPlotWarning(player, state, plot, ps.sign());
                    }
                });
            } else if (e instanceof RealmEvent.ClaimGained cg && cg.claim().kind() == Claim.Kind.FORGED) {
                for (ServerPlayer player : onlineMembers(server, state, cg.claim().house())) {
                    deliverForgedClaim(player, state, cg.claim());
                }
            }
        }
    }

    /** Delivers a signed warning letter to {@code player} about an NPC plot against their house. */
    public static void deliverPlotWarning(ServerPlayer player, RealmState state, Plot plot, Plot.Sign sign) {
        String signKey = sign.name().toLowerCase(Locale.ROOT);
        Component signText = Component.translatable("exile_legends.order.sign." + signKey);
        Component body = Component.translatable("exile_legends.letter.realm.plot.body", signText);
        String from = Component.translatable("exile_legends.letter.realm.plot.from." + signKey).getString();
        String title = Component.translatable("exile_legends.letter.realm.plot.title").getString();
        List<Words.Reply> replies = List.of(
                RealmOrders.reply(Component.translatable("exile_legends.order.expose", signText),
                        PlayerOrder.Kind.EXPOSE, plot.id().v()),
                RealmOrders.reply(Component.translatable("exile_legends.order.hold_peace"),
                        PlayerOrder.Kind.HOLD_PEACE, 0));
        Words.letter(player, title, from, body, replies);
    }

    /** Delivers a signed chancellor's letter announcing a forged claim ready to press into war. */
    public static void deliverForgedClaim(ServerPlayer player, RealmState state, Claim claim) {
        Map<HouseId, House> houses = new HashMap<>();
        for (House h : state.houses()) houses.put(h.id(), h);
        Map<PersonId, Person> people = new HashMap<>();
        for (Person p : state.people()) people.put(p.id(), p);
        Map<HoldingId, Holding> holdings = new HashMap<>();
        for (Holding g : state.holdings()) holdings.put(g.id(), g);
        Holding target = holdings.get(claim.on());
        String holdingName = target == null ? "#" + claim.on().v() : RealmOrders.holdingLabel(target, houses, people);
        String title = Component.translatable("exile_legends.letter.realm.claim.title").getString();
        String from = Component.translatable("exile_legends.letter.realm.claim.from").getString();
        Component body = Component.translatable("exile_legends.letter.realm.claim.body", holdingName);
        List<Words.Reply> replies = List.of(
                RealmOrders.reply(Component.translatable("exile_legends.order.declare", holdingName),
                        PlayerOrder.Kind.DECLARE, claim.on().v()),
                RealmOrders.reply(Component.translatable("exile_legends.order.hold_peace"),
                        PlayerOrder.Kind.HOLD_PEACE, 0));
        Words.letter(player, title, from, body, replies);
    }

    /** A letter opens just its own reply away from the table. House and target are checked again at signing. */
    static boolean carries(ServerPlayer player, PlayerOrder.Kind kind, int target) {
        String command = RealmOrders.command(kind, target);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(Items.WRITTEN_BOOK)) continue;
            WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (content == null) continue;
            for (Filterable<Component> page : content.pages()) {
                if (hasClickCommand(page.raw(), command)) return true;
            }
        }
        return false;
    }

    private static boolean hasClickCommand(Component c, String command) {
        ClickEvent click = c.getStyle().getClickEvent();
        if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND && command.equals(click.getValue())) {
            return true;
        }
        for (Component sib : c.getSiblings()) {
            if (hasClickCommand(sib, command)) return true;
        }
        return false;
    }

    private static List<ServerPlayer> onlineMembers(MinecraftServer server, RealmState state, HouseId house) {
        Map<PersonId, HouseId> personHouse = new HashMap<>();
        for (Person p : state.people()) {
            if (p.alive()) personHouse.put(p.id(), p.house());
        }
        List<ServerPlayer> out = new ArrayList<>();
        for (Seat s : state.seats()) {
            if (!house.equals(personHouse.get(s.person()))) continue;
            try {
                ServerPlayer p = Characters.awake(server, UUID.fromString(s.character()));
                if (p != null && RealmOrders.belongs(p, state, house)) out.add(p);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }
}
