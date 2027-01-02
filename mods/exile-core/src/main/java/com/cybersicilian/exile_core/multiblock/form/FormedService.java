package com.cybersicilian.exile_core.multiblock.form;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** A companion may equip a formed machine without replacing its feed, recovery or panel behaviour.
 * Services own only their namespaced state. A shaft pays either the service or the ordinary stroke. */
public interface FormedService {
    static void register(ResourceLocation definition, FormedService service) {
        if (Registry.SERVICES.putIfAbsent(definition, service) != null)
            throw new IllegalStateException("Duplicate formed service for " + definition);
    }

    static Optional<FormedService> of(FormedMasterBlockEntity master) {
        return Optional.ofNullable(Registry.SERVICES.get(master.definition()));
    }

    /** The normal hand-process checks also govern a remote shaft. Never drive another service recursively. */
    static boolean canDrive(FormedMasterBlockEntity target) {
        return !target.frameOffsets().isEmpty() && of(target).isEmpty() && FormBehaviours.of(target.definition()).orElse(null) instanceof HandProcess job
                && job.designSupportsCrank(target) && job.result() instanceof HandProcess.Product;
    }

    static int drive(FormedMasterBlockEntity target, int rpmTicks) {
        if (!canDrive(target) || !(target.level() instanceof net.minecraft.server.level.ServerLevel level)
                || !(FormBehaviours.of(target.definition()).orElse(null) instanceof HandProcess job)) return 0;
        return job.rotate(target, level, rpmTicks);
    }

    default void tick(FormedMasterBlockEntity master) {}
    default void remove(FormedMasterBlockEntity master) {}
    default boolean wantsRotation(FormedMasterBlockEntity master) { return false; }
    /** Stress per RPM to declare before the network settles. */
    default int rotationLoad(FormedMasterBlockEntity master, net.minecraft.core.BlockPos shaft, net.minecraft.core.BlockPos source, int rpm) {
        return com.cybersicilian.exile.rules.units.RotaryDrive.DIRECT.load;
    }
    default int wind(FormedMasterBlockEntity master, int rpm, int load) { return wind(master, rpm); }
    default int wind(FormedMasterBlockEntity master, int rpm) { return 0; }

    final class Registry {
        private static final Map<ResourceLocation, FormedService> SERVICES = new ConcurrentHashMap<>();
        private Registry() {}
    }
}
