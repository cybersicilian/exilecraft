package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/**
 * Roles' view of Exile Commons, called only once {@code ModList} says it is loaded: jobs, homes and towns, and for a
 * station worker its trade's skill and level, the day's work phase and the training its work gives.
 */
public final class CommonsRoles {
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

    /** The centre of the town {@code pos} is in, if any. */
    public static Optional<BlockPos> townCenter(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).map(t -> t.center);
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

    /** Their level in a skill (1 for anyone the town's books don't know). */
    public static int level(ServerLevel level, PathfinderMob mob, String skill) {
        return person(level, mob).map(p -> p.level(skill)).orElse(1);
    }

    /** True in their day plan's work phase; anyone without a day plan (no home yet) works whenever. */
    public static boolean workPhase(ServerLevel level, PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t) || t.home() == null) return true;
        return DayPlan.at(level.getDayTime(), DayPlan.offset(t.getUUID())) == DayPlan.Phase.WORK;
    }

    /** Trains a skill for them: station work earns profession XP, as a day's trade does. */
    public static void train(ServerLevel level, PathfinderMob mob, String skill, long xp) {
        SettlementData data = SettlementData.get(level.getServer());
        person(level, mob).ifPresent(p -> {
            p.addXp(skill, xp);
            data.setDirty();
        });
    }

    private static Optional<Townsperson> person(ServerLevel level, PathfinderMob mob) {
        for (SettlementData.Town town : SettlementData.get(level.getServer()).towns()) {
            Optional<Townsperson> p = town.settlement.person(mob.getUUID());
            if (p.isPresent()) return p;
        }
        return Optional.empty();
    }
}
