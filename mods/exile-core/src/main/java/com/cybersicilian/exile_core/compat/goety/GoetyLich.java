package com.cybersicilian.exile_core.compat.goety;

import com.Polarice3.Goety.utils.LichdomHelper;
import com.cybersicilian.exile_core.forms.Forms;

/**
 * Goety's lich form, the Potion of Transformation's late reward, is Exile Core's {@code lich} form ({@link Forms}):
 * while {@link LichdomHelper#isLich} holds, its table ({@code exile/forms/lich.json}) frees the player from the body
 * (#669: needs stop, the skill-XP multiplier comes from the home alone) and its Lich skill tree shows. Goety already
 * holds a lich's vanilla food level and resets its time since rest. Loaded only with Goety.
 */
public final class GoetyLich {
    private GoetyLich() {}

    public static void init() { Forms.source("lich", LichdomHelper::isLich); }
}
