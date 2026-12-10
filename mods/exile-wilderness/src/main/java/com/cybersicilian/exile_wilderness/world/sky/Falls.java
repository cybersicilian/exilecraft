package com.cybersicilian.exile_wilderness.world.sky;

/**
 * How a fall of water ends in the Welkin (docs/welkin.md, "Waterfalls end in the air"): water that has fallen
 * {@code maxDrop} blocks through open air, or come down to {@code floor}, falls no further and ends in mist, so a fall
 * off an island never threads down into the cloud sea. Any flowing fluid stops the same way; only water gives mist.
 * Pure, so the unit tests hold it without the game; {@link FallFoot} applies it. Read from {@code falls} in
 * {@code sky/welkin.json} ({@link SkyConfig#FALLS_CODEC}).
 *
 * @param maxDrop blocks a fall runs, counted from the first block of the fluid above its foot
 * @param floor   no fall comes lower than this (the cloud sea's fog thins out above it)
 */
public record Falls(int maxDrop, int floor) {
    public static final Falls DEFAULT = new Falls(48, Welkin.FOG_ABOVE);

    /** Whether a fall whose foot is at {@code y}, with {@code above} blocks of its fluid over the foot, ends there. */
    public boolean ends(int y, int above) {
        return y <= floor || above >= maxDrop;
    }
}
