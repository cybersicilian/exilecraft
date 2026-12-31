package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile_core.automata.RouteRemote;
import com.projectreddog.minetorio.vehicle.SpidertronEntity;
import com.projectreddog.minetorio.vehicle.SpidertronRemoteItem;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.vehicle.SpidertronRemoteItem", remap = false)
public abstract class SpidertronOrdersMixin implements RouteRemote {
    @Shadow private static SpidertronEntity spidertron(ServerLevel level, ItemStack remote, Player player) {
        throw new AssertionError();
    }

    @Override public Map<String, Object> exile$route(ServerPlayer player, ItemStack remote, String expected,
                                                      String action, int x, int z) {
        var vehicle = spidertron(player.serverLevel(), remote, player);
        if (vehicle == null || !vehicle.isAlive()) return Map.of("error", "missing");
        String id = vehicle.getStringUUID();
        if (!action.equals("bind") && !id.equals(expected)) return Map.of("error", "denied");
        if (action.equals("bind")) return Map.of("key", id);
        if (!action.equals("status")) {
            if (vehicle.isVehicle()) return Map.of("error", "busy");
            SpidertronRemoteItem.fromMap(player, x, z, action.equals("waypoint"));
        }
        return Map.of("x", vehicle.getBlockX(), "z", vehicle.getBlockZ(), "waypoints", vehicle.waypoints().size(),
                "patrolling", vehicle.patrolling(), "following", vehicle.isFollowing());
    }
}
