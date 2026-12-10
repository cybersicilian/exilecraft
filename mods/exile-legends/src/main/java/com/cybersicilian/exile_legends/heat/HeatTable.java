package com.cybersicilian.exile_legends.heat;

import java.util.List;
import java.util.function.Predicate;

/**
 * The material table for heat (data/exile_legends/legends/heat/materials.json, which a data pack can replace): rows
 * of a block id or {@code #tag}, each with an ignition and a melting point in degrees C ({@link Double#NaN} = never).
 * The first row that matches a block wins. No Minecraft types. Materials as data (#52) closed without block heat
 * points, so this file is the table; a later one only has to hand {@code HeatEvents.install} a lookup.
 */
public final class HeatTable {
    public static final double NEVER = Double.NaN;

    public record Material(String match, double igniteC, double meltC) {
        /** A row that nothing affects (Foundry stone). */
        public static Material never(String match) { return new Material(match, NEVER, NEVER); }

        public boolean never() { return Double.isNaN(igniteC) && Double.isNaN(meltC); }

        public boolean ignitesAt(double c) { return !Double.isNaN(igniteC) && igniteC <= c; }

        /** Melts into something else (a metal running, ice to water) at this heat. */
        public boolean meltsAt(double c) { return !Double.isNaN(meltC) && meltC <= c; }

        /** Ice and snow: melting points at or below freezing. */
        public boolean thaws() { return !Double.isNaN(meltC) && meltC <= 0; }
    }

    public static final double DEFAULT_FIRE_C = 600;
    public static final double DEFAULT_LAVA_C = 1000;
    /** A hearth's side wall: hay catches, wood and wool do not (a stove set against a plank wall is safe). */
    public static final double DEFAULT_HEARTH_C = 260;
    public static final HeatTable EMPTY = new HeatTable(List.of(), DEFAULT_FIRE_C, DEFAULT_LAVA_C);

    private final List<Material> rows;
    public final double fireC;
    public final double lavaC;
    public final double hearthC;

    public HeatTable(List<Material> rows, double fireC, double lavaC) {
        this(rows, fireC, lavaC, DEFAULT_HEARTH_C);
    }

    public HeatTable(List<Material> rows, double fireC, double lavaC, double hearthC) {
        this.rows = List.copyOf(rows);
        this.fireC = fireC;
        this.lavaC = lavaC;
        this.hearthC = hearthC;
    }

    public List<Material> rows() { return rows; }

    /** The first row whose {@code match} the block answers to ({@code matches} tests ids and #tags), or null. */
    public Material first(Predicate<String> matches) {
        for (Material m : rows) if (matches.test(m.match())) return m;
        return null;
    }
}
