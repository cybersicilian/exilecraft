package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;

/**
 * The pack's one dodge (Ian, 2026-12-01: "I also want a single dodge"; #1474). Monster Expansion's roll is the dodge.
 * Exile Core's Adrenaline keeps its meter but has no dash of its own: a full meter is spent on the next roll, which
 * then goes further and is invulnerable for {@link Adrenaline#BURST_TICKS}. Dodging widens every roll's invulnerable
 * window ({@code dodging.dodge_window}) and cheapens it ({@code dodging.stamina_dodge}), and a hit the roll evades
 * trains Dodging.
 */
public final class OneDodge {
    /** A burst roll travels this much further than a plain one. */
    static final double BURST_SPEED = 1.6;

    private OneDodge() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(OneDodge::start);
        NeoForge.EVENT_BUS.addListener(OneDodge::evaded);
    }

    static void start(PlayerRollEvent.Start e) {
        var player = e.getEntity();
        double window = ExileSkills.bonus(player, "dodging.dodge_window");
        double cheaper = ExileSkills.bonus(player, "dodging.stamina_dodge");
        e.setIframeTicks((int) Math.round(e.iframeTicks() * (1.0 + window)));
        e.setExhaustion((float) (e.exhaustion() * (1.0 - cheaper)));
        if (Adrenaline.spendBurst(player)) {
            e.setSpeed(e.speed() * BURST_SPEED);
            e.setIframeTicks(Math.max(e.iframeTicks(), Adrenaline.BURST_TICKS));
        }
    }

    static void evaded(PlayerRollEvent.Evaded e) {
        ResourceLocation subject = e.source().typeHolder().unwrapKey().map(k -> k.location()).orElse(null);
        NicheActs.dodged(e.getEntity(), subject);
    }
}
