package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.WantedStars;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Walking into a town where you have heat (#1427, docs/crime/law.md § Heat): once, on the way in, the nearest
 * townsperson who sees you (a guard first) says how you stand there, and when you are wanted the bounty's beads show
 * over their head. If nobody sees you, the town bell tolls once for you alone. Checked every two seconds per player,
 * one town lookup each; the same look keeps the location banner's wanted stars current ({@link WantedStars},
 * docs/crime/realm.md).
 */
final class Arrivals {
    /** How far off a townsperson may be to greet a wanted arrival. */
    static final double GREET_REACH = 24;
    private static final UUID NOWHERE = new UUID(0, 0);
    private static final Map<UUID, UUID> LAST = new HashMap<>();
    /** The stars each player's client was last told. */
    private static final Map<UUID, Integer> STARS = new HashMap<>();

    private Arrivals() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Arrivals::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            LAST.remove(e.getEntity().getUUID());
            STARS.remove(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            LAST.clear();
            STARS.clear();
        });
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % 40 != 0 || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        UUID town = SettlementData.get(p.server).townAt(level, p.blockPosition()).map(t -> t.settlement.id).orElse(NOWHERE);
        UUID was = LAST.put(p.getUUID(), town);
        int stars = stars(level, p, town);
        Integer told = STARS.put(p.getUUID(), stars);
        if ((told == null || told != stars) && !WantedStars.tell(p, stars)) STARS.remove(p.getUUID());
        if (town.equals(was) || town.equals(NOWHERE)) return;
        com.cybersicilian.exile_commons.world.TownBook.visit(p, town);
        Standing s = Law.standing(level, town, Characters.id(p));
        if (!s.clean()) warn(level, p, s);
    }

    /** Stars where {@code p} stands: the town's, warrants counted, or on open land the warrants of the courts over it. */
    private static int stars(ServerLevel level, ServerPlayer p, UUID town) {
        UUID who = Characters.id(p);
        if (!town.equals(NOWHERE)) return Law.stars(level, town, who);
        List<Integer> warrants = new ArrayList<>();
        for (Courts.Court c : Courts.at(level, p.blockPosition())) warrants.add(Law.warrant(level, c.id(), who));
        return warrants.isEmpty() ? 0 : RealmLaw.stars(0, warrants);
    }

    /** The one cue on arrival: a line from someone who sees you, else the bell. */
    static void warn(ServerLevel level, ServerPlayer p, Standing s) {
        ExileHints.fire(p, Law.HINT, "town_heat");
        TownspersonEntity speaker = level.getEntitiesOfClass(TownspersonEntity.class, p.getBoundingBox().inflate(GREET_REACH),
                        t -> t.isAlive() && !t.isSleeping() && !t.isBaby() && ExileServices.sight().sees(t, p)).stream()
                .min(Comparator.comparing((TownspersonEntity t) -> !t.isGuard()).thenComparingDouble(t -> t.distanceToSqr(p)))
                .orElse(null);
        if (speaker == null) {
            p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 0.5f, 0.8f);
            return;
        }
        String band = s.band().name().toLowerCase(Locale.ROOT);
        Cue.say(speaker, s.band() == Heat.Band.WANTED
                ? Component.translatable("exile_commons.law.arrive." + band, com.cybersicilian.exile_commons.economy.Coins.format(s.bountyCopper()))
                : Component.translatable("exile_commons.law.arrive." + band));
        if (s.band().compareTo(Heat.Band.WANTED) >= 0 && s.bountyCopper() > 0) {
            Cue.show(p, speaker.blockPosition().above(2), Purse.asCoins(s.bountyCopper()).toArray(ItemStack[]::new));
        }
    }
}
