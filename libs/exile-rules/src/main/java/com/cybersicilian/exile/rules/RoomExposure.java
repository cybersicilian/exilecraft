package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.DampExposure.Material;
import com.cybersicilian.exile.rules.DryExposure.Risk;

/** One reading drives the room card, phase changes, material clocks and fuel. */
public record RoomExposure(ThermalExposure thermal, Moisture moisture) {
    public enum Moisture { NORMAL, DRY, PARCHED, DAMP }

    public static RoomExposure of(boolean enclosed, RoomClimate.Reading air) {
        if (!enclosed) return new RoomExposure(ThermalExposure.NONE, Moisture.NORMAL);
        Moisture moisture = switch (air.wetness()) {
            case DAMP -> Moisture.DAMP;
            case DRY -> DryExposure.active(true, air) ? Moisture.PARCHED : Moisture.DRY;
            case NORMAL -> Moisture.NORMAL;
        };
        return new RoomExposure(ThermalExposure.of(true, air), moisture);
    }

    public boolean frozen() { return thermal == ThermalExposure.FREEZE; }
    public boolean damp() { return moisture == Moisture.DAMP; }
    public boolean parched() { return moisture == Moisture.PARCHED; }

    /** One real sample can earn two minutes of progress. Previous exposure is never repriced. */
    public int progress(Material material) {
        if (frozen()) return 0;
        int rate = thermal.hot() ? 2 : 1;
        return switch (material) {
            case TIMBER, ROT, STRAW, THATCH, IRON, COPPER -> damp() ? rate : 0;
            case DIRT, GRAVEL, MASONRY -> damp() ? 1 : 0;
            case MUD, SPONGE, MOSS -> parched() ? rate : 0;
        };
    }

    public boolean mushroomGrowth() {
        return damp() && !frozen() && thermal != ThermalExposure.STRONG_HEAT;
    }

    public Risk fire() {
        if (parched()) return thermal.hot() ? Risk.HOT_PARCHED : Risk.PARCHED;
        return thermal.hot() && moisture == Moisture.DRY ? Risk.HOT_DRY : Risk.NONE;
    }
}
