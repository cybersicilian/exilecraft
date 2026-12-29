package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import net.minecraft.core.GlobalPos;
import org.spongepowered.asm.mixin.Unique;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.progress.RailTowns;
import com.simibubi.create.content.trains.entity.Carriage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.create.ScheduleAuthor;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.station.GlobalStation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A Create train calling at a station tells {@link RailTowns} who rides it: when it leaves one (the station it stood at)
 * and when it arrives at the next. The riders are the players seated on its carriages' entities, in whatever
 * dimension each carriage is. Server only: the client's trains have no server. {@code require = 0}: a Create update
 * that renames these loses Commons' Towns by rail its trigger, nothing else (#907).
 */
@Mixin(value = Train.class, remap = false)
abstract class TrainTownRunMixin {
    @Shadow
    public ScheduleRuntime runtime;

    @ModifyReturnValue(method = "maxSpeed", at = @At("RETURN"), require = 1)
    private float exile$routeSpeed(float speed) {
        if (runtime == null || runtime.paused || runtime.completed
                || !(runtime.schedule instanceof ScheduleAuthor route) || route.exile$writer() == null) return speed;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return speed;
        ServerPlayer author = Characters.awake(server, route.exile$writer());
        return speed * (float) (1 + ExileSkills.bonus(author, "logistics.speed_trains_schedules"));
    }

    @Unique private GlobalPos exile$departure;

    @Shadow
    public List<Carriage> carriages;

    @Shadow
    public abstract GlobalStation getCurrentStation();

    @Inject(method = "leaveStation", at = @At("HEAD"), require = 0)
    private void exile$leaving(CallbackInfo ci) {
        GlobalStation from = getCurrentStation();
        exile$departure = from != null && runtime != null && runtime.getSchedule() != null && !runtime.paused
                ? GlobalPos.of(from.getBlockEntityDimension(), from.getBlockEntityPos()) : null;
        exile$call(from, false);
    }

    @Inject(method = "arriveAt", at = @At("TAIL"), require = 0)
    private void exile$arrived(GlobalStation station, CallbackInfo ci) {
        boolean scheduled = exile$departure != null && station != null && runtime != null
                && runtime.getSchedule() != null && !runtime.paused
                && !exile$departure.equals(GlobalPos.of(station.getBlockEntityDimension(), station.getBlockEntityPos()));
        exile$departure = null;
        exile$call(station, scheduled);
    }

    private void exile$call(GlobalStation station, boolean scheduled) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (station == null || server == null || !server.isSameThread()) return;
        ServerLevel level = server.getLevel(station.getBlockEntityDimension());
        if (level == null) return;
        List<ServerPlayer> aboard = new ArrayList<>();
        for (Carriage carriage : carriages) {
            carriage.forEachPresentEntity(entity -> {
                for (Entity rider : entity.getPassengers()) if (rider instanceof ServerPlayer p) aboard.add(p);
            });
        }
        if (scheduled) {
            WorkEvidence.nearby(level, station.getBlockEntityPos(), "scheduled_train");
            for (var rider : aboard) WorkEvidence.credit(rider, "scheduled_train");
        }
        if (!aboard.isEmpty()) RailTowns.call(level, station.getBlockEntityPos(), aboard);
    }
}
