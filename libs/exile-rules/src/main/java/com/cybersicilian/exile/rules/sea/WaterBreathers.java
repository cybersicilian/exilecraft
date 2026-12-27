package com.cybersicilian.exile.rules.sea;

/** Species whose established body can breathe water; unknown species fail closed. */
public final class WaterBreathers {
    private WaterBreathers() {}

    public static boolean eligible(String species) {
        return "tidekin".equals(species) || "crustfolk".equals(species);
    }
}
