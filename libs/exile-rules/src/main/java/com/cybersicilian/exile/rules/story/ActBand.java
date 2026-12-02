package com.cybersicilian.exile.rules.story;

/**
 * The acts a questline belongs to, from the rings its places lie in. Soft, as every gate is (README rule 12): it
 * decides where a questline is offered first, never who may take it.
 */
public record ActBand(int low, int high) {
    public ActBand {
        if (high < low) throw new IllegalArgumentException("band " + low + ".." + high);
    }
}
