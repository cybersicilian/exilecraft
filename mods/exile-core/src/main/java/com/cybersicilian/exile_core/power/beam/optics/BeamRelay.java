package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** The fork owns mirror traversal and machine delivery. Core also runs in worlds without Oritech. */
final class BeamRelay {
    private BeamRelay() {}
    private static Method trace, power;
    static float damage;

    static void hook() {
        if (!ModList.get().isLoaded("oritech")) return;
        try {
            var api = Class.forName("rearth.oritech.api.laser.BeamRelays");
            var receiver = Class.forName(api.getName() + "$Receiver");
            var register = api.getMethod("register", Block.class, receiver);
            trace = api.getMethod("trace", ServerLevel.class, BlockPos.class, Direction.class, int.class, int.class, List.class);
            power = api.getMethod("power", ServerLevel.class, BlockPos.class, long.class, BlockPos.class);
            damage = (float)api.getMethod("damage").invoke(null);
            Object bridge = Proxy.newProxyInstance(receiver.getClassLoader(), new Class<?>[]{receiver}, BeamRelay::receive);
            for (var block : Optics.DEVICES.values()) register.invoke(null, block.get(), bridge);
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.error("Laser optics require the Exilecraft Oritech fork", e);
        }
    }

    private static Object receive(Object proxy, Method method, Object[] args) {
        switch (method.getName()) {
            case "hashCode": return System.identityHashCode(proxy);
            case "equals": return proxy == args[0];
            case "toString": return "Exilecraft laser optics";
            case "receive":
                BeamRouter.enqueue((ServerLevel)args[0], (BlockPos)args[1], (Direction)args[2], (long)args[3],
                        (BlockPos)args[4], (int)args[5], (int)args[6]);
                return null;
            default: throw new UnsupportedOperationException(method.getName());
        }
    }

    static BlockPos trace(ServerLevel level, BlockPos from, Direction face, int range, int hops, List<Vec3> points) {
        try {
            return (BlockPos)trace.invoke(null, level, from, face, range, hops, points);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tracing an optical pulse", e);
        }
    }

    static void power(ServerLevel level, BlockPos target, long units, BlockPos source) {
        try {
            power.invoke(null, level, target, units, source);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Delivering an optical pulse", e);
        }
    }
}
