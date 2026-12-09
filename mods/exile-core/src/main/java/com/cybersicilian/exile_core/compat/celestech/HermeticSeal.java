package com.cybersicilian.exile_core.compat.celestech;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.player.Player;

/**
 * CelesTech's hermetic seal implant is worn air ({@link SicknessSources#AIR_SUPPLIES}, #942): installed and active, it
 * counts wherever the air test asks, against thin air above the clouds (#1608) and in Cosmonautics' vacuum (Exile
 * Compat's {@code VacuumAir}). Implants are permanent, so it spends nothing. CelesTech is named by string, so Exile Core
 * needs no CelesTech on its compile path.
 */
public final class HermeticSeal {
    private static final String IMPLANTS = "com.crist.celestech.implantes.UtilImplantes";
    private static final String FAMILY = "com.crist.celestech.implantes.FamiliaImplante";

    private HermeticSeal() {}

    public static void init() {
        MethodHandle has;
        Object seal;
        try {
            Class<?> family = Class.forName(FAMILY);
            has = MethodHandles.publicLookup().findStatic(Class.forName(IMPLANTS), "tiene",
                    MethodType.methodType(boolean.class, Player.class, family));
            seal = family.getField("SELLADO_HERMETICO").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.error("Hermetic seal is not worn air: CelesTech's implant API changed ({})", e.toString());
            return;
        }
        SicknessSources.shielding(SicknessSources.AIR_SUPPLIES, p -> {
            try {
                return (boolean) has.invoke((Player) p, seal);
            } catch (Throwable t) {
                throw new IllegalStateException("CelesTech implant check failed", t);
            }
        });
    }
}
