package com.cybersicilian.exile_core.power.quantum;

import com.cybersicilian.exile.rules.power.BeamPool;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One network per server, shared by all its levels. Only loaded controllers join it. */
final class QuantumGrid {
    private static final Map<MinecraftServer, QuantumGrid> SERVERS = new HashMap<>();
    private static Method emit;
    private final Map<String, Channel> channels = new HashMap<>();
    private boolean distributing;

    private static final class Channel {
        final LinkedHashSet<IlluminatorEntity> inputs = new LinkedHashSet<>();
        final LinkedHashSet<IlluminatorEntity> outputs = new LinkedHashSet<>();
        final BeamPool<IlluminatorEntity> pool = new BeamPool<>();
    }

    static boolean available() { return emit != null; }

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            QuantumGrid grid = SERVERS.get(event.getServer());
            if (grid != null) grid.flush();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> SERVERS.remove(event.getServer()));
    }

    static void hook() {
        try {
            Method outlet = Class.forName("rearth.oritech.api.laser.BeamOutlet").getMethod(
                    "emit", ServerLevel.class, BlockPos.class, Direction.class, long.class);
            if (BeamCharge.registerSink(QuantumIlluminator.BLOCK.get(), (be, power) ->
                    be instanceof IlluminatorEntity end ? end.receive(power) : 0)) emit = outlet;
        } catch (ReflectiveOperationException ex) {
            ExileCore.LOGGER.info("Quantum Illuminator requires the Exilecraft Oritech fork");
        }
    }

    static QuantumGrid of(ServerLevel level) {
        return SERVERS.computeIfAbsent(level.getServer(), server -> new QuantumGrid());
    }

    void join(IlluminatorEntity end) {
        if (end.address().isEmpty()) return;
        Channel channel = channels.computeIfAbsent(end.address(), key -> new Channel());
        (end.output() ? channel.outputs : channel.inputs).add(end);
    }

    void leave(IlluminatorEntity end) {
        Channel channel = channels.get(end.address());
        if (channel == null) return;
        channel.outputs.remove(end);
        channel.inputs.remove(end);
        channel.pool.withdraw(end);
        if (channel.inputs.isEmpty() && channel.outputs.isEmpty()) channels.remove(end.address());
    }

    int peers(IlluminatorEntity end) {
        Channel channel = channels.get(end.address());
        if (channel == null) return 0;
        return (int) (end.output() ? channel.inputs : channel.outputs).stream()
                .filter(IlluminatorEntity::online).count();
    }

    long offer(IlluminatorEntity end, long power) {
        // A beam ending on another prism cannot feed itself or cascade across addresses.
        if (!available() || distributing || end.output() || !end.online()) return 0;
        Channel channel = channels.get(end.address());
        if (channel == null || !channel.inputs.contains(end)
                || channel.outputs.stream().noneMatch(IlluminatorEntity::online)) return 0;
        if (!channel.pool.offer(end, power)) return 0;
        end.light(power);
        return power;
    }

    private void flush() {
        distributing = true;
        try {
            for (Channel channel : channels.values()) {
                if (channel.pool.isEmpty()) continue;
                for (IlluminatorEntity input : channel.inputs)
                    if (!input.online()) channel.pool.withdraw(input);
                channel.pool.distribute(channel.outputs.stream().filter(IlluminatorEntity::online).toList(),
                        QuantumGrid::fire);
            }
        } finally {
            distributing = false;
        }
    }

    private static void fire(IlluminatorEntity output, long power) {
        try {
            emit.invoke(null, output.getLevel(), output.getBlockPos(), output.facing(), power);
            output.light(power);
        } catch (ReflectiveOperationException ex) {
            ExileCore.LOGGER.error("Quantum beam failed at {}", output.getBlockPos(), ex);
        }
    }
}
