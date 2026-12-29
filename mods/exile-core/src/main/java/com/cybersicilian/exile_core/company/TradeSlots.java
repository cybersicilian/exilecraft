package com.cybersicilian.exile_core.company;

import java.util.function.IntPredicate;

/** Stages one stack into a detached inventory, respecting open slots and both stack limits. */
final class TradeSlots {
    interface Stacks<T> {
        T copy(T stack);
        T copyWithCount(T stack, int count);
        boolean empty(T stack);
        boolean same(T a, T b);
        int count(T stack);
        int limit(T stack);
        void grow(T stack, int count);
        void shrink(T stack, int count);
    }
    private TradeSlots() {}
    static <T> boolean add(T[] items, T offered, IntPredicate open, int maxStack, Stacks<T> ops) {
        T left = ops.copy(offered);
        for (int pass = 0; pass < 2 && !ops.empty(left); pass++) {
            for (int i = 0; i < items.length && !ops.empty(left); i++) {
                if (!open.test(i)) continue;
                T current = items[i];
                if (pass == 0 && (ops.empty(current) || !ops.same(current, left))) continue;
                if (pass == 1 && !ops.empty(current)) continue;
                int capacity = Math.min(ops.limit(left), maxStack) - (ops.empty(current) ? 0 : ops.count(current));
                int count = Math.min(ops.count(left), Math.max(0, capacity));
                if (count == 0) continue;
                if (ops.empty(current)) items[i] = ops.copyWithCount(left, count);
                else ops.grow(current, count);
                ops.shrink(left, count);
            }
        }
        return ops.empty(left);
    }
}
