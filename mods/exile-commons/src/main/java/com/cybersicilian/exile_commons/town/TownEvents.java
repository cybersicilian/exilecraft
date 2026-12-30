package com.cybersicilian.exile_commons.town;

import java.util.List;
import com.cybersicilian.exile_commons.finance.Households;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What happens to a settlement's people, for other mods to hear (Exile Legends writes it into the Chronicle and
 * into memories). {@link Settlement#step} fires arrivals and the day; whoever removes a person fires
 * {@link #left} or {@link #died}.
 */
public final class TownEvents {
    /** Implement what you need; every method does nothing by default. */
    public interface Listener {
        default void households(Settlement town, Households budgets) {}
        default void arrived(Settlement town, Townsperson person) {
        }

        default void left(Settlement town, Townsperson person, String why) {
        }

        /** They set out to live in another town; {@link #left} follows when they get there. */
        default void setsOut(Settlement town, Townsperson person, Settlement to) {
        }

        default void died(Settlement town, Townsperson person, String how) {
        }

        /** After the town's daily step, with its report. */
        default void dayStepped(Settlement town, Settlement.DayReport report) {
        }
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private TownEvents() {
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    public static void households(Settlement town, Households budgets) {
        for (Listener listener : LISTENERS) listener.households(town, budgets);
    }

    public static void arrived(Settlement town, Townsperson person) {
        for (Listener l : LISTENERS) l.arrived(town, person);
    }

    public static void left(Settlement town, Townsperson person, String why) {
        for (Listener l : LISTENERS) l.left(town, person, why);
    }

    public static void setsOut(Settlement town, Townsperson person, Settlement to) {
        for (Listener l : LISTENERS) l.setsOut(town, person, to);
    }

    public static void died(Settlement town, Townsperson person, String how) {
        town.counterClosed.accept(person);
        for (Listener l : LISTENERS) l.died(town, person, how);
    }

    public static void dayStepped(Settlement town, Settlement.DayReport report) {
        for (Listener l : LISTENERS) l.dayStepped(town, report);
    }
}
