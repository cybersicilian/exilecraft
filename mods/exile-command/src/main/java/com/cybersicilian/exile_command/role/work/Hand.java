package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * The one worker loop (#2490 M6, docs/station-work.md § The one worker loop). A townsperson who works, hired or not,
 * runs this, which picks the work in one order: the town's duty first ({@code RoleGoal}: shelter, the alarm), then the
 * district they were hired onto, then the station they were hired at, then their own trade's district, then a station
 * of their own trade (#2467). Only when none is worked does the trade keep its abstract daily figure ({@link RealWork}).
 * The district and station work themselves stay {@link DistrictHand} and {@link StationHand}; this only chooses.
 */
public final class Hand extends Work {
    private final DistrictHand district;
    private final StationHand station;
    private Work active;

    public Hand(PathfinderMob mob) {
        super(mob);
        district = new DistrictHand(mob);
        station = new StationHand(mob);
        active = station;
    }

    @Override
    public void duty(Alarm.Duty duty) {
        super.duty(duty);
        district.duty(duty);
        station.duty(duty);
    }

    @Override
    public boolean find() {
        ServerLevel level = (ServerLevel) mob.level();
        boolean districts = ModList.get().isLoaded("exile_commons");
        if (districts && district.hiredOn(level).isPresent()) return pick(district);
        if (Roles.station(mob).isPresent()) return pick(station);
        if (districts && pick(district)) return true;
        return pick(station);
    }

    private boolean pick(Work w) {
        active = w;
        return w.find();
    }

    @Override
    public boolean tick() {
        return active.tick();
    }

    @Override
    public void stop() {
        active.stop();
    }

    @Override
    public void gaveUp() {
        active.gaveUp();
    }

    @Override
    public Task task() {
        return active.task();
    }

    @Override
    public Task idleTask() {
        return active.idleTask();
    }
}
