package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

/** An expedition follows loaded ground in short legs, just like a resident moving towns. */
public final class GuardMarch extends Goal {
    private final TownspersonEntity guard;
    private BlockPos camp;
    private long until;
    private long leave;
    private boolean returning;
    private int retry;

    public GuardMarch(TownspersonEntity guard) {
        this.guard = guard;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    public boolean active() {
        return camp != null && guard.home()!=null && guard.isGuard() && !guard.isSleeping()
                && guard.level().getGameTime()<until;
    }

    public boolean defending(BlockPos target) {
        return active() && !returning && distance(guard.blockPosition(),camp)<24 && distance(target,camp)<18;
    }

    public boolean startFor(BlockPos at) {
        if (active() || guard.home()==null || !guard.isGuard()) return false;
        camp = at.immutable();
        until = guard.level().getGameTime()+12000;
        returning = false;
        leave = 0;
        retry = 0;
        return true;
    }

    private static double distance(BlockPos from,BlockPos to) {
        return Math.hypot(to.getX()-from.getX(),to.getZ()-from.getZ());
    }

    @Override public boolean canUse() { return active() && guard.getTarget()==null; }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void stop() { guard.getNavigation().stop(); }

    @Override public void tick() {
        if (!(guard.level() instanceof ServerLevel level) || !active() || --retry>0) return;
        retry = 20;
        var from = guard.blockPosition();
        long now = level.getGameTime();
        if (!returning && distance(from,camp)<=6) {
            if (leave==0) leave=now+400;
            if (now<leave) return;
            returning=true;
        }
        BlockPos to = returning ? guard.home() : camp;
        double range = distance(from,to);
        if (returning && range<=8) {
            camp=null;
            return;
        }
        if (!guard.getNavigation().isDone()) return;
        double scale = Math.min(1,12/Math.max(1,range));
        int x=from.getX()+(int)Math.round((to.getX()-from.getX())*scale);
        int z=from.getZ()+(int)Math.round((to.getZ()-from.getZ())*scale);
        if (!level.hasChunkAt(new BlockPos(x,from.getY(),z))) return;
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        guard.getNavigation().moveTo(x+.5,y,z+.5,.8);
    }

    public void save(CompoundTag tag) {
        if (!active()) return;
        tag.putLong("CampReport",camp.asLong());
        tag.putLong("MarchEnd",until);
        tag.putLong("CampLeave",leave);
        tag.putBoolean("MarchBack",returning);
    }

    public void load(CompoundTag tag) {
        camp=tag.contains("CampReport") ? BlockPos.of(tag.getLong("CampReport")) : null;
        until=tag.getLong("MarchEnd");
        leave=tag.getLong("CampLeave");
        returning=tag.getBoolean("MarchBack");
    }
}
