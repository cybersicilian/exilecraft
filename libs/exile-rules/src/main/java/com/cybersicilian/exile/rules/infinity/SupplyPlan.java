package com.cybersicilian.exile.rules.infinity;

import java.util.EnumSet;
import java.util.Set;

/** A wing draws the services of its own process plus containment. Every service is paid once per pulse. */
public final class SupplyPlan {
    public enum Service {
        CONTAINMENT("deep_silence"), ROTATION("infinite_coupling"), COOLING("winterheart"),
        AIR("atmospheric_engine"), HEAT("eternal_hearth"), SEAM("world_seam"), RECORD("iteration_engine");

        public final String machine;

        Service(String machine) { this.machine = machine; }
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
