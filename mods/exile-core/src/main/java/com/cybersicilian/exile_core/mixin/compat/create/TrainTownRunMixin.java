package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.progress.RailTowns;
import com.simibubi.create.content.trains.entity.Carriage;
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
    public List<Carriage> carriages;

    @Shadow
    public abstract GlobalStation getCurrentStation();

    @Inject(method = "leaveStation", at = @At("HEAD"), require = 0)
    private void exile$leaving(CallbackInfo ci) {
        exile$call(getCurrentStation());
    }

    @Inject(method = "arriveAt", at = @At("TAIL"), require = 0)
    private void exile$arrived(GlobalStation station, CallbackInfo ci) {
        exile$call(station);
    }

    private void exile$call(GlobalStation station) {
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
        if (!aboard.isEmpty()) RailTowns.call(level, station.getBlockEntityPos(), aboard);
    }
}
