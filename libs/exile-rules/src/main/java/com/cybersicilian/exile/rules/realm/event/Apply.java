package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.model.RealmState;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.List;

/** Rebuilds a season's outcome from its events: {@code fold(s, events).equals(next)} is the realm contract. */
public final class Apply {
    private Apply() {
    }

    public static RealmState fold(RealmState s, List<RealmEvent> events) {
        Ledger l = Ledger.of(s);
        for (RealmEvent e : events) l.apply(e);
        l.finish();
        return l.state();
    }

    /** The same event with a new salience (salience never changes state, so the fold is unaffected). */
    public static RealmEvent withSalience(RealmEvent e, int salience) {
        if (e.salience() == salience) return e;
        try {
            RecordComponent[] rc = e.getClass().getRecordComponents();
            Object[] args = new Object[rc.length];
            Class<?>[] types = new Class<?>[rc.length];
            for (int i = 0; i < rc.length; i++) {
                types[i] = rc[i].getType();
                args[i] = i == 0 ? e.head().withSalience(salience) : rc[i].getAccessor().invoke(e);
            }
            Constructor<?> ctor = e.getClass().getDeclaredConstructor(types);
            return (RealmEvent) ctor.newInstance(args);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("cannot copy " + e.getClass().getSimpleName(), ex);
        }
    }
}
