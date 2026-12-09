package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.anim.HeldCondition;
import com.cybersicilian.exile_core.anim.Moves;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Iron's casts on the body (docs/animation.md, lane 3, #2885): a cast gathers before it goes ({@code combat/spell_windup}),
 * a long cast holds its charge ({@code combat/spell_charge}), a continuous one its channel ({@code combat/spell_channel}),
 * and every cast ends in a push ({@code combat/spell_release}). Read from Iron's synced client cast state. Start only
 * when {@code irons_spellbooks} is loaded.
 */
public final class IronsCastMoves {
    private static final HeldCondition CASTING = new HeldCondition("combat/spell_cast"),
            CHARGE = new HeldCondition("combat/spell_charge"), CHANNEL = new HeldCondition("combat/spell_channel");

    private IronsCastMoves() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(IronsCastMoves::onTick);
    }

    private static void onTick(ClientTickEvent.Post e) {
        boolean casting = Minecraft.getInstance().player != null && ClientMagicData.isCasting();
        CastType type = casting ? ClientMagicData.getCastType() : CastType.NONE;
        if (CASTING.set(casting)) Moves.moment(casting ? "combat/spell_windup" : "combat/spell_release");
        CHARGE.set(type == CastType.LONG);
        CHANNEL.set(type == CastType.CONTINUOUS);
    }
}
