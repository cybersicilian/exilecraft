package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * One mechanical stroke at one actual working part. The integration unit is
 * RPM-ticks (1,200 per turn). Neither wall-clock time nor nameplate speed buys
 * work. A ready head cannot accumulate a second stroke or donate its first.
 */
public record StrokeDrive(String key,BlockPos part,Direction outside,int turns,float stress) {
    public StrokeDrive {
        if (turns<=0 || turns>64 || !Float.isFinite(stress) || stress<=0) throw new IllegalArgumentException(key);
    }
    public BlockPos shaft() { return part.relative(outside); }
    private double target() { return 1200.0*turns; }
    private double stored(FormedMachine m) {
        double n=m.data().getDouble(key);
        return Double.isFinite(n)?Math.clamp(n,0,target()):0;
    }
    public float progress(FormedMachine m) { return (float)(stored(m)/target()); }
    public void release(FormedMachine m) { FormedStress.set(m.level(),shaft(),part,0); }

    private boolean live(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !level.hasChunkAt(part)
                || !level.shouldTickBlocksAt(part) || !level.hasChunkAt(shaft())
                || !level.shouldTickBlocksAt(shaft()) || FormedParts.loadedMaster(level,part).orElse(null)!=m)
            return false;
        float rpm=KineticSpeed.shaft(level,shaft(),outside.getOpposite(),false);
        return Float.isFinite(rpm) && Math.abs(rpm)>=16;
    }

    public boolean ready(FormedMachine m) {
        if (stored(m)<target() || !live(m)) return false;
        float rpm=KineticSpeed.at(m.level(),shaft());
        return Float.isFinite(rpm) && rpm>=16;
    }

    public boolean take(FormedMachine m) {
        if (!ready(m)) return false;
        m.data().remove(key);
        m.changed();
        return true;
    }

    public void tick(FormedMachine m,boolean engage) {
        double work=stored(m);
        if (!engage || work>=target() || !live(m)) { release(m); return; }
        // Declare load on the first tick. Settle only against the resulting network.
        if (FormedStress.at(m.level(),shaft(),part)!=stress) {
            FormedStress.set(m.level(),shaft(),part,stress);
            return;
        }
        float rpm=Math.abs(KineticSpeed.shaft(m.level(),shaft(),outside.getOpposite(),true));
        if (!Float.isFinite(rpm) || rpm<16) return;
        double next=Math.min(target(),work+rpm);
        m.data().putDouble(key,next);
        if (next>=target()) release(m);
        if (next>=target() || (int)(work*8/target())!=(int)(next*8/target())) m.changed();
        else if (m instanceof FormedMasterBlockEntity master) master.setChanged();
    }
}
