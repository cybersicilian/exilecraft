package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A clutch on the upper spindle. The bearing, gear train and all kinetic sources remain native. */
final class BasinDrive {
    static final String RPM="runner_rpm", ANGLE="runner_angle", SAMPLE="runner_sample";
    private static final String WORK="runner_work", RECIPE="runner_recipe", FEED="runner_feed";
    private static final double TURN=1200;
    private static final String AT="runner_at", COST="runner_cost";

    /** A stock packet between two heartbeats already includes the intervening
     * rotation. Interpolate from the measurement in that same packet. */
    static double coast(FormedMachine m,float partial) {
        var data=m.data();
        long at=data.getLong(data.contains(AT)?AT:SAMPLE);
        double dt=Math.clamp(m.level().getGameTime()-at+partial,0,10);
        double step=dt*data.getFloat(RPM);
        return Double.isFinite(step)?step:0;
    }

    static float travel(FormedMachine m,float partial) {
        var data=m.data();
        double cost=data.getDouble(COST);
        double work=data.getDouble(WORK);
        if (!(cost>0 && work>0 && Double.isFinite(cost) && Double.isFinite(work))) return 0;
        return (float)Math.min(1,(work+Math.abs(coast(m,partial)))/cost);
    }
    private BasinDrive() {}

    static BlockPos shaft(FormedMachine m) { return m.controllerPos().above(); }
    static float load(FormedMachine m) { return 4f*MillstoneBasin.rollers(m); }

    /** A cut-out stops at the first unavailable cell. Never visit an absent chunk. */
    @Nullable static BlockPos obstruction(FormedMachine m) {
        var level=m.level();
        for (var c:m.layout().cells()) {
            var p=m.worldPos(c);
            if (!level.hasChunkAt(p) || !level.shouldTickBlocksAt(p) ||
                    FormedParts.loadedMaster(level,p).orElse(null)!=m) return p;
        }
        for (var c:m.layout().requiredAir()) {
            var p=m.controllerPos().offset(c.dx(),c.dy(),c.dz());
            if (!level.hasChunkAt(p) || !level.shouldTickBlocksAt(p) || !level.isEmptyBlock(p)) return p;
        }
        return null;
    }

    static float speed(FormedMachine m, boolean loaded) {
        if (loaded && FormedStress.at(m.level(),shaft(m),m.controllerPos())!=load(m)) return 0;
        float rpm=KineticSpeed.shaft(m.level(),shaft(m),Direction.DOWN,loaded);
        return Float.isFinite(rpm) ? rpm : 0;
    }

    static void detach(FormedMachine m) {
        FormedStress.set(m.level(),shaft(m),m.controllerPos(),0);
        m.data().remove(RPM);
    }

    static void release(FormedMachine m) {
        FormedStress.set(m.level(),shaft(m),m.controllerPos(),0);
        indicate(m,0);
    }

    private static void indicate(FormedMachine m,float rpm) {
        var data=m.data();
        long now=m.level().getGameTime();
        if (rpm!=data.getFloat(RPM) || rpm!=0 && now-data.getLong(SAMPLE)>=10) {
            data.putFloat(RPM,rpm);
            data.putLong(SAMPLE,now);
            m.changed();
        } else if (rpm!=0 && m instanceof FormedMasterBlockEntity master) master.setChanged();
    }

    private static boolean same(FormedMachine m, BasinRecipes.Plan plan, ItemStack feed) {
        return plan.id().toString().equals(m.data().getString(RECIPE)) &&
                ItemStack.isSameItemSameComponents(feed,ItemStack.parseOptional(m.level().registryAccess(),m.data().getCompound(FEED)));
    }

    static double progress(FormedMachine m,BasinRecipes.Plan plan,ItemStack feed) {
        if (!same(m,plan,feed)) return 0;
        double n=m.data().getDouble(WORK);
        return Double.isFinite(n)?Math.clamp(n,0,plan.cost()):0;
    }

    static boolean charged(FormedMachine m,BasinRecipes.Plan plan,ItemStack feed) {
        return progress(m,plan,feed)>=plan.cost() && FormedStress.at(m.level(),shaft(m),m.controllerPos())==load(m)
                && speed(m,true)!=0 && obstruction(m)==null;
    }

    /** At most one paid batch. A blocked outlet keeps it, without earning more rotations. */
    static void debit(FormedMachine m) {
        m.data().remove(WORK);
        m.data().remove(COST);
        m.data().remove(RECIPE);
        m.data().remove(FEED);
    }

    /** Run only with real demand. Re-read actual speed after Create has settled the new load.
     * A slow direct drive is allowed; a stalled drive continues to present its load. */
    static boolean advance(FormedMachine m,BasinRecipes.Plan plan,ItemStack feed) {
        if (!(m.level() instanceof ServerLevel) || speed(m,false)==0 || obstruction(m)!=null) {
            release(m);
            return false;
        }
        if (FormedStress.at(m.level(),shaft(m),m.controllerPos())!=load(m)) {
            FormedStress.set(m.level(),shaft(m),m.controllerPos(),load(m));
            indicate(m,0);
            return false;
        }
        float rpm=speed(m,true);
        if (rpm==0) { indicate(m,0); return false; }
        var data=m.data();
        if (!same(m,plan,feed)) {
            debit(m);
            data.putString(RECIPE,plan.id().toString());
            data.put(FEED,feed.copyWithCount(1).save(m.level().registryAccess()));
        }
        double paid=data.getDouble(WORK);
        if (!Double.isFinite(paid) || paid<0) paid=0;
        double work=Math.min(plan.cost(),paid+Math.abs(rpm));
        data.putDouble(WORK,work);
        data.putDouble(COST,plan.cost());
        data.putLong(AT,m.level().getGameTime());
        // Signed display travel is independent of process credit and never integrates wall clock time.
        data.putDouble(ANGLE,(data.getDouble(ANGLE)+rpm)%TURN);
        indicate(m,rpm);
        return work>=plan.cost();
    }
}
