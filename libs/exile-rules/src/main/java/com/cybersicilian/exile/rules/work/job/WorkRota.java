package com.cybersicilian.exile.rules.work.job;

import java.util.List;

/**
 * A short work queue for general labour. Finish already cut goods and paid-for work before opening a new cut.
 * A district is permission to gather one stack in reserve. Larger targets come only from live bills.
 */
public final class WorkRota {
    public static final int RESERVE = 64;

    /** A live supply journey, including the empty outward walk. Only a running job can defer stray recovery.
     * This is a query on the current task. Nothing about the trip is stored on the resident. */
    @FunctionalInterface
    public interface SupplyTrip {
        boolean onSupplyTrip();

        static boolean active(boolean running, SupplyTrip task) {
            return running && task != null && task.onSupplyTrip();
        }
    }

    public enum Duty {
        HAUL("", ""), BUILD("builder", ""), MAKE("mason", "make_building_goods"),
        FELL("woodcutter", "fell_woodlot"), DIG("miner", "dig_pit");

        public final String trade;
        public final String task;

        Duty(String trade, String task) {
            this.trade = trade;
            this.task = task;
        }

        public boolean allowed(JobBook book) {
            return (trade.isEmpty() || !book.closed(trade)) && (task.isEmpty() || !book.off(task));
        }
    }

    /** A lack is net of stock. One last tree or one mining trip can carry the stores past the target. */
    public record Demand(long held, long missing, boolean room) {
        public boolean gather() { return room && (missing > 0 || held < RESERVE); }
    }

    private WorkRota() {}

    /** Alternate equal choices so a single resident can start both supply chains. */
    public static List<Duty> order(Demand timber, Demand stone, boolean axeFirst) {
        boolean wood = timber.gather(), rock = stone.gather();
        if (wood && rock) {
            if ((timber.missing > 0) != (stone.missing > 0)) axeFirst = timber.missing > 0;
            return axeFirst ? List.of(Duty.HAUL, Duty.BUILD, Duty.MAKE, Duty.FELL, Duty.DIG)
                    : List.of(Duty.HAUL, Duty.BUILD, Duty.MAKE, Duty.DIG, Duty.FELL);
        }
        if (wood) return List.of(Duty.HAUL, Duty.BUILD, Duty.MAKE, Duty.FELL);
        if (rock) return List.of(Duty.HAUL, Duty.BUILD, Duty.MAKE, Duty.DIG);
        return List.of(Duty.HAUL, Duty.BUILD, Duty.MAKE);
    }
}
