package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.StockpileAccess;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Faction recruits (#1282, docs/mob-uses-and-factions.md § 4): a town allied with a faction may enlist its fighters
 * (the faction file's {@link Faction.Recruits}) as Exile Command units. A player sneaks and hands one a want; that is
 * its first day's upkeep. After that it eats one of the faction's wants a day instead of a wage: from its squad's
 * supply crate once a commander puts it in a squad that has one, else from the stores near it, else near the town's
 * hall. Three dry days in a row and it goes home; so it does at once if the town falls
 * below allied. It is marked {@link FactionHooks#ROLE} {@code recruit}, so a player killing it costs the town
 * {@code RECRUIT_KILLED}. Needs Exile Command; without it no one enlists.
 */
public final class Enlistment {
    /** Persistent-data keys on a recruit: its town, the last day its upkeep came due, and its dry days in a row. */
    static final String TOWN = "exile_legends.recruit_town", FED = "exile_legends.recruit_fed", DRY = "exile_legends.recruit_dry";
    public static final int DRY_DAYS = 3;
    /** How far from the recruit, then from the town's hall, its upkeep is looked for (a medic's reach to the stores). */
    public static final int STORES = 24;
    private static final int CHECK_TICKS = 200;

    private Enlistment() {
    }

    public static void register(IEventBus game) {
        if (!CommandUnits.loaded()) return;
        game.addListener(Enlistment::onTick);
        game.addListener(Enlistment::onLeave);
    }

    /** Whether this use asks to enlist: a sneaking player handing one of the faction's wants to one of its fighters. */
    static boolean asks(Player player, Entity member, Faction f, ItemStack hand) {
        return CommandUnits.loaded() && player.isShiftKeyDown() && member instanceof PathfinderMob
                && f.recruits().map(r -> r.takes(type(member))).orElse(false) && FactionHooks.wanted(f, hand)
                && member.getPersistentData().getString(FactionHooks.ROLE).isEmpty();
    }

    /** Enlists the member at the allied town it stands on or near; true when it joined. */
    public static boolean enlist(ServerLevel level, ServerPlayer player, PathfinderMob member, Faction f, ItemStack want) {
        Optional<SettlementData.Town> town = FactionHooks.near(level, member.blockPosition());
        FactionStandings standings = FactionStandings.get(level.getServer());
        if (town.isEmpty() || f.recruits().isEmpty()
                || standings.tier(town.get().settlement.id, f) != FactionStanding.Tier.ALLIED) {
            Cue.no(player, member, Why.TURNED);
            return false;
        }
        UUID id = town.get().settlement.id;
        if (standings.recruits(id, f) >= f.recruits().get().max()) {
            Cue.say(member, Component.translatable("exile_legends.recruit.enough", town.get().settlement.name));
            Cue.no(player, member, Why.TURNED);
            return false;
        }
        want.consume(1, player);
        CompoundTag d = member.getPersistentData();
        d.putString(FactionHooks.ROLE, "recruit");
        d.putString(Envoys.FACTION, f.id());
        d.putUUID(TOWN, id);
        d.putLong(FED, ChronicleData.day(level.getServer()));
        d.putInt(DRY, 0);
        member.setTarget(null);
        CommandUnits.enlist(member);
        standings.enlist(member.getUUID(), id, f);
        Cue.say(member, Component.translatable("exile_legends.recruit.joined", town.get().settlement.name));
        Cue.done(level, member.blockPosition());
        return true;
    }

    /** Every ten seconds, each loaded recruit is checked: still allied, and fed for today. */
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        long day = ChronicleData.day(server);
        for (UUID id : FactionStandings.get(server).recruits()) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof PathfinderMob mob) {
                    serve(level, mob, day);
                    break;
                }
            }
        }
    }

    /**
     * One check on a loaded recruit: it goes home if its town is gone or no longer allied, else once a day it eats a
     * want from the stores, and after {@link #DRY_DAYS} days without one it goes home. Days spent unloaded aren't
     * charged: away from the town, it fed itself.
     */
    public static void serve(ServerLevel level, PathfinderMob mob, long day) {
        CompoundTag d = mob.getPersistentData();
        Optional<Faction> f = Factions.INSTANCE.get(d.getString(Envoys.FACTION));
        Optional<SettlementData.Town> town = d.hasUUID(TOWN) ? SettlementData.get(level.getServer()).town(d.getUUID(TOWN))
                : Optional.empty();
        if (f.isEmpty() || town.isEmpty() || !f.get().recruits().map(r -> r.takes(type(mob))).orElse(false)
                || FactionStandings.get(level.getServer()).tier(town.get().settlement.id, f.get()) != FactionStanding.Tier.ALLIED) {
            discharge(mob, "exile_legends.recruit.leaves_standing");
            return;
        }
        if (d.getLong(FED) >= day) return;
        d.putLong(FED, day);
        if (upkeep(level, mob, town.get(), f.get())) {
            d.putInt(DRY, 0);
            return;
        }
        int dry = d.getInt(DRY) + 1;
        d.putInt(DRY, dry);
        if (dry >= DRY_DAYS) discharge(mob, "exile_legends.recruit.leaves_unpaid");
        else Cue.say(mob, Component.translatable("exile_legends.recruit.unpaid", DRY_DAYS - dry));
    }

    /**
     * Takes one of the faction's wants from the recruit's squad's supply crate (Exile Command squads, #1049) when its
     * squad has one, else from the stores near the recruit, else near the town's hall.
     */
    static boolean upkeep(ServerLevel level, PathfinderMob mob, SettlementData.Town town, Faction f) {
        Predicate<ItemStack> want = s -> FactionHooks.wanted(f, s);
        Optional<ItemStack> fromCrate = CommandUnits.fromSquadCrate(level, mob, want);
        if (fromCrate.isPresent()) return !fromCrate.get().isEmpty();
        StockpileAccess stores = ExileServices.stockpiles();
        return !stores.takeNear(level, mob.blockPosition(), STORES, want, 1, false).isEmpty()
                || !stores.takeNear(level, town.center, STORES, want, 1, false).isEmpty();
    }

    /** Sends a recruit home: off the roll, no longer a unit, its own mob again (it says why). */
    static void discharge(PathfinderMob mob, String why) {
        Cue.say(mob, Component.translatable(why));
        CompoundTag d = mob.getPersistentData();
        for (String k : List.of(FactionHooks.ROLE, Envoys.FACTION, TOWN, FED, DRY)) d.remove(k);
        CommandUnits.discharge(mob);
        if (mob.getServer() != null) FactionStandings.get(mob.getServer()).discharge(mob.getUUID());
    }

    /** A recruit killed or discarded leaves the roll, so it no longer counts toward the town's limit. */
    static void onLeave(EntityLeaveLevelEvent e) {
        Entity mob = e.getEntity();
        if (mob.level().isClientSide() || mob.getServer() == null || mob.getRemovalReason() == null
                || !mob.getRemovalReason().shouldDestroy()) return;
        if ("recruit".equals(mob.getPersistentData().getString(FactionHooks.ROLE))) {
            FactionStandings.get(mob.getServer()).discharge(mob.getUUID());
        }
    }

    private static String type(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }
}
