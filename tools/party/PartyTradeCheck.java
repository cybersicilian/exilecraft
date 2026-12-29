package com.cybersicilian.exile_core.company;

import java.util.Random;

/** Offline exercise of the same staging algorithm used for Minecraft items, without starting a game. */
public final class PartyTradeCheck {
    private static final class Stack {
        final int kind, limit;
        int count;
        Stack(int kind, int count, int limit) { this.kind = kind; this.count = count; this.limit = limit; }
    }
    private static final TradeSlots.Stacks<Stack> OPS = new TradeSlots.Stacks<>() {
        public Stack copy(Stack s) { return new Stack(s.kind, s.count, s.limit); }
        public Stack copyWithCount(Stack s, int n) { return new Stack(s.kind, n, s.limit); }
        public boolean empty(Stack s) { return s.count == 0; }
        public boolean same(Stack a, Stack b) { return a.kind == b.kind; }
        public int count(Stack s) { return s.count; }
        public int limit(Stack s) { return s.limit; }
        public void grow(Stack s, int n) { s.count += n; }
        public void shrink(Stack s, int n) { s.count -= n; }
    };
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        Random random = new Random(3801);
        for (int trial = 0; trial < 10000; trial++) {
            Stack[] slots = new Stack[36];
            boolean[] open = new boolean[36];
            int[] before = new int[36], kind = new int[36];
            int cap = 1 + random.nextInt(64), wanted = random.nextInt(65), room = 0, total = 0;
            for (int i = 0; i < slots.length; i++) {
                open[i] = random.nextBoolean();
                int n = random.nextInt(cap + 1), k = random.nextBoolean() ? 1 : 2;
                slots[i] = new Stack(k, n, cap);
                before[i] = n; kind[i] = k;
                total += n;
                if (open[i] && (n == 0 || k == 1)) room += cap - n;
            }
            Stack offer = new Stack(1, wanted, 64);
            boolean fits = TradeSlots.add(slots, offer, i -> open[i], cap, OPS);
            check(fits == (room >= wanted), "fit decision at " + trial);
            int after = 0;
            for (int i = 0; i < slots.length; i++) {
                after += slots[i].count;
                check(slots[i].count <= cap, "stack cap");
                if (!open[i] || (before[i] > 0 && kind[i] != 1))
                    check(slots[i].count == before[i] && slots[i].kind == kind[i], "untouched slot");
            }
            check(after - total == Math.min(room, wanted), "staged item count");
            check(offer.count == wanted, "original offer changed");
        }
        System.out.println("TradeSlots: 10,000 randomized capacity, identity and lock cases passed");
    }
}
