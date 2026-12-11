package com.cybersicilian.exile_scp.glowbulb;

/** The glowbulb's numbers, in one place for the blocks and the tests (#1059). */
public final class GlowbulbRules {
    private GlowbulbRules() {}

    /** The plant's light by age 0 to 3 (it glows as the bulb swells). */
    public static final int[] BUSH_LIGHT = {0, 3, 6, 9};
    /** A picked bulb's light by wilt 0 to 3. */
    public static final int[] BULB_LIGHT = {14, 11, 7, 3};
    /** One random tick in this many ripens the plant a stage (a few in-game hours a stage). */
    public static final int GROW_ONE_IN = 5;
    /**
     * One random tick in this many wilts a placed bulb a stage. A block gets a random tick about every 68 seconds at
     * the default tick speed, so 350 is about a day a stage: a bulb glows bright for a day, dims over the next two and
     * is gone on the fourth.
     */
    public static final int WILT_ONE_IN = 350;
    /** Bulbs a ripe plant gives when picked. */
    public static final int PICK_MIN = 1, PICK_MAX = 2;

    /** The light a placed bulb gives at a wilt stage. */
    public static int bulbLight(int wilt) {
        return BULB_LIGHT[Math.max(0, Math.min(3, wilt))];
    }

    /** The light the plant gives at an age. */
    public static int bushLight(int age) {
        return BUSH_LIGHT[Math.max(0, Math.min(3, age))];
    }
}
