package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import com.cybersicilian.exile_legends.roads.RoadsManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The world's side of {@link Breaks} (#1720): where a walker could go, the letter they leave, the fight seen in the
 * street, the drinker in the tavern, and what a player or the watch does to stop it. A break in a town nobody is in
 * comes out on the ledger alone.
 */
public final class BreakHooks {
    /** How far the watch sees a fight, how near the fighters close, and how near a player sits to keep company. */
    private static final double WATCH_REACH = 10, FIST_REACH = 2.2, COMPANY_REACH = 5;
    /** Chance in a second that a guard of the watch near enough to a fight steps in. */
    private static final double GUARD_STEPS = 0.25;
    private static final Random RNG = new Random();
    /** Drinkers kept at their tavern this session, to let them go when it ends: person to the town. */
    private static final Map<UUID, UUID> AT_TAVERN = new HashMap<>();

    private BreakHooks() {}

    static void init(IEventBus game) {
        game.addListener(BreakHooks::onServerTick);
        game.addListener(BreakHooks::onAttack);
        Migration.clock = BreakHooks::clock;
        // Migration.known is left unset (Ian, 2026-12-13, #2324): the database's dawn may move people Legends knows
        // too. Its move is read back as a setting out (FolkHooks.setsOut), so they still leave a letter and a
        // Chronicle line, and their Folk record goes with them. The game's own clock above still asks Legends first.
    }

    /** Commons' clock would move its unhappiest on: Legends answers for anyone it knows ({@link Breaks#clock}). */
    private static boolean clock(Settlement s, Townsperson p) {
        Optional<MinecraftServer> server = Towns.server();
        if (server.isEmpty()) return false;
        FolkData data = FolkData.get(server.get());
        data.setDirty();
        return Breaks.clock(s, p, data.folk, around(server.get(), s), Towns.day(server.get()));
    }

    /** The roads out of this town, who in it is kin and who shares a home, as the rules ask. */
    static Breaks.Around around(MinecraftServer server, Settlement s) {
        FamilyTree tree = FamilyData.get(server).tree;
        ServerLevel level = Towns.town(server, s).map(t -> Towns.level(server, t)).orElse(null);
        return new Breaks.Around(p -> {
            boolean stays = tree.spouse(p.id).flatMap(tree::get).filter(m -> m.player).isPresent()
                    || tree.expecting(p.id).isPresent();
            return stays ? Optional.empty() : Towns.town(server, s).flatMap(t -> RoadsManager.walkOutTo(server, t, p));
        }, (a, b) -> tree.related(a, b) || tree.spouse(a).filter(b::equals).isPresent(),
                (a, b) -> level != null && housemates(level, a, b));
    }

    /** Beds this near count as one house: the folk who sleep in them share a home. */
    private static final double HOUSE_REACH = 6;

    /** Both sleep in a bed of their own (Commons' {@code FolkDay} keeps it on the person) and the beds share a house. */
    private static boolean housemates(ServerLevel level, UUID a, UUID b) {
        BlockPos ba = level.getEntity(a) instanceof TownspersonEntity pa ? pa.bed() : null;
        BlockPos bb = ba != null && level.getEntity(b) instanceof TownspersonEntity pb ? pb.bed() : null;
        return bb != null && ba.closerThan(bb, HOUSE_REACH);
    }

    /** Posts word on the Census Board of a town from someone who went. */
    static void letter(MinecraftServer server, Settlement s, Folk f, String toName, FolkRules.Thought why, long day) {
        FolkData data = FolkData.get(server);
        data.letters.removeIf(l -> l.who().equals(f.id));
        data.letters.add(new Breaks.Letter(s.id, f.id, f.name, toName, why, day));
        data.setDirty();
    }

    /** One of the day's break events: the Chronicle, and the road for someone who walks out. */
    static void happened(MinecraftServer server, SettlementData.Town town, Breaks.Event b, long day) {
        FolkData data = FolkData.get(server);
        Folk f = data.folk.get(b.who());
        if (f == null) return;
        Settlement s = town.settlement;
        switch (b.step()) {
            case SIGN -> { } // said when spoken to, and on the Census Board
            case HEADED_OFF -> {
                if (b.what() == FolkRules.BlackMood.COME_TO_BLOWS && b.how() == Breaks.How.GUARD) {
                    parted(server, town, f.id, b.other(), Component.translatable("exile_legends.breaks.watch").getString());
                }
            }
            case FOUGHT -> fought(server, town, b.blows());
            case BREAK -> {
                switch (b.what()) {
                    case WALK_OUT -> walkOut(server, town, f, b.other(), b.why(), day);
                    case DRINK -> Towns.chronicle(server, town, "townsfolk_drinking", Map.of("who", f.name, "town", s.name),
                            List.of(f.id), false);
                    default -> { } // a fight is told when it comes out
                }
            }
        }
    }

