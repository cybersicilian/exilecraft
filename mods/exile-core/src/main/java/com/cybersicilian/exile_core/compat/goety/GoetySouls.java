package com.cybersicilian.exile_core.compat.goety;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import net.minecraft.world.entity.player.Player;

/**
 * Goety's soul energy is Resonance (#645; magic-roots: Hold, one bar in the body). A focus cast from the Dark Wand and
 * a dark-altar ritual's soul cost both draw on the player's Resonance pool at {@link ResonanceUnit#GOETY_SOUL}, so
 * no Totem of Souls is needed and kills no longer fill one: Draw keeps its three sources. Goety's {@code SEHelper}
 * and the altar reach this through the mixins in {@code mixin.compat.goety}; this class names no Goety type.
 */
public final class GoetySouls {
    private static final ResonanceUnit UNIT = ResonanceUnit.GOETY_SOUL;

    private GoetySouls() {}

    /** Soul energy the player's pool holds now, in Goety's unit. */
    public static int souls(Player player) {
        return player == null ? 0 : (int) Math.min(Integer.MAX_VALUE, UNIT.fromMb(ResonancePool.amount(player)));
    }

    public static boolean has(Player player, int souls) { return souls <= 0 || souls(player) >= souls; }

    /** Takes {@code souls} from the pool if it holds that much (server side); false and nothing taken otherwise. */
    public static boolean spend(Player player, int souls) {
        return souls <= 0 || (player != null && ResonancePool.spend(player, UNIT.costMb(souls)));
    }
}
