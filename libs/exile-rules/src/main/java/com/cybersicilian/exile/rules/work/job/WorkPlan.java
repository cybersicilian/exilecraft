package com.cybersicilian.exile.rules.work.job;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Personal preferences order work already allowed by the town. Equal choices retain the scheduler's order.
 * Each assignment has two fixed bits. Zero is the old, unrestricted work plan. */
public record WorkPlan(int bits) {
    public enum Work {
        HAUL(0), BUILD(2), MAKE(4), FELL(6), DIG(8), FARM(10), TRADE(12);

        private final int shift;
        Work(int shift) { this.shift = shift; }
        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** Representative skill in the priority grid. Each real goal still trains its own skill. */
        public String skill(String trade) {
            return switch (this) {
                case HAUL -> "agility";
                case BUILD, MAKE -> "construction";
                case FELL -> "logging";
                case DIG -> "mining";
                case FARM -> "farming";
                case TRADE -> trade;
            };
        }

        public static java.util.Optional<Work> byId(String id) {
            for (var item : values()) if (item.id().equals(id)) return java.util.Optional.of(item);
            return java.util.Optional.empty();
        }

        public static Work forDuty(WorkRota.Duty duty) {
            return switch (duty) {
                case HAUL -> HAUL;
                case BUILD -> BUILD;
                case MAKE -> MAKE;
                case FELL -> FELL;
                case DIG -> DIG;
            };
        }

        public static Work forGround(DistrictKind kind) {
            return switch (kind) {
                case MINE -> DIG;
                case WOODLOT -> FELL;
                case FIELD, GARDEN, PASTURE, FISHERY, HUNTING_GROUND -> FARM;
                case ROAD -> BUILD;
                case STOCKPILE -> HAUL;
                default -> TRADE;
            };
        }

        public static Work forGoal(WorkGoal g) {
            if (g.handler().equals(WorkGoal.BUILD_CRAFT)) return MAKE;
            if (g.handler().equals(WorkGoal.CART)) return HAUL;
            return g.districtKind().map(Work::forGround).orElse(TRADE);
        }
    }

    public static final WorkPlan DEFAULT = new WorkPlan(0);
    private static final WorkPriority[] RANKS = WorkPriority.values();
    public static final int MASK = (1 << 14) - 1;
    public WorkPlan { bits &= MASK; }

    public WorkPriority rank(Work job) { return RANKS[(bits >>> job.shift) & 3]; }
    public boolean allows(Work job) { return rank(job) != WorkPriority.OFF; }
    public WorkPlan with(Work job, WorkPriority rank) {
        return new WorkPlan((bits & ~(3 << job.shift)) | (rank.ordinal() << job.shift));
    }

    /** A preference never turns a leisure visit into a replacement for work. */
    private <T> List<T> ordered(List<T> options, Function<T, Work> type) {
        if (bits == 0 || options.isEmpty()) return options;
        return options.stream()
                .filter(s -> type.apply(s) == null || allows(type.apply(s)))
                .sorted(Comparator.comparingInt(s -> type.apply(s) == null ? 4 : rank(type.apply(s)).number))
                .toList();
    }

    public List<WorkRota.Duty> shifts(List<WorkRota.Duty> options) {
        return ordered(options, Work::forDuty);
    }

    public List<WorkGoal> goals(List<WorkGoal> options) {
        return ordered(options, g -> g.leisure() ? null : Work.forGoal(g));
    }
}