    private static void walkOut(MinecraftServer server, SettlementData.Town town, Folk f, UUID to, FolkRules.Thought why, long day) {
        Settlement s = town.settlement;
        Optional<Townsperson> p = s.person(f.id);
        Optional<SettlementData.Town> dest = Towns.town(server, to);
        if (p.isEmpty() || dest.isEmpty() || !RoadsManager.walkOut(server, town, p.get(), to, f.name)) return;
        String toName = dest.get().settlement.name;
        letter(server, s, f, toName, why, day);
        Towns.chronicle(server, town, "townsfolk_walked_out", Map.of("who", f.name, "town", s.name, "to", toName,
                "why", FolkHooks.thought(why).getString()), List.of(f.id), false);
    }

    private static void fought(MinecraftServer server, SettlementData.Town town, Breaks.Blows b) {
        FolkData data = FolkData.get(server);
        String names = String.join(", ", b.sides().stream().map(data::name).toList());
        Towns.chronicle(server, town, b.sides().isEmpty() ? "townsfolk_blows" : "townsfolk_blows_kin",
                Map.of("winner", data.name(b.winner()), "loser", data.name(b.loser()), "kin", names, "town", town.settlement.name),
                List.of(b.winner(), b.loser()), false);
        com.cybersicilian.exile_legends.tale.TaleHooks.fought(server, town, b.winner(), b.loser());
    }

    private static void parted(MinecraftServer server, SettlementData.Town town, UUID a, UUID b, String who) {
        FolkData data = FolkData.get(server);
        Towns.chronicle(server, town, "townsfolk_parted", Map.of("who", who, "a", data.name(a), "b", data.name(b),
                "town", town.settlement.name), List.of(a, b), false);
    }

    // --- heading off ---

    /**
     * A player does something that may stop what looms over someone or what they are in: the one it is over says so.
     * True when it did.
     */
    public static boolean headOff(MinecraftServer server, SettlementData.Town town, Folk f, Breaks.How how, ServerPlayer player,
                                  Entity target, long day) {
        UUID other = f.breaking != null ? f.breaking.other : null;
        Optional<FolkRules.BlackMood> stopped = Breaks.headOff(f, how, Characters.id(player), Characters.name(player), day);
        if (stopped.isEmpty()) return false;
        FolkData.get(server).setDirty();
        if (other != null) parted(server, town, f.id, other, Characters.name(player));
        Cue.say(target, Component.translatable("exile_legends.breaks.stopped." + stopped.get().id()));
        return true;
    }

    /** Talking it over: with the one it is over, or with either in a fight. */
    public static boolean talk(MinecraftServer server, SettlementData.Town town, Folk f, ServerPlayer player, Entity target, long day) {
        return Breaks.over(FolkData.get(server).folk, f.id)
                .filter(o -> headOff(server, town, o, Breaks.How.TALK, player, target, day)).isPresent();
    }

