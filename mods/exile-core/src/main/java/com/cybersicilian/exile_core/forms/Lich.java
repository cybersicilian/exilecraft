package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The lich, as Exile Core sees it: Goety owns the form (compat/goety/GoetyLich registers its test), and its table
 * ({@code exile/forms/lich.json}) frees it from the body. What the Lich skill adds is here: a lich's magic lands harder
 * by {@code lich.spell_damage}. Works for any mod's spells whose damage types are in {@code c:is_magic}. The skill's
 * level unlocks (Grave Sight, Phylactery, Command Undead, Archlich) are {@link LichUnlocks}.
 */
public final class Lich {
    public static final String FORM = "lich";

    private Lich() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Lich::onHit);
        LichUnlocks.init();
    }

    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !e.getSource().is(Tags.DamageTypes.IS_MAGIC)) return;
        if (!Forms.has(p, FORM)) return;
        e.setAmount(e.getAmount() * (float) (1 + ExileSkills.bonus(p, "lich.spell_damage")));
    }
}
