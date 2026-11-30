package com.cybersicilian.exile_core.compat.goety;

import com.Polarice3.Goety.utils.LichdomHelper;
import com.cybersicilian.exile_core.body.Needs;

/**
 * Goety's lich form, the Potion of Transformation's late reward, frees the player from the body (#669): while
 * {@link LichdomHelper#isLich} holds, Exile Core's needs stop ({@link Needs}) and the skill-XP multiplier comes from
 * the home alone. Goety already holds a lich's vanilla food level and resets its time since rest. Loaded only with
 * Goety.
 */
public final class GoetyLich {
    private GoetyLich() {}

    public static void init() { Needs.exempt(LichdomHelper::isLich); }
}
