package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Prejudice against the afflicted (#3058, docs/factions.md § The afflictions' peoples): a townsperson within
 * {@link #SEEN_FROM} blocks who can see a player's affliction show (the beast's shape, a vampire burning in the sun or
 * drinking) thinks the worse of them ({@link Relationship.Event#SAW_AFFLICTION}) and says so, once an in-game day per
 * player, and the word goes round as any deed does. A witness of the affliction's own people (a Moon Pack envoy who
 * sees the beast, a Blood Court one who sees the burn) is not shocked: the faction's {@code kin_forms} name them.
 */
public final class AfflictionSightings {
    static final double SEEN_FROM = 16;
    static final long DAY = 24_000;
    /** A drink this recent shows: the check runs once a second. */
    static final long FEEDING_SHOWS = 20;
    /** When each townsperson last saw each character's affliction, in game ticks; kept for the session. */
    private static final Map<UUID, Map<UUID, Long>> LAST = new ConcurrentHashMap<>();

    /** What shows, and the Exile Core form it betrays. */
    enum Sight {
        BEAST(Werewolf.FORM), BURNING(Vampire.FORM), FEEDING(Vampire.FORM);

        final String form;

        Sight(String form) {
            this.form = form;
        }

        String line() {
            return "exile_legends.affliction.seen." + name().toLowerCase(Locale.ROOT);
        }
    }

    private AfflictionSightings() {}

    static void register(IEventBus game) {
        game.addListener(AfflictionSightings::onTick);
    }

    /** What of the player's affliction shows right now, if anything. */
    static Optional<Sight> showing(ServerPlayer p) {
        if (Werewolf.beast(p)) return Optional.of(Sight.BEAST);
        if (Vampire.burning(p)) return Optional.of(Sight.BURNING);
        if (Vampire.fedWithin(p, FEEDING_SHOWS)) return Optional.of(Sight.FEEDING);
        return Optional.empty();
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 0
                || p.isSpectator()) return;
        showing(p).ifPresent(sight -> seen(p, sight));
    }

    static void seen(ServerPlayer p, Sight sight) {
        ServerLevel level = p.serverLevel();
        UUID who = Characters.id(p);
        long now = level.getGameTime();
        boolean moved = false;
        for (TownspersonEntity e : level.getEntitiesOfClass(TownspersonEntity.class, p.getBoundingBox().inflate(SEEN_FROM),
                e -> e.isAlive() && e.hasLineOfSight(p))) {
            Map<UUID, Long> mine = LAST.computeIfAbsent(e.getUUID(), u -> new ConcurrentHashMap<>());
            Long last = mine.get(who);
            if (last != null && now >= last && now - last < DAY) continue;
            Optional<Towns.Found> found = Towns.find(level.getServer(), e.getUUID());
            if (found.isEmpty() || ownPeople(Relationship.people.apply(found.get().person()), sight)) continue;
            mine.put(who, now);
            found.get().person().feel(who, Relationship.Event.SAW_AFFLICTION);
            Cue.say(e, Component.translatable(sight.line()));
            moved = true;
        }
        if (moved) SettlementData.get(level.getServer()).setDirty();
    }

    /** Whether {@code people} (a townsperson's prejudice key) is a faction whose kin bear this sight's form. */
    static boolean ownPeople(String people, Sight sight) {
        return Factions.INSTANCE.get(people).map(f -> f.kinForms().contains(sight.form)).orElse(false);
    }
}
