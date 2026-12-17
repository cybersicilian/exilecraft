package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A player's hand in a {@link Tale}: one button in the talk box of either of the two, worded for what can be done (ask
 * them to make peace, pay what is owed, hear what would settle it), and peace half made on the quest tracker.
 */
public final class TaleTalk {
    private static final String KEY = "exile_legends.tale.";

    private TaleTalk() {}

    public static void init() {
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return List.of();
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return TaleTalk.held(player);
            }
        });
    }

    /** The button's words for the tale {@code f} is in, or empty when they are in none. */
    public static Optional<Component> option(MinecraftServer server, Folk f) {
        return TaleHooks.of(server, f.id).map(t -> Component.translatable(KEY + "option." + t.kind.id() + side(t, f.id),
                t.otherName(f.id), Purse.format(t.owed)));
    }

    /** "" for a feud or a vow, which read the same; else whose side of it this is. */
    private static String side(Tale t, UUID who) {
        return t.kind == Tale.Kind.FEUD || t.kind == Tale.Kind.VOW ? "" : t.a.equals(who) ? ".a" : ".b";
    }

    /** The button pressed: what they say, and what comes of it. */
    public static Optional<Component> press(ServerPlayer player, SettlementData.Town town, Townsperson p, Folk f, long day) {
        MinecraftServer server = player.server;
        Optional<Tale> found = TaleHooks.of(server, f.id);
        if (found.isEmpty()) return Optional.empty();
        Tale t = found.get();
        return Optional.of(switch (t.kind) {
            case FEUD -> plead(player, town, t, p, day);
            case DEBT -> pay(player, town, t, day);
            case BLAME, VOW -> Component.translatable(KEY + "says." + t.kind.id() + side(t, f.id), t.otherName(f.id), t.detail);
        });
    }

    private static Component plead(ServerPlayer player, SettlementData.Town town, Tale t, Townsperson p, long day) {
        UUID me = Characters.id(player);
        FolkData data = FolkData.get(player.server);
        TaleRules.Word w = TaleRules.plead(t, TaleHooks.view(player.server, town.settlement, data, day), p.id, me, p.relationship(me));
        if (w == TaleRules.Word.MENDED) TaleHooks.madePeace(player.server, town, t, me, Characters.name(player));
        data.setDirty();
        MutableComponent why = Component.translatable(KEY + "because." + t.cause, t.otherName(p.id), t.detail);
        Component said = Component.translatable(KEY + "says.feud." + w.name().toLowerCase(java.util.Locale.ROOT), t.otherName(p.id));
        return w == TaleRules.Word.WAITING || w == TaleRules.Word.MENDED ? said : why.append(" ").append(said);
    }

    private static Component pay(ServerPlayer player, SettlementData.Town town, Tale t, long day) {
        Settlement s = town.settlement;
        Optional<Townsperson> lender = s.person(t.b), owes = s.person(t.a);
        if (lender.isEmpty() || owes.isEmpty() || !Purse.pay(player, t.owed)) {
            return Component.translatable(KEY + "says.debt.short", t.aName, t.bName, Purse.format(t.owed));
        }
        FolkData data = FolkData.get(player.server);
        UUID me = Characters.id(player);
        TaleRules.paid(t, TaleHooks.view(player.server, s, data, day), lender.get(), "paid_for");
        owes.get().feel(me, com.cybersicilian.exile_commons.town.Relationship.Event.LIKED_GIFT);
        TaleHooks.remember(data, t.a, new Memory("debt_paid_for", 10, day, 20, me, Characters.name(player)), day);
        TaleHooks.chronicle(player.server, town, t, "paid_for", Characters.name(player));
        data.setDirty();
        SettlementData.get(player.server).setDirty();
        return Component.translatable(KEY + "says.debt.paid", t.aName, t.bName);
    }

    /**
     * What a neighbour has to tell: the town's newest tale they are no part of. Every other teller has one on any day, so
     * the road's news is still heard.
     */
    public static Optional<Component> news(MinecraftServer server, Settlement s, UUID teller, long day) {
        if ((teller.getLeastSignificantBits() + day & 1) != 0) return Optional.empty();
        return TaleRules.told(FolkData.get(server).tales, s.id, day).stream().filter(t -> !t.of(teller))
                .map(TaleText::news).flatMap(Optional::stream).findFirst().map(c -> c);
    }

    /** What two who stopped to talk say: their own tale if they share one. Null when they have none. */
    public static Optional<Component> chat(FolkData data, Folk speaker, Folk other, boolean reply) {
        return data.tales.stream().filter(t -> t.open() && t.between(speaker.id, other.id)).findFirst()
                .map(t -> TaleText.said(t, speaker.id, reply));
    }

    /** Gossip between two friends: the town's newest tale neither is part of. */
    public static Optional<Component> gossip(FolkData data, UUID town, Folk a, Folk b, long day) {
        return TaleRules.told(data.tales, town, day).stream().filter(t -> !t.of(a.id) && !t.of(b.id))
                .map(TaleText::news).flatMap(Optional::stream).findFirst().map(c -> c);
    }

    /** Peace the player has half made, on the quest tracker: whom to speak to, and where. */
    static List<Asks.Held> held(ServerPlayer player) {
        UUID me = Characters.id(player);
        long day = Towns.day(player.server), today = WorldCalendar.today(player.server);
        List<Asks.Held> out = new ArrayList<>();
        for (Tale t : FolkData.get(player.server).tales) {
            if (!t.open() || t.kind != Tale.Kind.FEUD || !me.equals(t.broker) || t.agreed == null) continue;
            UUID next = t.other(t.agreed);
            Ask ask = new Ask(Ask.Kind.ERRAND, "tale:" + t.id, next, t.town, "peace", 2, 1,
                    today + Math.max(0, t.since + TaleRules.FEUD_DAYS - day));
            out.add(new Asks.Held(ask, Component.translatable(KEY + "tracker", t.otherName(t.agreed)),
                    Component.literal(Towns.town(player.server, t.town).map(x -> x.settlement.name).orElse("")),
                    new ItemStack(Items.WHITE_BANNER), true));
        }
        return out;
    }
}
