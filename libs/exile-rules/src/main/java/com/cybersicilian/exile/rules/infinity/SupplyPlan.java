package com.cybersicilian.exile.rules.infinity;

import java.util.EnumSet;
import java.util.Set;

/** A wing draws the services of its own process plus containment. Every service is paid once per pulse. */
public final class SupplyPlan {
    public enum Service {
        CONTAINMENT("deep_silence", "minecraft:amethyst_shard"),
        ROTATION("infinite_coupling", "createaddition:copper_spool"),
        COOLING("winterheart", "minecraft:blue_ice"),
        AIR("atmospheric_engine", "minecraft:glass_bottle"),
        HEAT("eternal_hearth", "minecraft:charcoal"),
        SEAM("world_seam", "minecraft:ender_pearl"),
        RECORD("iteration_engine", "minecraft:paper");

        public final String machine;
        public final String medium;

        Service(String machine, String medium) {
            this.machine = machine;
            this.medium = medium;
        }
    }

    public enum Wing {
        WEATHER(Service.AIR), DAYLIGHT(Service.HEAT), GRAVITY(Service.ROTATION),
        TIME(Service.COOLING, Service.RECORD), MINERALS(Service.HEAT),
        ECOLOGY(Service.AIR), RESTORATION(Service.RECORD), SEAM(Service.SEAM);

        private final Set<Service> needs;
        Wing(Service... needs) { this.needs = Set.of(needs); }
    }

    private SupplyPlan() {}

    public static Set<Service> required(Set<Wing> wings) {
        var result = EnumSet.noneOf(Service.class);
        if (!wings.isEmpty()) result.add(Service.CONTAINMENT);
        for (Wing wing : wings) result.addAll(wing.needs);
        if (wings.contains(Wing.DAYLIGHT) && wings.contains(Wing.WEATHER)) result.add(Service.COOLING);
        if (wings.contains(Wing.GRAVITY) && wings.contains(Wing.SEAM)) result.add(Service.ROTATION);
        return result;
    }

    /** One cartridge supplies twenty units. Additional wings and cross-loads spend it faster. */
    public static int flow(Service service, Set<Wing> wings) {
        return cost(service, wings) / 1_000 - 1;
    }

    public static int cost(Service service, Set<Wing> wings) {
        int amount = 2_000;
        for (var wing : wings) if (wing.needs.contains(service)) amount += 1_000;
        if (service == Service.COOLING && wings.contains(Wing.DAYLIGHT) && wings.contains(Wing.WEATHER))
            amount += 2_000;
        if (service == Service.ROTATION && wings.contains(Wing.GRAVITY) && wings.contains(Wing.SEAM))
            amount += 2_000;
        return amount;
    }
}
