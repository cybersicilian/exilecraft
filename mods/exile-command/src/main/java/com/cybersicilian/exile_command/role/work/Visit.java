package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import java.util.Comparator;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A leisure goal (#2508, Millénaire's visit goals): in the work phase, a townsperson with no work to hand walks to a
 * place and lingers there a while, looking about, before the loop looks for work again. The goal's place is
 * {@code town} (the town's centre), {@code home}, or {@code district:<kind>} (the nearest district of that kind, to
 * watch it worked). Work interrupts it as soon as some turns up ({@link Hand}).
 */
final class Visit extends Work {
    /** Visitors spread over this many blocks around the place, so a crowd doesn't stand on one block. */
    static final int SPREAD = 3;

    @Nullable private WorkGoal goal;
    @Nullable private BlockPos to;
    private int left;

    Visit(PathfinderMob mob) {
        super(mob);
    }

    void use(WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    @Override
    public boolean find() {
        if (goal == null || !net.neoforged.fml.ModList.get().isLoaded("exile_commons")) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        to = place(level, goal.place()).map(p -> spread(level, p)).orElse(null);
        left = goal.lingerTicks();
        stuckAfter(goal.stuckTicks());
        return to != null;
    }

    private Optional<BlockPos> place(ServerLevel level, String place) {
        if (place.equals("town")) return CommonsRoles.townCenter(level, mob.blockPosition());
        if (place.equals("home")) return CommonsRoles.home(mob);
        if (!place.startsWith("district:")) return Optional.empty();
        return DistrictKind.of(place.substring("district:".length())).flatMap(k -> CommonsDistricts.all(level, mob.blockPosition(), k)
                .stream().map(d -> d.cells.middle())
                .min(Comparator.comparingDouble(m -> mob.distanceToSqr(m[0] + 0.5, mob.getY(), m[1] + 0.5)))
                .map(m -> new BlockPos(m[0], 0, m[1])));
    }

    private BlockPos spread(ServerLevel level, BlockPos p) {
        int x = p.getX() + mob.getRandom().nextInt(2 * SPREAD + 1) - SPREAD;
        int z = p.getZ() + mob.getRandom().nextInt(2 * SPREAD + 1) - SPREAD;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (goal == null || to == null || !CommonsRoles.workPhase(level, mob)) return false;
        if (!walk(to, goal.range())) return !lost();
        if (mob.getRandom().nextInt(40) == 0) {      // look about, as someone idling does
            mob.getLookControl().setLookAt(mob.getX() + mob.getRandom().nextGaussian() * 4, mob.getEyeY(),
                    mob.getZ() + mob.getRandom().nextGaussian() * 4);
        }
        return --left > 0;
    }

    @Override
    public void stop() {
        super.stop();
        to = null;
    }

    @Override
    public Task task() {
        return Task.VISITING;
    }
}
