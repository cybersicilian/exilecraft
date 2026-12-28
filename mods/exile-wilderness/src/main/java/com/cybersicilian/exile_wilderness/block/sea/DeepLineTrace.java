package com.cybersicilian.exile_wilderness.block.sea;

import java.util.function.IntFunction;

/** A bounded vertical line reads every block in order and never skips an unknown or solid cell. */
public final class DeepLineTrace {
    public enum Cell { WATER, SOLID, UNLOADED }
    public record Result(int lastWater, Cell stop) {}

    private DeepLineTrace() {}

    public static Result scan(int start, int end, IntFunction<Cell> read) {
        if (end > start) throw new IllegalArgumentException("line must go down");
        int last = start + 1;
        for (int y = start; y >= end; y--) {
            Cell cell = read.apply(y);
            if (cell != Cell.WATER) return new Result(last, cell);
            last = y;
        }
        return new Result(last, Cell.WATER);
    }
}
