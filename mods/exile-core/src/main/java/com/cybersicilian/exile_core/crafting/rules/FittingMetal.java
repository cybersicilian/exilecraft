package com.cybersicilian.exile_core.crafting.rules;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Gameplay percentages relative to iron, not physical units. Electrical conductivity
 * increases shock exposure. Thermal conductivity disperses heat. Strong rebound
 * cushions impacts and transfers bow energy but makes fine pin control harder. */
public record FittingMetal(String name, int life, int rebound, int conductivity, int cooling, int shine) {
    //                           life  rebound shock cooling shine
    private static final List<FittingMetal> SPRINGS = List.of(
            new FittingMetal("iron",     100,   0,  0,  0,   0),
            new FittingMetal("copper",    90, -12,  7,  6,  10),
            new FittingMetal("brass",    105,  -5,  2,  3,  15),
            new FittingMetal("bronze",   110,   8, -1, -2,   5),
            new FittingMetal("steel",    120,  15, -3, -3,  -5),
            new FittingMetal("nickel",   115,  10,  1,  1,  12),
            new FittingMetal("aluminum",  95,   5,  5,  5,  20),
            new FittingMetal("electrum", 105,  -8,  4,  3,  22));
    private static final List<FittingMetal> FLAT = Stream.concat(SPRINGS.stream(), Stream.of(
            new FittingMetal("tin",       85, -10, -1, -1,  10),
            new FittingMetal("gold",      95, -14,  6,  5,  25),
            new FittingMetal("silver",   100,  -6,  8,  7,  30),
            new FittingMetal("zinc",      90,  -4,  2,  2,   5),
            new FittingMetal("lead",      85, -16, -5, -5, -15),
            new FittingMetal("platinum", 115,  -3, -1, -1,  18))).toList();
    private static final Map<String, FittingMetal> BY_NAME = FLAT.stream()
            .collect(Collectors.toUnmodifiableMap(FittingMetal::name, Function.identity()));

    public static List<FittingMetal> options(String form) {
        return switch (form) {
            case "spring" -> SPRINGS;
            case "foil", "wire" -> FLAT;
            default -> List.of();
        };
    }

    public static FittingMetal resolve(String form, String name) {
        FittingMetal metal = BY_NAME.get(name);
        return metal != null && options(form).contains(metal) ? metal : SPRINGS.getFirst();
    }

    public static double factor(int percent) { return 1 + percent / 100.0; }
    public int impact() { return -rebound; }
    public int heat() { return -cooling; }
    public int bow() { return Math.round(rebound / 2f); }
    public double pinRoll(double roll) { return roll / factor(rebound); }
    public double attraction(double draw) { return draw > 1 ? draw * factor(shine) : draw; }
}
