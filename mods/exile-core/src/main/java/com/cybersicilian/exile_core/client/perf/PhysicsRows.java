package com.cybersicilian.exile_core.client.perf;

import java.lang.ref.WeakReference;

/** Immutable updates to short rows. Share only identical references and never pin old rule data. */
public final class PhysicsRows {
    private static final ThreadLocal<PhysicsRows> LOCAL = ThreadLocal.withInitial(PhysicsRows::new);
    @SuppressWarnings("unchecked")
    private final WeakReference<Object[]>[] rows = (WeakReference<Object[]>[]) new WeakReference<?>[16];

    private PhysicsRows() {}

    public static Object[] updated(Object[] prior, int slot, Object value) {
        if (prior[slot] == value) return prior;
        // Sable visits groups of similar states. Compare before copying, newest results first.
        var rows = LOCAL.get().rows;
        for (int i = 0; i < rows.length; i++) {
            var ref = rows[i];
            if (ref == null) break;
            var row = ref.get();
            if (row == null || row.length != prior.length || row[slot] != value) continue;
            if (!matchesOtherSlots(row, prior, slot)) continue;
            rows[i] = rows[0];
            rows[0] = ref;
            return row;
        }
        var result = prior.clone();
        result[slot] = value;
        System.arraycopy(rows, 0, rows, 1, rows.length - 1);
        rows[0] = new WeakReference<>(result);
        return result;
    }

    private static boolean matchesOtherSlots(Object[] row, Object[] prior, int slot) {
        for (int i = 0; i < row.length; i++) if (i != slot && row[i] != prior[i]) return false;
        return true;
    }
}
