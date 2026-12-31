package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile.rules.command.SquadUpkeep;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_command.CommandConfig;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.work.Medic;
import com.cybersicilian.exile_command.skill.Commanding;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Squad upkeep (#1049; docs/invasions-and-command.md § "From Villager Recruits"): joining a squad is enlisting. Every
 * ten seconds each loaded soldier that owes upkeep settles today's: one food from its squad's supply crate, or with no
 * crate there, from the stores near its home (a medic's reach); and the station workers' daily wage at a soldier's
 * rate, through Commons' payroll, from the same place. A day short of either it says so; after three in a row it
 * leaves the squad and goes back to its role. Only townspeople owe upkeep: golems, tamed mobs and units another mod
 * enlisted ({@link Roles#ENLISTED}, who are kept by that mod) serve for nothing, as do townspeople outside a squad.
 */
public final class Payday {
    /** How far from home (or the town's hall) a soldier with no crate eats from the stores. */
    public static final int STORES = Medic.STORES;
    static final int CHECK_TICKS = 200;
    private static final Predicate<ItemStack> FOOD = s -> s.has(DataComponents.FOOD);

    private Payday() {
    }

    /** The day upkeep counts by (a day starts at sunrise), as Commons' payroll counts it. */
    public static long today(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /** Whether this unit owes upkeep while in a squad: a townsperson no other mod enlisted. */
    public static boolean owes(PathfinderMob mob) {
        return ModList.get().isLoaded("exile_commons") && CommonsRoles.isTownsperson(mob)
                && !mob.getPersistentData().getBoolean(Roles.ENLISTED)
                && !(mob.level() instanceof ServerLevel level && CommonsRoles.onDayHire(level, mob));
    }

    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        SquadData data = SquadData.get(server);
        record Due(ServerLevel level, PathfinderMob mob, UUID town, Squads.Squad squad) {}
        List<Due> due = new ArrayList<>();
        for (Map.Entry<UUID, Squads> t : data.towns().entrySet()) {
            for (Squads.Squad s : t.getValue().all()) {
                for (UUID m : s.members()) {
                    for (ServerLevel level : server.getAllLevels()) {
                        if (level.getEntity(m) instanceof PathfinderMob mob && mob.isAlive()) {
                            due.add(new Due(level, mob, t.getKey(), s));
                            break;
                        }
                    }
                }
            }
        }
        for (Due d : due) {
            if (serve(d.level, d.mob, d.squad, data)) SquadSync.push(server, d.town);
        }
    }

    /**
     * One soldier's upkeep for today, if anything is still due. Returns true when it left its squad (unfed or
     * unpaid three days running).
     */
    public static boolean serve(ServerLevel level, PathfinderMob mob, Squads.Squad squad, SquadData data) {
        if (!owes(mob)) return false;
        long day = today(level);
        SquadUpkeep u = data.upkeep(mob.getUUID(), day);
        if (!u.due(day)) return false;
        Optional<IItemHandler> crate = crate(level, squad);
        BlockPos home = SquadTowns.home(level, mob);
        boolean fed = u.fedOn(day) || eat(level, crate, home);
        boolean paid = u.paidOn(day) || CommonsRoles.paySoldier(level, mob, crate, home, STORES,
                CommandConfig.soldierRate() * Commanding.pay(level, mob));
        SquadUpkeep.Settled s = u.settle(day, fed, paid);
        data.upkeep(mob.getUUID(), s.upkeep());
        if (s.leaves()) {
            boolean hungry = s.upkeep().food().unpaidStreak() >= Wages.QUIT_AFTER;
            leave(mob, data, hungry ? "exile_command.squad.leaves_unfed" : "exile_command.squad.leaves_unpaid");
            return true;
        }
        int left = Wages.QUIT_AFTER - Math.max(s.upkeep().food().unpaidStreak(), s.upkeep().pay().unpaidStreak());
        if (s.newlyUnfed()) Cue.say(mob, Component.translatable("exile_command.squad.unfed", left));
        else if (s.newlyUnpaid()) Cue.say(mob, Component.translatable("exile_command.squad.unpaid", left));
        return false;
    }

    /** The squad's supply crate, if one is set and stands there, loaded and chalked "in". */
    public static Optional<IItemHandler> crate(ServerLevel level, Squads.Squad squad) {
        if (squad.supply().isEmpty() || !CoreWork.loaded()) return Optional.empty();
        return CoreWork.purse(level, BlockPos.of(squad.supply().getAsLong()));
    }

    /**
     * Takes up to {@code amount} matching items for a squad member's upkeep from its squad's crate (#1282's
     * recruits are fed their wants this way): empty when the member has no squad or its squad no crate standing,
     * else what was taken (empty stack if the crate is short).
     */
    public static Optional<ItemStack> fromCrate(ServerLevel level, Entity member, Predicate<ItemStack> what, int amount) {
        Optional<IItemHandler> crate = SquadData.get(level.getServer()).find(member.getUUID())
                .flatMap(e -> crate(level, e.getValue()));
        return crate.map(c -> CoreWork.take(c, what, amount));
    }

    private static boolean eat(ServerLevel level, Optional<IItemHandler> crate, BlockPos home) {
        ItemStack food = crate.isPresent() ? CoreWork.take(crate.get(), FOOD, 1) : CoreStores.take(level, home, STORES, FOOD, 1);
        return !food.isEmpty();
    }

    /** It says why and leaves its squad; any standing order ends, so it goes back to its role. */
    static void leave(PathfinderMob mob, SquadData data, String why) {
        Cue.say(mob, Component.translatable(why));
        data.leave(mob.getUUID());
        mob.removeData(CommandRegistries.ORDER);
        mob.getNavigation().stop();
    }
}