    /** A blow at either of two who are fighting parts them and lands on neither. */
    private static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !(e.getTarget() instanceof TownspersonEntity target)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        Optional<Folk> fight = Breaks.fight(FolkData.get(server).folk.values(), target.getUUID()).filter(f -> f.breaking.rounds > 0);
        if (fight.isEmpty()) return;
        Towns.find(server, target.getUUID()).ifPresent(found -> {
            if (headOff(server, found.town(), fight.get(), Breaks.How.HIT, player, target, Towns.day(server))) e.setCanceled(true);
        });
    }

    // --- the world's clock ---

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 13) return;
        FolkData data = FolkData.get(server);
        Set<UUID> drinking = new HashSet<>();
        for (Folk f : List.copyOf(data.folk.values())) {
            if (f.breaking == null || f.town == null) continue;
            Optional<SettlementData.Town> town = Towns.town(server, f.town);
            if (town.isEmpty()) continue;
            if (f.breaking.what == FolkRules.BlackMood.COME_TO_BLOWS) fight(server, data, town.get(), f);
            else if (f.breaking.what == FolkRules.BlackMood.DRINK) {
                drink(server, data, town.get(), f);
                if (f.breaking != null) drinking.add(f.id);
            }
        }
        AT_TAVERN.entrySet().removeIf(e -> {
            if (drinking.contains(e.getKey())) return false;
            Towns.town(server, e.getValue()).map(t -> Towns.level(server, t).getEntity(e.getKey()))
                    .filter(TownspersonEntity.class::isInstance).map(TownspersonEntity.class::cast).ifPresent(p -> p.setHaunt(null));
            return true;
        });
    }

    /** A second of a fight both are here for: they close, and trade blows until someone steps in or one gives up. */
    private static void fight(MinecraftServer server, FolkData data, SettlementData.Town town, Folk f) {
        ServerLevel level = Towns.level(server, town);
        Folk other = data.folk.get(f.breaking.other);
        if (other == null || !(level.getEntity(f.id) instanceof TownspersonEntity a)
                || !(level.getEntity(other.id) instanceof TownspersonEntity b)) return;
        DayPlan.Phase phase = DayPlan.at(com.cybersicilian.exile_commons.world.TownClock.dayTime(level, town), 0); // #2758
        if (phase == DayPlan.Phase.SLEEP || phase == DayPlan.Phase.WAKE || a.isSleeping() || b.isSleeping()) return;
        if (a.distanceTo(b) > FIST_REACH) {
            a.getNavigation().moveTo(b, 0.8);
            b.getNavigation().moveTo(a, 0.6);
            return;
        }
        boolean guard = !level.getEntitiesOfClass(TownspersonEntity.class, a.getBoundingBox().inflate(WATCH_REACH),
                g -> g.isGuard() && g != a && g != b && !g.isSleeping()).isEmpty();
        if (guard && RNG.nextDouble() < GUARD_STEPS && Breaks.headOff(f, Breaks.How.GUARD, null, "", Towns.day(server)).isPresent()) {
            data.setDirty();
            parted(server, town, a.getUUID(), b.getUUID(), Component.translatable("exile_legends.breaks.watch").getString());
            return;
        }
        a.getLookControl().setLookAt(b);
        b.getLookControl().setLookAt(a);
        blow(level, f.breaking.rounds % 2 == 0 ? a : b, f.breaking.rounds % 2 == 0 ? b : a);
        if (RNG.nextInt(3) == 0) blow(level, RNG.nextBoolean() ? a : b, RNG.nextBoolean() ? a : b);
        if (++f.breaking.rounds < Breaks.ROUNDS) return;
        boolean wins = a.getHealth() == b.getHealth() ? RNG.nextBoolean() : a.getHealth() > b.getHealth();
        f.breaking = null;
        fought(server, town, Breaks.blows(wins ? f : other, wins ? other : f, data.ofTown(town.settlement.id),
                around(server, town.settlement).kin(), Towns.day(server), RNG));
        data.setDirty();
    }

    /** One blow: it shows and it hurts, and goes round the damage path, so no town takes it for an attack. */
    private static void blow(ServerLevel level, TownspersonEntity from, TownspersonEntity on) {
        if (from == on) return;
        from.swing(InteractionHand.MAIN_HAND);
        on.setHealth(Breaks.wounded(on.getHealth()));
        level.broadcastDamageEvent(on, level.damageSources().generic());
        level.playSound(null, on.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    /** A second of drinking: they keep to the tavern, the stores go down by the hour, and company counts. */
    private static void drink(MinecraftServer server, FolkData data, SettlementData.Town town, Folk f) {
        ServerLevel level = Towns.level(server, town);
        Settlement s = town.settlement;
        TownspersonEntity e = level.getEntity(f.id) instanceof TownspersonEntity p ? p : null;
        boolean asleep = DayPlan.at(com.cybersicilian.exile_commons.world.TownClock.dayTime(level, town), 0) == DayPlan.Phase.SLEEP;
        if (e != null && town.tavern != null) {
            e.setHaunt(town.tavern);
            AT_TAVERN.put(f.id, s.id);
        }
        if (asleep) return;
        if (e != null) {
            ServerPlayer near = level.getNearestPlayer(e, COMPANY_REACH) instanceof ServerPlayer p ? p : null;
            if (near != null && ++f.breaking.company >= Breaks.COMPANY_SECONDS
                    && headOff(server, town, f, Breaks.How.COMPANY, near, e, Towns.day(server))) return;
        }
        long hour = level.getDayTime() / 1000;
        if (hour == f.breaking.hour) return;
        f.breaking.hour = hour;
        Breaks.Hour h = Breaks.drinkHour(s, f, data.folk, RNG);
        data.setDirty();
        SettlementData.get(server).setDirty();
        if (h.stopped().isPresent()) {
            Breaks.headOff(f, h.stopped().get(), null, "", Towns.day(server));
            return;
        }
        if (e != null && h.drunk() > 0) {
            level.playSound(null, e.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.7F, 0.9F);
        }
    }

    /** A stale body never gets to stand up, so its bed is let go for it. */
    static void freeBed(TownspersonEntity e) {
        @Nullable BlockPos bed = e.bed();
        if (bed != null && e.level() instanceof ServerLevel level && level.getPoiManager().getType(bed).isPresent()) {
            level.getPoiManager().release(bed);
        }
    }
}
