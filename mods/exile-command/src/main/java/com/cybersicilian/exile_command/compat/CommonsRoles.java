package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Payroll;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Roles' view of Exile Commons, called only once {@code ModList} says it is loaded: jobs, homes and towns, and for a
 * station worker its trade's skill and level, the day's work phase and the training its work gives.
 */
public final class CommonsRoles {
    /** A paid hire keeps the signed contract. Town preferences govern ordinary autonomous work. */
    public static com.cybersicilian.exile.rules.work.job.WorkPlan plan(ServerLevel level, PathfinderMob mob) {
        return person(level, mob).filter(p -> !p.employed() && !p.keepsRole() && p.post == null)
                .map(p -> p.workPlan).orElse(com.cybersicilian.exile.rules.work.job.WorkPlan.DEFAULT);
    }

    private CommonsRoles() {
    }

    /** A townsperson's job (its outfit is its profession id), else empty. */
    public static Optional<String> profession(PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t) || t.outfit().isEmpty()) return Optional.empty();
        return Optional.of(t.outfit());
    }

    /** Where a townsperson shelters: its home. */
    public static Optional<BlockPos> home(PathfinderMob mob) {
        return mob instanceof TownspersonEntity t ? Optional.ofNullable(t.home()) : Optional.empty();
    }

    public record Home(UUID town, BlockPos hall) {}

    /** Only a resident receives distant sites. Walking over another boundary cannot change the home crew. */
    public static Optional<Home> builderHome(ServerLevel level, PathfinderMob mob) {
        return residentTown(level, mob).map(v -> new Home(v.settlement.id, v.center));
    }

    static Optional<SettlementData.Town> residentTown(ServerLevel level, PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t)) return Optional.empty();
        var data = SettlementData.get(level.getServer());
        BlockPos home = t.home() == null ? mob.blockPosition() : t.home();
        var town = data.townAt(level, home).filter(v -> v.settlement.person(t.getUUID()).isPresent());
        if (town.isEmpty()) {
            String dimension = level.dimension().location().toString();
            for (var v : data.towns()) {
                if (v.dimension.equals(dimension) && v.settlement.person(t.getUUID()).isPresent())
                    return Optional.of(v);
            }
        }
        return town;
    }

    /** The centre of the town {@code pos} is in, if any. */
    public static Optional<BlockPos> townCenter(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).map(t -> t.center);
    }

    /**
     * The tasks (work goal ids) the keeper of a unit's town switched off (docs/townsfolk-jobs.md): its home's town,
     * else the one it stands in; none outside a town.
     */
    public static java.util.Set<String> tasksOff(ServerLevel level, PathfinderMob mob) {
        BlockPos at = mob instanceof TownspersonEntity t && t.home() != null ? t.home() : mob.blockPosition();
        return SettlementData.get(level.getServer()).townAt(level, at).map(t -> t.settlement.jobs.off()).orElse(java.util.Set.of());
    }

    public static boolean inTown(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).isPresent();
    }

    public static boolean isTownsperson(PathfinderMob mob) {
        return mob instanceof TownspersonEntity;
    }

    /** The skill a townsperson's trade levels ("smithing" for a smith), else empty. */
    public static Optional<String> tradeSkill(PathfinderMob mob) {
        return profession(mob).map(DailyTick.professions::get).map(Profession::skill);
    }

    /** Use the work's trade definition even for a volunteer who has no profession. */
    public static String workSkill(String trade, String fallback) {
        Profession job = DailyTick.professions.get(trade);
        return job == null || job.skill().isBlank() ? fallback : job.skill();
    }

    /** Their level in a skill (1 for anyone the town's books don't know). */
    public static int level(ServerLevel level, PathfinderMob mob, String skill) {
        return person(level, mob).map(p -> p.level(skill)).orElse(1);
    }

    /** True in their day plan's work phase, on their town's clock; anyone without a day plan (no home yet) works whenever. */
    public static boolean workPhase(ServerLevel level, PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t) || t.home() == null) return true;
        var phase = DayPlan.at(com.cybersicilian.exile_commons.world.TownClock.dayTime(level, t.home()), DayPlan.offset(t.getUUID()));
        return phase == DayPlan.Phase.WORK || phase == DayPlan.Phase.SLEEP && Payroll.nightShift(level,t);
    }

    /**
     * The time of day (ticks, 0 sunrise) a unit's work goals keep: its town's own clock ({@code TownClock}, #2758: a
     * cavern town's lamp-day), read at its home, else where it stands.
     */
    public static int tickOfDay(ServerLevel level, PathfinderMob mob) {
        BlockPos at = mob instanceof TownspersonEntity t && t.home() != null ? t.home() : mob.blockPosition();
        return com.cybersicilian.exile_commons.world.TownClock.tickOfDay(level, at);
    }

    /** Trains a skill for them: station work earns profession XP, as a day's trade does. */
    public static void train(ServerLevel level, PathfinderMob mob, String skill, long xp) {
        SettlementData data = SettlementData.get(level.getServer());
        residentTown(level, mob).ifPresent(t -> t.settlement.person(mob.getUUID()).ifPresent(p -> {
            com.cybersicilian.exile_commons.town.WorkerDay.practice(p, t.settlement.day, skill, xp);
            data.setDirty();
        }));
    }

    /** What payday means for a worker's day: work it, wait for the wage, or the job is over. */
    public enum Pay { WORK, UNPAID, LEFT }

    /** Preview new paid work only. An existing shift keeps running after its wage is paid. */
    public static boolean canWork(ServerLevel level, PathfinderMob mob) {
        return isTownsperson(mob) && Payroll.canWork(level, mob);
    }

    public static boolean onDayHire(ServerLevel level, PathfinderMob mob) {
        return isTownsperson(mob) && Payroll.contract(level, mob).isPresent();
    }

    /** A saved order names the player, but the service contract belongs to their current character. */
    public static boolean permitsOrder(ServerLevel level, PathfinderMob mob, @javax.annotation.Nullable UUID by) {
        if (!isTownsperson(mob)) return true;
        var hire = Payroll.contract(level, mob).orElse(null);
        if (hire == null) return true;
        var employer = Characters.awake(level.getServer(), hire.employer());
        return employer != null && employer.getUUID().equals(by);
    }

    /** Book the job first. Only someone without a town account may take an unpaid station. */
    public static boolean tryHire(ServerLevel level, PathfinderMob mob, BlockPos pay, UUID employer) {
        if (Payroll.hire(level, mob, pay, employer)) return true;
        return Payroll.canWork(level, mob) && person(level, mob).isEmpty();
    }

    /** Hires them in their town's books to work the station for {@code employer} (#690). */
    public static void hire(ServerLevel level, PathfinderMob mob, BlockPos station, UUID employer) {
        Payroll.hire(level, mob, station, employer);
    }

    public static void release(ServerLevel level, PathfinderMob mob) {
        Payroll.release(level, mob);
    }

    /**
     * Today's payday: work once paid; wait while unpaid; the job is over once they quit or the town let them go.
     * Someone no town has on its books works unpaid, since nobody could pay them.
     */
    public static Pay payday(ServerLevel level, PathfinderMob mob) {
        return switch (Payroll.payday(level, mob)) {
            case PAID, NOT_ON_BOOKS -> Pay.WORK;
            case UNPAID -> Pay.UNPAID;
            case QUIT, NOT_EMPLOYED -> Pay.LEFT;
        };
    }

    /**
     * Pays a squad soldier's day (#1049) through Commons' payroll: the station wage at the soldier's {@code rate},
     * from the squad's crate ({@code purse}) or, with none, the stores near {@code near}. True when paid or owed nothing.
     */
    public static boolean paySoldier(ServerLevel level, PathfinderMob mob, Optional<IItemHandler> purse, BlockPos near, int radius,
                                     double rate) {
        return Payroll.paySoldier(level, mob, purse.orElse(null), near, radius, rate);
    }

    private static Optional<Townsperson> person(ServerLevel level, PathfinderMob mob) {
        return residentTown(level, mob).flatMap(t -> t.settlement.person(mob.getUUID()));
    }
}
