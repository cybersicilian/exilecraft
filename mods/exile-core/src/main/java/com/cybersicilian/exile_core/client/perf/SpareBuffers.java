package com.cybersicilian.exile_core.client.perf;

import java.util.function.Consumer;
import java.util.function.ToLongFunction;

/** Trim a sparse free list, retaining small entries that can satisfy common requests.
 * The owning render thread is the only reader or writer. Never applied to in-use allocations. */
public final class SpareBuffers {
    private SpareBuffers() {}

    public static <T> int trim(T[] free, long budget, ToLongFunction<T> size, Consumer<T> release) {
        long bytes = 0;
        int count = 0;
        for (T item : free) {
            if (item == null) continue;
            bytes += size.applyAsLong(item);
            count++;
        }
        while (count > 0 && (budget == 0 || bytes > budget)) {
            int largest = -1;
            long maximum = -1;
            for (int i = 0; i < free.length; i++) {
                if (free[i] == null) continue;
                long length = size.applyAsLong(free[i]);
                if (length > maximum) {
                    largest = i;
                    maximum = length;
                }
            }
            T item = free[largest];
            free[largest] = null;
            bytes -= maximum;
            count--;
            release.accept(item);
        }
        return count;
    }
}
