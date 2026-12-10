package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.skills.SoothePerks;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

/** Warding's Soothe from an Iron's healing spell (#2421). Loaded only when Iron's is ({@link SoothePerks#init}). */
public final class IronsSoothe {
    private IronsSoothe() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(IronsSoothe::onHeal);
    }

    static void onHeal(SpellHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer healer) SoothePerks.healed(healer, e.getTargetEntity());
    }
}
