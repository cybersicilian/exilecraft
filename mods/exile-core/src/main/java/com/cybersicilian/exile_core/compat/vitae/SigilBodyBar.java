package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.api.soul.AnimaTicket;
import com.breakinblocks.neovitae.api.soul.SyphonResult;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Neo Vitae's sigils draw on the body's one bar (docs/progression/magic-roots.md, Hold; #383): a sigil's LP cost comes
 * off Iron's bar at {@link ResonanceUnit#VITAE_LP}, so the soul network and blood orbs have nothing left to do. A bar
 * too low to pay falls through to Neo Vitae, whose empty network takes the cost in health, as Blood Magic always has.
 * A syphon the bar pays trains Channeling by the R it took ({@code neovitae:sigil} in exile/act_xp/neovitae.json, #99):
 * holding a sigil on is a sustained cast. A syphon left to Neo Vitae (paid in blood) trains nothing.
 * Called by {@code mixin/compat/vitae/AnimaBodyBarMixin}; loaded only with Neo Vitae.
 */
public final class SigilBodyBar {
    private SigilBodyBar() {}

    static final ResourceLocation SIGIL = ResourceLocation.fromNamespaceAndPath("neovitae", "sigil");

    /** The paid result, or null to leave the syphon to Neo Vitae. */
    public static SyphonResult pay(Player player, AnimaTicket ticket) {
        if (!(player instanceof ServerPlayer p) || ticket.getAmount() <= 0) return null;
        SpellBody body = Spellcraft.body();
        float cost = (float) ticket.getAmount() / ResonanceUnit.VITAE_LP.perMb;
        if (body.mana(p) < cost) return null;
        body.addMana(p, -cost);
        ActXpTable.award(p, SIGIL, null, Math.round(cost));   // a sigil drawing on you trains Channeling (#99)
        return SyphonResult.of(true, ticket.getAmount());
    }
}
