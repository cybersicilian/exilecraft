package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Botania's player-held mana requests draw on the body's one bar (docs/progression/magic-roots.md, Hold; #383): a rod,
 * ring or tool asking for mana is paid from Iron's bar at {@link ResonanceUnit#BOTANIA_MANA} (100 mana = 1 R) before
 * Botania looks at mana tablets and rings. Called by {@code mixin/compat/botania/ManaItemHandlerBodyBarMixin}; loaded
 * only with Botania. Server players only: a client-side probe still asks Botania's items.
 */
public final class ManaItemsBodyBar {
    private ManaItemsBodyBar() {}

    private static final int PER_R = ResonanceUnit.BOTANIA_MANA.perMb;

    /** Up to {@code mana} from the bar (taken when {@code remove}); null when the bar gives nothing. */
    public static Integer request(Player player, int mana, boolean remove) {
        if (!(player instanceof ServerPlayer p) || mana <= 0) return null;
        SpellBody body = Spellcraft.body();
        int give = (int) Math.min(mana, (long) Math.floor(body.mana(p) * PER_R));
        if (give <= 0) return null;
        if (remove) body.addMana(p, -(float) give / PER_R);
        return give;
    }

    /** True when the bar pays all of {@code mana} (taken when {@code remove}); null to leave it to Botania's items. */
    public static Boolean requestExact(Player player, int mana, boolean remove) {
        if (!(player instanceof ServerPlayer p) || mana <= 0) return null;
        SpellBody body = Spellcraft.body();
        float cost = (float) mana / PER_R;
        if (body.mana(p) < cost) return null;
        if (remove) body.addMana(p, -cost);
        return true;
    }
}
